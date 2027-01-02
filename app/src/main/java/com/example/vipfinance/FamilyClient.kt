package com.example.vipfinance

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.math.BigDecimal
import java.math.RoundingMode
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Public client configuration: the server never exposes a privileged key.
internal object FamilyConfig {
    const val URL = "https://klcnhslthwxtzlhhuqvi.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_SI9_r-hPEmp9NaLtBe_6kQ_LPqELndb"
}
internal data class FamilySession(val access: String,val refresh: String,val userId: String,val accountId: String)
internal data class FamilySpace(val id:String,val name:String,val currency:String,val role:String,val type:String)
internal data class FamilyResource(val id:String,val kind:String,val name:String,val amount:Long,val used:Long,val archived:Boolean,val version:Int)
internal data class FamilyMember(val id:String,val nickname:String,val role:String)
internal data class FamilyInvite(val id:String,val role:String,val expires:String)
internal data class FamilyEntry(val id:String,val title:String,val kind:String,val amount:Long,val accountId:String,val actor:String,val date:String,val reversed:Boolean,val own:Boolean)
internal data class FamilySnapshot(
    val space:FamilySpace,val actorId:String,val month:String,val members:List<FamilyMember>,
    val resources:List<FamilyResource>,val entries:List<FamilyEntry>,val invites:List<FamilyInvite>,
    val income:Long,val expense:Long,val saving:Long,val entryCount:Int
) {
    val canWrite get()=space.role=="owner" || space.role=="editor"
    val owner get()=space.role=="owner"
}
internal data class FamilyAuthResult(val signedIn:Boolean)
internal class FamilyFault(val status:Int,val reason:String):Exception(reason)

internal fun familyMinor(raw:String, allowNegative:Boolean=false):Long? = runCatching {
    val clean=raw.trim().replace(',','.')
    require(clean.matches(Regex(if(allowNegative) "-?[0-9]{1,10}(\\.[0-9]{1,2})?" else "[0-9]{1,10}(\\.[0-9]{1,2})?")))
    val amount=BigDecimal(clean).setScale(2,RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
    require(amount in (if(allowNegative) -100000000000L else 1L)..100000000000L)
    amount
}.getOrNull()
internal fun familyAmount(minor:Long):String=BigDecimal.valueOf(minor,2).stripTrailingZeros().toPlainString()

internal fun familyJson(vararg pairs:Pair<String,Any?>)=JSONObject().apply {
    pairs.forEach {(key,value)->put(key,value?:JSONObject.NULL)}
}
internal fun JSONArray.objects():List<JSONObject> = (0 until length()).map {getJSONObject(it)}
internal fun JSONObject.familySpace()=FamilySpace(getString("id"),getString("name"),getString("currency"),getString("role"),optString("space_type","family"))
internal fun JSONObject.familySnapshot()=FamilySnapshot(
    familySpace(),getString("actor_id"),getString("month"),
    getJSONArray("members").objects().map{FamilyMember(it.getString("id"),it.getString("nickname"),it.getString("role"))},
    getJSONArray("resources").objects().map{FamilyResource(it.getString("id"),it.getString("kind"),it.getString("name"),it.getLong("amount_minor"),it.getLong("used_minor"),it.getBoolean("archived"),it.getInt("version"))},
    getJSONArray("entries").objects().map{FamilyEntry(it.getString("id"),it.getString("title"),it.getString("kind"),it.getLong("amount_minor"),it.getString("account_id"),it.getString("actor_name"),it.getString("occurred_date"),!it.isNull("reversed_at"),it.optBoolean("own",false))},
    getJSONArray("invites").objects().map{FamilyInvite(it.getString("id"),it.getString("role"),it.getString("expires_at"))},
    getLong("income_minor"),getLong("expense_minor"),getLong("saving_minor"),getInt("entries_count")
)

internal class FamilySessionVault(context:Context) {
    private val file=AtomicFile(File(context.noBackupFilesDir,"family_session_v1"))
    private val alias="vip_finance_family_session_v1"
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read():FamilySession? {
        if(!file.baseFile.exists()) return null
        return runCatching {
            val obj=JSONObject(file.readFully().toString(Charsets.UTF_8))
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(obj.getString("iv"),Base64.NO_WRAP)))
            }
            val decoded=JSONObject(cipher.doFinal(Base64.decode(obj.getString("payload"),Base64.NO_WRAP)).toString(Charsets.UTF_8))
            FamilySession(decoded.getString("access"),decoded.getString("refresh"),decoded.getString("uid"),decoded.getString("account_id"))
        }.getOrElse { clear(); null }
    }
    fun write(session:FamilySession) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())}
        val encoded=cipher.doFinal(familyJson("access" to session.access,"refresh" to session.refresh,"uid" to session.userId,"account_id" to session.accountId).toString().toByteArray())
        val content=familyJson("iv" to Base64.encodeToString(cipher.iv,Base64.NO_WRAP),"payload" to Base64.encodeToString(encoded,Base64.NO_WRAP)).toString().toByteArray()
        val out=file.startWrite()
        try {out.write(content);file.finishWrite(out)} catch(e:Exception){file.failWrite(out);throw e}
    }
    fun clear(){file.delete()}
}
internal class FamilyClient private constructor(context:Context) {
    // One session rotation/write lock per application process, not per Compose screen.
    // A canceled IO call may complete after navigation; it must not overwrite the
    // refresh token of another concurrently created screen/client.
    companion object {
        @Volatile private var instance:FamilyClient?=null
        fun shared(context:Context):FamilyClient = instance ?: synchronized(this) {
            instance ?: FamilyClient(context.applicationContext).also{instance=it}
        }
    }
    private val vault=FamilySessionVault(context.applicationContext)
    private val lock=Mutex()
    private var session:FamilySession?=null
    private var loaded=false
    private fun ensureLoaded(){if(!loaded){session=vault.read();loaded=true}}
    suspend fun hasSession():Boolean=withContext(Dispatchers.IO){lock.withLock{ensureLoaded();session!=null}}
    suspend fun accountId():String?=withContext(Dispatchers.IO){lock.withLock{ensureLoaded();session?.accountId}}
    private fun authResult(value:JSONObject):FamilyAuthResult {
        if(!value.has("access_token")||value.isNull("access_token"))return FamilyAuthResult(false)
        val user=value.getJSONObject("user")
        val next=FamilySession(value.getString("access_token"),value.getString("refresh_token"),user.getString("id"),user.getString("email").substringBefore("@").lowercase().also{require(it.matches(Regex("[0-9a-f]{32}")))})
        vault.write(next);session=next;loaded=true
        return FamilyAuthResult(true)
    }
    suspend fun registerId(password:String,registrationToken:String):String=withContext(Dispatchers.IO){lock.withLock{
        val value=request("/functions/v1/vip-register",familyJson("password" to password,"registrationToken" to registrationToken),null) as JSONObject
        value.getString("accountId").lowercase().also{require(it.matches(Regex("[0-9a-f]{32}")))}
    }}
    suspend fun signIn(accountId:String,password:String):FamilyAuthResult=withContext(Dispatchers.IO){lock.withLock{
        val id=accountId.lowercase().replace("-","").replace(" ","")
        require(id.matches(Regex("[0-9a-f]{32}")))
        authResult(request("/auth/v1/token?grant_type=password",familyJson("email" to (id+"@vip-finance.invalid"),"password" to password),null) as JSONObject)
    }}
    suspend fun signOut()=withContext(Dispatchers.IO){lock.withLock{
        ensureLoaded()
        // Local logout succeeds even offline. Revoke refresh token remotely when reachable.
        try {session?.let{request("/auth/v1/logout?scope=local",JSONObject(),it.access)}} catch(_:Exception){}
        vault.clear();session=null;loaded=true
    }}
    private fun refresh():FamilySession {
        val old=session?:throw FamilyFault(401,"family_auth_required")
        try {
            val value=request("/auth/v1/token?grant_type=refresh_token",familyJson("refresh_token" to old.refresh),null) as JSONObject
            check(authResult(value).signedIn)
            return session!!
        } catch(e:FamilyFault){
            if(e.status in listOf(400,401,403)){vault.clear();session=null;throw FamilyFault(401,"family_auth_required")}
            throw e
        }
    }
    suspend fun rpc(action:String,payload:JSONObject=JSONObject()):Any = call("vip_family",action,payload)
    suspend fun backup(action:String,payload:JSONObject=JSONObject()):Any = call("vip_personal_backup",action,payload)
    private suspend fun call(endpoint:String,action:String,payload:JSONObject):Any=withContext(Dispatchers.IO){lock.withLock{
        ensureLoaded()
        val token=session?:throw FamilyFault(401,"family_auth_required")
        val body=familyJson("p_action" to action,"p_payload" to payload)
        try {request("/rest/v1/rpc/"+endpoint,body,token.access)}
        catch(e:FamilyFault){if(e.status!=401)throw e;request("/rest/v1/rpc/"+endpoint,body,refresh().access)}
    }}
    private fun request(path:String,body:JSONObject,bearer:String?):Any {
        val conn=URL(FamilyConfig.URL+path).openConnection() as HttpURLConnection
        conn.requestMethod="POST"
        conn.instanceFollowRedirects=false
        conn.connectTimeout=10000
        conn.readTimeout=16000
        conn.doOutput=true
        conn.setRequestProperty("Content-Type","application/json")
        conn.setRequestProperty("Accept","application/json")
        conn.setRequestProperty("apikey",FamilyConfig.PUBLISHABLE_KEY)
        bearer?.let{conn.setRequestProperty("Authorization","Bearer "+it)}
        try {
            conn.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
            val status=conn.responseCode
            val stream=if(status in 200..299) conn.inputStream else conn.errorStream
            val raw=stream?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}.orEmpty()
            if(status !in 200..299){
                val obj=runCatching{JSONObject(raw)}.getOrNull()
                val code=obj?.optString("message").orEmpty().takeIf{it.startsWith("family_")||it.startsWith("backup_")}
                    ?:obj?.optString("error_code").orEmpty().takeIf{it.matches(Regex("[a-z_]{1,80}"))}
                    ?:obj?.optString("error").orEmpty().takeIf{it.matches(Regex("[a-z_]{1,80}"))}
                    ?: "network_error"
                throw FamilyFault(status,code)
            }
            return if(raw.isBlank()) JSONObject() else JSONTokener(raw).nextValue()
        } finally {conn.disconnect()}
    }
}
