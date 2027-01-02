package com.example.vipfinance

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vipfinance.ui.components.ObsidianDialogSurface
import com.example.vipfinance.ui.components.ObsidianDialogHeader
import com.example.vipfinance.ui.components.ObsidianGlassButton
import com.example.vipfinance.ui.components.ObsidianGoldButton
import com.example.vipfinance.ui.components.VipCard
import com.example.vipfinance.ui.theme.LocalVipFinish
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

private data class CloudBackupStatus(val revision:Long,val available:Boolean,val updated:String?) {
    companion object {
        fun parse(result:Any):CloudBackupStatus {
            val value=result as? JSONObject ?: error("backup_invalid_response")
            val rev=value.getLong("revision")
            require(rev>=0)
            return CloudBackupStatus(rev,value.getBoolean("available"),
                if(value.isNull("updated_at")) null else value.getString("updated_at"))
        }
    }
}

private enum class CloudBackupChoice { UPLOAD, RESTORE, DELETE, LOCAL_RESTORE }

internal class LocalBackupSafety(context:Context) {
    private val file=AtomicFile(File(context.noBackupFilesDir,"personal_restore_safety_v1"))
    fun exists():Boolean = file.baseFile.exists()
    fun read():JSONObject {
        require(exists()) { "backup_no_local" }
        val bytes=file.readFully()
        require(bytes.size<=2797000) { "backup_invalid_envelope" }
        return JSONObject(bytes.toString(Charsets.UTF_8))
    }
    fun write(envelope:JSONObject) {
        val content=envelope.toString().toByteArray(Charsets.UTF_8)
        require(content.size<=2797000)
        val out=file.startWrite()
        try {
            out.write(content)
            file.finishWrite(out)
        } catch(e:Exception) {
            file.failWrite(out)
            throw e
        }
    }
}

/**
 * The only entry point which mutates the local ledger. Wrong passphrases,
 * malformed backups and unsuccessful safety writes return before import.
 */
internal data class PreparedPersonalRestore(val expectedLocal:String,val data:String,val safetyEnvelope:JSONObject)

internal fun prepareEncryptedPersonalRestore(store:FinanceStore,envelope:JSONObject,
                                             passphrase:String,fromLocal:Boolean=false):PreparedPersonalRestore {
    val plain=CloudBackupCrypto.decrypt(envelope,passphrase) ?: error("backup_wrong_passphrase")
    val current=store.exportBackupJson()
    val prepared=runCatching { CloudBackupCrypto.prepareRestore(plain,current,fromLocal) }
        .getOrElse { error("backup_invalid_envelope") }
    return PreparedPersonalRestore(current,prepared,CloudBackupCrypto.encrypt(current,passphrase))
}

internal fun commitPersonalRestore(store:FinanceStore,safety:LocalBackupSafety,prepared:PreparedPersonalRestore) {
    // A bank event or another action might have changed local data while we were
    // deriving keys. Never overwrite that newer state with an old safety copy.
    if(store.exportBackupJson()!=prepared.expectedLocal) error("backup_local_conflict")
    safety.write(prepared.safetyEnvelope)
    if(!store.importBackupJson(prepared.data)) error("backup_restore_failed")
}

internal fun restoreEncryptedPersonalData(store:FinanceStore,safety:LocalBackupSafety,envelope:JSONObject,
                                          passphrase:String,fromLocal:Boolean=false) =
    commitPersonalRestore(store,safety,prepareEncryptedPersonalRestore(store,envelope,passphrase,fromLocal))

/**
 * The user's existing local budget remains the source of truth. This screen
 * only queries backup metadata on entry. Upload/replace/delete require a
 * deliberate confirmation; personal data never enters the shared ledger.
 */
@Composable
internal fun CloudPersonalBackup(client:FamilyClient, store:FinanceStore, onRestored:()->Unit) {
    val context=LocalContext.current
    val finish=LocalVipFinish.current
    val scope=rememberCoroutineScope()
    val safety=remember(context){LocalBackupSafety(context.applicationContext)}
    var status by remember(client){mutableStateOf<CloudBackupStatus?>(null)}
    var busy by remember(client){mutableStateOf(false)}
    var notice by remember(client){mutableStateOf("")}
    var localExists by remember(client){mutableStateOf(safety.exists())}
    var choice by remember(client){mutableStateOf<CloudBackupChoice?>(null)}

    suspend fun refreshStatus() {
        status=CloudBackupStatus.parse(client.backup("status"))
    }
    fun reason(e:Exception):String = when(e.message) {
        "backup_conflict" -> "Копия изменилась на другом устройстве. Проверьте дату и повторите действие."
        "backup_local_conflict" -> "Личные данные изменились во время восстановления. Ничего не заменено; повторите действие."
        "backup_wrong_passphrase" -> "Не удалось расшифровать копию. Проверьте пароль. Личные данные не изменены."
        "backup_too_large" -> "Копия больше 2 МБ. Используйте локальный экспорт; данные не изменены."
        "backup_invalid_envelope", "backup_invalid_response", "backup_invalid_payload" -> "Формат копии не поддерживается. Данные не изменены."
        "backup_no_local" -> "Локальная страховочная копия не найдена."
        "backup_restore_failed" -> "Не удалось восстановить данные. Страховочная копия сохранена на телефоне."
        "backup_auth_required", "family_auth_required" -> "Войдите в личный аккаунт повторно."
        else -> "Не удалось выполнить действие. Проверьте соединение и попробуйте ещё раз."
    }
    fun updateStatus() {
        if(busy) return
        busy=true
        scope.launch {
            try { refreshStatus();notice="" }
            catch(e:CancellationException){throw e}
            catch(e:Exception){status=null;notice=reason(e)}
            finally {busy=false}
        }
    }
    LaunchedEffect(client) {
        busy=true
        try {refreshStatus()}
        catch(e:CancellationException){throw e}
        catch(e:Exception){status=null;notice=reason(e)}
        finally{busy=false}
    }

    fun submit(action:CloudBackupChoice, capturedRevision:Long?, passphrase:String) {
        if(busy)return
        busy=true;choice=null;notice=""
        scope.launch {
            var restored=false
            try {
                when(action) {
                    CloudBackupChoice.UPLOAD -> {
                        val expected=capturedRevision ?: error("backup_invalid_response")
                        val envelope=withContext(Dispatchers.IO){
                            val portable=CloudBackupCrypto.portableJson(store.exportBackupJson())
                            CloudBackupCrypto.encrypt(portable,passphrase)
                        }
                        status=CloudBackupStatus.parse(client.backup("put",JSONObject()
                            .put("expected_revision",expected).put("envelope",envelope)))
                        notice="Зашифрованная копия сохранена."
                    }
                    CloudBackupChoice.DELETE -> {
                        val expected=capturedRevision ?: error("backup_invalid_response")
                        status=CloudBackupStatus.parse(client.backup("delete",JSONObject().put("expected_revision",expected)))
                        notice="Облачная копия удалена. Личные данные на телефоне не изменены."
                    }
                    CloudBackupChoice.RESTORE, CloudBackupChoice.LOCAL_RESTORE -> {
                        val fromLocal=action==CloudBackupChoice.LOCAL_RESTORE
                        val envelope=if(fromLocal) withContext(Dispatchers.IO){safety.read()} else {
                            val expected=capturedRevision ?: error("backup_invalid_response")
                            val response=client.backup("get") as? JSONObject ?: error("backup_invalid_response")
                            val latest=CloudBackupStatus.parse(response)
                            status=latest
                            if(latest.revision!=expected || !latest.available) error("backup_conflict")
                            response.optJSONObject("envelope") ?: error("backup_invalid_envelope")
                        }
                        // Decrypt and validate before touching the local store. A safety copy
                        // must be committed successfully before importing any new data.
                        val prepared=withContext(Dispatchers.IO) {
                            prepareEncryptedPersonalRestore(store,envelope,passphrase,fromLocal)
                        }
                        // Returning to the composition is cancellation-aware. If the screen was
                        // closed during crypto work, no local mutation is made. Commit and
                        // callback happen on the same thread, without a suspension in between.
                        commitPersonalRestore(store,safety,prepared)
                        localExists=true
                        notice="Личные данные восстановлены."
                        restored=true
                    }
                }
            } catch(e:CancellationException){throw e}
            catch(e:Exception){
                notice=reason(e)
                if(e.message=="backup_conflict" || action==CloudBackupChoice.UPLOAD || action==CloudBackupChoice.DELETE) {
                    // A timed-out request may have succeeded. Refresh the revision instead
                    // of retrying an overwrite without a new confirmation.
                    try{refreshStatus()}catch(cancel:CancellationException){throw cancel}catch(_:Exception){status=null}
                }
            } finally {busy=false;localExists=safety.exists()}
            if(restored)onRestored()
        }
    }

    VipCard(modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Security,contentDescription=null,tint=MaterialTheme.colorScheme.primary,
                    modifier=Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text("Личная резервная копия",style=MaterialTheme.typography.titleMedium)
                    Text("Облако • AES-256-GCM",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick=::updateStatus,enabled=!busy) {
                    Icon(Icons.Rounded.Refresh,"Проверить облачную копию",tint=MaterialTheme.colorScheme.primary)
                }
            }
            Text("Сохраняйте личные данные отдельно от семьи и бизнеса. Только вы сможете открыть копию своим паролем.",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
                val state=status
                val cloudDate=state?.updated?.let{it.take(16).replace('T',' ')+" UTC"}
                Text(when {
                    state==null && busy -> "Проверяем облако…"
                    state==null -> "Статус недоступен. Проверьте соединение."
                    state.available -> "Копия в облаке: "+(cloudDate?:"сохранена")
                    else -> "В облаке пока нет копии"
                },Modifier.fillMaxWidth().padding(12.dp),style=MaterialTheme.typography.bodyMedium)
            }
            if(busy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
            ObsidianGoldButton(
                if(status?.available==true) "Обновить облачную копию" else "Создать облачную копию",
                Modifier.fillMaxWidth(),Icons.Rounded.CloudUpload,enabled=!busy && status!=null
            ){choice=CloudBackupChoice.UPLOAD}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                ObsidianGlassButton("Восстановить",Modifier.weight(1f),Icons.Rounded.CloudDownload,
                    accent=finish.accent,enabled=!busy && status?.available==true){choice=CloudBackupChoice.RESTORE}
                ObsidianGlassButton("Удалить",Modifier.weight(1f),Icons.Rounded.DeleteOutline,
                    accent=finish.accent,enabled=!busy && status?.available==true){choice=CloudBackupChoice.DELETE}
            }
            if(localExists) {
                ObsidianGlassButton("Предыдущие данные на телефоне",Modifier.fillMaxWidth(),Icons.Rounded.Restore,
                    accent=finish.accent,enabled=!busy){choice=CloudBackupChoice.LOCAL_RESTORE}
            }
            if(notice.isNotEmpty()) Text(notice,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurface)
            Text("Автоматической отправки нет. Пароль копии не хранится на сервере. Фото чеков, банковские уведомления и настройки защиты телефона не передаются.",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    choice?.let { selected ->
        val capturedRevision=remember(selected){status?.revision}
        val replacing=remember(selected){status?.available==true}
        CloudBackupDialog(selected,replacing,onClose={choice=null}){password->
            submit(selected,capturedRevision,password)
        }
    }
}

@Composable
private fun CloudBackupDialog(choice:CloudBackupChoice,replacing:Boolean,onClose:()->Unit,onConfirm:(String)->Unit) {
    val finish=LocalVipFinish.current
    var password by remember(choice){mutableStateOf("")}
    var repeat by remember(choice){mutableStateOf("")}
    val uploading=choice==CloudBackupChoice.UPLOAD
    val deleting=choice==CloudBackupChoice.DELETE
    val local=choice==CloudBackupChoice.LOCAL_RESTORE
    val title=when(choice) {
        CloudBackupChoice.UPLOAD -> if(replacing) "Заменить облачную копию?" else "Создать облачную копию"
        CloudBackupChoice.RESTORE -> "Восстановить личные данные?"
        CloudBackupChoice.LOCAL_RESTORE -> "Вернуть предыдущие данные?"
        CloudBackupChoice.DELETE -> "Удалить облачную копию?"
    }
    val explanation=when(choice) {
        CloudBackupChoice.UPLOAD -> (if(replacing) "Предыдущая копия будет заменена новой. " else "")+
            "Личные данные будут зашифрованы на телефоне и отправлены в приватное облако. Сохраните отдельный пароль копии: без него восстановить данные нельзя."
        CloudBackupChoice.RESTORE, CloudBackupChoice.LOCAL_RESTORE ->
            "Личные данные на этом телефоне будут заменены. Перед восстановлением текущие данные сохранятся в зашифрованной страховочной копии на телефоне. Общие счета семьи и бизнеса не изменятся."+
                if(local) " Используйте пароль, которым была создана страховочная копия." else ""
        CloudBackupChoice.DELETE -> "Копия будет удалена из облака и не сможет помочь при смене телефона. Личные данные на телефоне и совместные пространства не изменятся."
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        ObsidianDialogSurface(Modifier.fillMaxWidth(0.94f).heightIn(max=760.dp),accentGlow=finish.accent) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                ObsidianDialogHeader("VIP PRIVATE",title,icon=Icons.Rounded.Security,accent=finish.accent,onClose=onClose)
                Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(explanation,style=MaterialTheme.typography.bodyMedium,color=finish.text)
                    if(!deleting) {
                        BackupPasswordField(password,{password=it.take(128)},"Пароль копии")
                        if(uploading) {
                            BackupPasswordField(repeat,{repeat=it.take(128)},"Повторите пароль")
                            Text("Не менее 12 символов. Лучше использовать несколько случайных слов.",
                                style=MaterialTheme.typography.bodySmall,color=finish.muted)
                            if(repeat.isNotEmpty() && password!=repeat) Text("Пароли не совпадают",color=MaterialTheme.colorScheme.error)
                        }
                    }
                    val valid=deleting || (CloudBackupCrypto.validPassphrase(password) && (!uploading || repeat==password))
                    ObsidianGoldButton(when(choice){
                        CloudBackupChoice.UPLOAD -> "Зашифровать и сохранить"
                        CloudBackupChoice.DELETE -> "Удалить копию"
                        else -> "Заменить личные данные"
                    },Modifier.fillMaxWidth(),enabled=valid,danger=deleting || !uploading){
                        val secret=password
                        password="";repeat=""
                        onConfirm(secret)
                    }
                    ObsidianGlassButton("Отмена",Modifier.fillMaxWidth(),accent=finish.accent,onClick=onClose)
                }
            }
        }
    }
}

@Composable
private fun BackupPasswordField(value:String,onChange:(String)->Unit,label:String) {
    val finish=LocalVipFinish.current
    OutlinedTextField(
        value=value,onValueChange=onChange,label={Text(label)},singleLine=true,
        modifier=Modifier.fillMaxWidth(),visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
        colors=OutlinedTextFieldDefaults.colors(
            focusedContainerColor=finish.field,unfocusedContainerColor=finish.field,
            focusedTextColor=finish.text,unfocusedTextColor=finish.text,
            focusedLabelColor=finish.accent,unfocusedLabelColor=finish.muted,
            focusedBorderColor=finish.accent,unfocusedBorderColor=finish.muted.copy(alpha=.35f),cursorColor=finish.accent
        )
    )
}
