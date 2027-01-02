package com.example.vipfinance.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val LocalFamilyError=staticCompositionLocalOf { "" }
private fun uuid()=UUID.randomUUID().toString()
private fun todayIso()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
private fun monthIso(offset:Int=0):String=Calendar.getInstance().apply{
    set(Calendar.DAY_OF_MONTH,1);add(Calendar.MONTH,offset)
}.let{SimpleDateFormat("yyyy-MM-dd",Locale.US).format(it.time)}
private fun money(amount:Long,currency:String)=familyAmount(amount).replace('.',',')+" "+when(currency){"RUB"->"₽";"USD"->"$";"EUR"->"€";else->currency}
private fun roleLabel(role:String)=when(role){"owner"->"Владелец";"editor"->"Редактор";else->"Наблюдатель"}
private fun kindLabel(kind:String)=when(kind){"account"->"Счёт";"budget"->"Бюджет";"goal"->"Цель";"project"->"Проект";else->kind}
private fun spaceLabel(type:String)=if(type=="business")"Бизнес" else "Семья"
private fun errorText(e:Exception)=when(val code=(e as? FamilyFault)?.reason){
    "family_auth_required"->"Сеанс завершён. Войдите снова."
    "family_access_denied","family_read_only","family_owner_required"->"Нет доступа к этому действию. Права могли измениться."
    "family_invalid_invite"->"Код приглашения неверный, истёк или уже использован."
    "family_already_member"->"Вы уже состоите в этом пространстве."
    "family_conflict"->"Запись изменилась на другом устройстве. Обновите данные и повторите."
    "family_invalid_resource"->"Выбранный счёт или раздел недоступен. Обновите данные."
    "family_owner_transfer_required"->"Сначала передайте роль владельца другому участнику."
    "family_space_limit","family_member_limit","family_resource_limit","family_invite_limit","family_entry_limit"->"Достигнут лимит общего пространства."
    "family_invalid_fields","family_invalid_role","family_invalid_member"->"Проверьте введённые данные."
    "invalid_credentials"->"Неверный ID или пароль."
    "rate_limited","over_request_rate_limit","over_email_send_rate_limit"->"Слишком много попыток. Попробуйте позже."
    "invalid_request"->"Проверьте формат ID и длину пароля."
    "registration_unavailable"->"Регистрация временно недоступна."
    else->if(e is FamilyFault&&e.status==401)"Неверный ID или пароль либо сеанс завершён." else if(e is FamilyFault&&e.status==429)"Слишком много запросов. Попробуйте позже." else "Не удалось связаться с сервером. Проверьте интернет и повторите."
}

@Composable
internal fun FamilyScreen(store:FinanceStore,guestMode:Boolean,hideBalances:Boolean,quickAddSignal:Int,onRestored:()->Unit) {
    val finish=LocalVipFinish.current
    if(guestMode||hideBalances) {
        VipCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Icon(Icons.Rounded.Lock,null,tint=finish.accent)
            Text("Защищённое пространство",fontWeight=FontWeight.Bold)
            Text(if(guestMode)"В гостевом режиме облачный профиль недоступен." else "Покажите суммы, чтобы открыть общие финансы.",color=finish.muted)
        } }
        return
    }
    val context=LocalContext.current
    val client=remember(context.applicationContext) { FamilyClient.shared(context) }
    val scope=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var active by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    var initialized by remember {mutableStateOf(false)}
    var accountId by remember {mutableStateOf<String?>(null)}
    var spaces by remember {mutableStateOf(emptyList<FamilySpace>())}
    var selected by remember {mutableStateOf<String?>(null)}
    var snapshot by remember {mutableStateOf<FamilySnapshot?>(null)}
    var busy by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    var info by remember {mutableStateOf("")}
    var monthOffset by remember {mutableIntStateOf(0)}
    var section by remember {mutableStateOf("Обзор")}
    var dialog by remember {mutableStateOf("")}
    var edited by remember {mutableStateOf<FamilyResource?>(null)}
    var targetMember by remember {mutableStateOf<FamilyMember?>(null)}
    var targetEntry by remember {mutableStateOf<FamilyEntry?>(null)}
    var targetInvite by remember {mutableStateOf<FamilyInvite?>(null)}
    var inviteCode by remember {mutableStateOf("")}
    var showBackup by remember {mutableStateOf(false)}
    var register by remember {mutableStateOf(false)}
    var loginId by remember {mutableStateOf("")}
    var password by remember {mutableStateOf("")}
    var registrationToken by remember {mutableStateOf(uuid())}

    fun clearShared(){snapshot=null;spaces=emptyList();inviteCode="";dialog="";targetMember=null;targetEntry=null;targetInvite=null;edited=null}
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event->
            when(event){
                Lifecycle.Event.ON_START -> active=true
                Lifecycle.Event.ON_STOP -> {active=false;clearShared();password="";showBackup=false}
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {lifecycle.removeObserver(observer)}
    }
    suspend fun refresh(preferred:String?=selected,month:Int=monthOffset) {
        try {
            val list=(client.rpc("list") as JSONArray).objects().map{it.familySpace()}
            if(!active)return
            val wanted=preferred?.takeIf{id->list.any{it.id==id}}?:list.firstOrNull()?.id
            val latest=wanted?.let { id ->
                (client.rpc("snapshot",familyJson("space_id" to id,"month" to monthIso(month))) as JSONObject).familySnapshot()
                    .also{require(it.space.id==id)}
            }
            if(!active)return
            // Publish list and snapshot together. A failed manual refresh must never
            // leave stale balances visible as though they were current.
            if(selected!=wanted || latest?.owner!=true) inviteCode=""
            spaces=list;selected=wanted;snapshot=latest
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            if(active) {spaces=emptyList();snapshot=null;inviteCode=""}
            throw e
        }
    }
    suspend fun failed(e:Exception) {
        if(e is CancellationException)throw e
        error=errorText(e)
        if(e is FamilyFault && e.status==401 && !client.hasSession()){
            accountId=null;selected=null;clearShared()
        } else if(e is FamilyFault && e.status==403){
            snapshot=null;spaces=emptyList();inviteCode="";dialog=""
        }
    }
    fun perform(block:suspend ()->Unit){
        if(busy||!active)return
        busy=true;error="";info=""
        scope.launch {
            try {block()} catch(e:Exception){failed(e)} finally {busy=false}
        }
    }
    fun update(action:String,payload:JSONObject,after:(Any)->Unit={}){
        perform {
            val result=client.rpc(action,payload)
            if(!active)return@perform
            after(result)
            dialog=""
            // Mutation acknowledgement is independent of the following refresh.
            try{refresh()}catch(e:Exception){snapshot=null;spaces=emptyList();failed(e);info="Изменение принято сервером. Обновите список."}
        }
    }
    // Read-only, foreground sync only. When the cloud is inaccessible never present stale shared data as current.
    LaunchedEffect(active,accountId,showBackup) {
        if(!active)return@LaunchedEffect
        if(!initialized){
            accountId=client.accountId();initialized=true
        }
        if(accountId==null||showBackup)return@LaunchedEffect
        while(true){
            if(!busy && dialog.isBlank()){
                busy=true
                try {refresh();error=""}
                catch(e:Exception){snapshot=null;spaces=emptyList();failed(e)}
                finally {busy=false}
            }
            delay(18000)
        }
    }
    fun copy(value:String){
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("VIP Finance",value))
        info="Скопировано"
    }
    var lastQuickAdd by remember{mutableIntStateOf(quickAddSignal)}
    LaunchedEffect(quickAddSignal){
        if(quickAddSignal!=lastQuickAdd){
            lastQuickAdd=quickAddSignal
            if(!busy&&!showBackup&&snapshot?.canWrite==true&&snapshot?.resources?.any{it.kind=="account"&&!it.archived}==true)dialog="entry"
            else info="Выберите общее пространство с доступом редактора и активным счётом."
        }
    }
    val scroll=rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top=8.dp,bottom=124.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        VipCard(Modifier.fillMaxWidth(),containerColor=finish.shellMid){
            Column(Modifier.fillMaxWidth().background(Brush.linearGradient(finish.heroStops)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Icon(Icons.Rounded.Groups,null,tint=finish.accent,modifier=Modifier.size(32.dp))
                    Column{
                        Text("VIP • SHARED WEALTH",color=finish.accent,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.ExtraBold)
                        Text("Общие финансы",color=finish.text,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold)
                    }
                }
                Text("Семья, бизнес и защищённый личный профиль.",color=finish.muted)
                Text("Личные счета, SMS и операции не синхронизируются с участниками.",color=finish.muted,style=MaterialTheme.typography.bodySmall)
            }
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth(),color=finish.accent)
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodyMedium)
        if(info.isNotBlank())Text(info,color=finish.accent,style=MaterialTheme.typography.bodyMedium)
        if(!initialized)return@Column
        if(accountId==null){
            VipCard(Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(if(register)"Новый профиль VIP Finance" else "Вход по ID",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    if(!register){
                        FamilyField("Ваш ID",loginId,{loginId=it},enabled=!busy)
                    }
                    FamilyField("Пароль",password,{password=it},isPassword=true,enabled=!busy)
                    Text(if(register)"Не менее 12 символов. Сохраните ID и пароль: почта не требуется, сброса пароля по почте нет." else "Войдите на другом телефоне с тем же ID и паролем.",style=MaterialTheme.typography.bodySmall,color=finish.muted)
                    ObsidianGoldButton(if(register)"Создать профиль" else "Войти",Modifier.fillMaxWidth(),Icons.Rounded.Lock,
                        enabled=!busy && if(register) password.length>=12&&password.toByteArray().size<=72 else loginId.lowercase().replace("-","").replace(" ","").matches(Regex("[0-9a-f]{32}"))&&password.isNotBlank()){
                        perform {
                            if(register){
                                val id=client.registerId(password,registrationToken)
                                loginId=id;register=false
                                info="ID создан. Сохраните его: "+id
                            }
                            if(client.signIn(loginId,password).signedIn){
                                accountId=client.accountId();password="";registrationToken=uuid()
                                refresh()
                            }
                        }
                    }
                    ObsidianGlassButton(if(register)"Уже есть ID" else "Создать новый ID",Modifier.fillMaxWidth(),enabled=!busy){
                        register=!register;error="";password="";registrationToken=uuid()
                    }
                    if(loginId.matches(Regex("[0-9a-f]{32}")))TextButton(onClick={copy(loginId)}){Text("Скопировать ID")}
                }
            }
            return@Column
        }
        VipCard(Modifier.fillMaxWidth()){
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("МОЙ ПРОФИЛЬ",style=MaterialTheme.typography.labelMedium,color=finish.accent,fontWeight=FontWeight.Bold)
                Text(accountId.orEmpty().chunked(8).joinToString("-"),style=MaterialTheme.typography.bodyMedium,fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ObsidianGlassButton("Копировать ID",Modifier.weight(1f),Icons.Rounded.ContentCopy){copy(accountId.orEmpty())}
                    ObsidianGlassButton("Выйти",Modifier.weight(1f),Icons.Rounded.Logout,enabled=!busy){dialog="signout"}
                }
                ObsidianGlassButton(if(showBackup)"Общие пространства" else "Личная облачная копия",Modifier.fillMaxWidth(),Icons.Rounded.Cloud,enabled=!busy){
                    showBackup=!showBackup;clearShared()
                }
            }
        }
        if(showBackup){key(accountId){CloudPersonalBackup(client,store,onRestored)};return@Column}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            ObsidianGoldButton("Создать",Modifier.weight(1f),Icons.Rounded.Add,enabled=!busy){dialog="create"}
            ObsidianGlassButton("По коду",Modifier.weight(1f),Icons.Rounded.PersonAdd,enabled=!busy){dialog="join"}
        }
        spaces.forEach { space->
            VipCard(Modifier.fillMaxWidth(),borderColor=if(selected==space.id)finish.accent else finish.muted.copy(alpha=.2f),onClick={
                if(!busy && selected!=space.id){
                    snapshot=null;inviteCode="";selected=space.id;section="Обзор";monthOffset=0
                    perform{refresh(space.id,0)}
                }
            }){
                Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Icon(if(space.type=="business")Icons.Rounded.Work else Icons.Rounded.Groups,null,tint=finish.accent)
                    Column(Modifier.weight(1f)){Text(space.name,fontWeight=FontWeight.Bold);Text(spaceLabel(space.type)+" • "+roleLabel(space.role),style=MaterialTheme.typography.bodySmall,color=finish.muted)}
                    if(selected==space.id) Icon(Icons.Rounded.CheckCircle,"Выбрано",tint=finish.accent)
                }
            }
        }
        if(spaces.isEmpty()&&!busy&&error.isBlank()){Text("Создайте общий бюджет или введите приглашение. Личный бюджет останется на телефоне.",color=finish.muted)}
        val snap=snapshot?.takeIf{it.space.id==selected}
        if(snap==null&&error.isNotBlank()&&dialog.isBlank()) {
            ObsidianGlassButton("Повторить синхронизацию",Modifier.fillMaxWidth(),Icons.Rounded.Refresh,enabled=!busy){perform{refresh()}}
        }
        if(snap!=null&&active){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(snap.space.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Text("Синхронизация при открытом разделе · "+roleLabel(snap.space.role),style=MaterialTheme.typography.labelSmall,color=finish.muted)
                }
                IconButton(onClick={perform{refresh()}},enabled=!busy){Icon(Icons.Rounded.Refresh,"Синхронизировать сейчас",tint=finish.accent)}
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                IconButton(onClick={monthOffset--;snapshot=null;perform{refresh(month=monthOffset)}},enabled=!busy){Icon(Icons.Rounded.ChevronLeft,"Предыдущий месяц")}
                Text(snap.month.substring(0,7),fontWeight=FontWeight.Bold,color=finish.accent)
                IconButton(onClick={monthOffset++;snapshot=null;perform{refresh(month=monthOffset)}},enabled=!busy&&monthOffset<0){Icon(Icons.Rounded.ChevronRight,"Следующий месяц")}
            }
            val tabs=listOf("Обзор","Операции","Участники")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                tabs.forEach{tab->if(section==tab)ObsidianGoldButton(tab,Modifier.weight(1f)){section=tab} else ObsidianGlassButton(tab,Modifier.weight(1f)){section=tab}}
            }
            if(section=="Обзор"){
                val total=snap.resources.filter{it.kind=="account"&&!it.archived}.sumOf{it.used}
                VipCard(Modifier.fillMaxWidth(),containerColor=finish.shellMid){
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("ОБЩИЕ СЧЕТА",color=finish.accent,style=MaterialTheme.typography.labelMedium)
                        Text(money(total,snap.space.currency),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            Column(Modifier.weight(1f)){Text("Доходы",color=finish.muted);Text(money(snap.income,snap.space.currency),fontWeight=FontWeight.Bold)}
                            Column(Modifier.weight(1f)){Text("Расходы",color=finish.muted);Text(money(snap.expense,snap.space.currency),fontWeight=FontWeight.Bold)}
                        }
                        Text("Переведено в цели: "+money(snap.saving,snap.space.currency),style=MaterialTheme.typography.bodySmall)
                    }
                }
                if(snap.canWrite)ObsidianGoldButton("Добавить операцию",Modifier.fillMaxWidth(),Icons.Rounded.Add,enabled=!busy&&snap.resources.any{it.kind=="account"&&!it.archived}){dialog="entry"}
                listOf("account","budget","goal","project").forEach { kind->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(when(kind){"account"->"Совместные счета";"budget"->"Бюджеты месяца";"goal"->"Общие цели";else->"Проекты"},Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        if(snap.canWrite)IconButton(onClick={edited=null;dialog="resource:"+kind},enabled=!busy){Icon(Icons.Rounded.Add,"Добавить "+kindLabel(kind),tint=finish.accent)}
                    }
                    val resources=snap.resources.filter{it.kind==kind&&!it.archived}
                    if(resources.isEmpty())Text("Пока нет записей",style=MaterialTheme.typography.bodySmall,color=finish.muted)
                    resources.forEach{item->
                        VipCard(Modifier.fillMaxWidth()){
                            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    Text(item.name,Modifier.weight(1f),fontWeight=FontWeight.Bold)
                                    if(snap.canWrite)IconButton(onClick={edited=item;dialog="resource:"+kind},enabled=!busy){Icon(Icons.Rounded.Edit,"Редактировать "+item.name,tint=finish.accent)}
                                }
                                Text(money(item.used,snap.space.currency)+(if(kind=="account")"" else " / "+money(item.amount,snap.space.currency)),fontWeight=FontWeight.ExtraBold)
                                if(kind!="account"){
                                    val progress=(item.used.toDouble()/item.amount.coerceAtLeast(1)).toFloat().coerceIn(0f,1f)
                                    val color=if(kind=="goal"||progress<.75f)finish.accent else if(progress<.9f)androidx.compose.ui.graphics.Color(0xFFFFB545) else MaterialTheme.colorScheme.error
                                    LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth(),color=color)
                                    Text(if(kind=="goal")"Накоплено "+(progress*100).toInt()+"%" else "Осталось "+money(item.amount-item.used,snap.space.currency),style=MaterialTheme.typography.bodySmall,color=finish.muted)
                                }
                            }
                        }
                    }
                }
                if(snap.resources.any{it.archived})Text("Архив: "+snap.resources.count{it.archived}+" · старые операции сохраняются",style=MaterialTheme.typography.bodySmall,color=finish.muted)
            }
            if(section=="Операции"){
                if(snap.canWrite)ObsidianGoldButton("Добавить операцию",Modifier.fillMaxWidth(),Icons.Rounded.Add,enabled=!busy&&snap.resources.any{it.kind=="account"&&!it.archived}){dialog="entry"}
                Text("Операции месяца: "+snap.entryCount,color=finish.accent,fontWeight=FontWeight.Bold)
                if(snap.entryCount>snap.entries.size)Text("Показано последних "+snap.entries.size+". Итоги учитывают все операции.",color=finish.muted)
                snap.entries.forEach{entry->
                    VipCard(Modifier.fillMaxWidth()){
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                Text(entry.title,fontWeight=FontWeight.Bold)
                                Text(entry.date+" • "+entry.actor+" • "+(snap.resources.firstOrNull{it.id==entry.accountId}?.name?:"Счёт"),style=MaterialTheme.typography.bodySmall,color=finish.muted)
                                if(entry.reversed)Text("Отменено",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)
                                else if(entry.kind=="saving")Text("В общую цель",style=MaterialTheme.typography.labelSmall,color=finish.accent)
                            }
                            Text((if(entry.kind=="income")"+" else "−")+money(entry.amount,snap.space.currency),fontWeight=FontWeight.Bold)
                            if(!entry.reversed&&snap.canWrite&&(snap.owner||entry.own))IconButton(onClick={targetEntry=entry;dialog="reverse"},enabled=!busy){Icon(Icons.Rounded.Undo,"Отменить операцию",tint=finish.accent)}
                        }
                    }
                }
            }
            if(section=="Участники"){
                Text("Роли и права доступа",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                Text("Владелец управляет доступом, редактор вносит операции, наблюдатель только просматривает.",color=finish.muted,style=MaterialTheme.typography.bodySmall)
                snap.members.forEach{member->
                    VipCard(Modifier.fillMaxWidth()){
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){Text(member.nickname+(if(member.id==snap.actorId)" (вы)" else ""),fontWeight=FontWeight.Bold);Text(roleLabel(member.role),color=finish.accent)}
                            if(snap.owner&&member.id!=snap.actorId)IconButton(onClick={targetMember=member;dialog="member"},enabled=!busy){Icon(Icons.Rounded.ManageAccounts,"Права "+member.nickname)}
                        }
                    }
                }
                if(snap.owner){
                    ObsidianGoldButton("Создать приглашение",Modifier.fillMaxWidth(),Icons.Rounded.PersonAdd,enabled=!busy){dialog="invite"}
                    if(inviteCode.isNotBlank()){
                        VipCard(Modifier.fillMaxWidth()){
                            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text("Одноразовый код • 24 часа",fontWeight=FontWeight.Bold)
                                Text(inviteCode,style=MaterialTheme.typography.bodySmall)
                                ObsidianGlassButton("Скопировать код",Modifier.fillMaxWidth(),Icons.Rounded.ContentCopy){copy(inviteCode)}
                                Text("Передайте код лично нужному человеку. После использования он перестанет действовать.",color=finish.muted,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    snap.invites.forEach{inv->
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("Приглашение: "+roleLabel(inv.role),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                            TextButton(onClick={targetInvite=inv;dialog="revoke"},enabled=!busy){Text("Отозвать")}
                        }
                    }
                } else ObsidianGlassButton("Покинуть пространство",Modifier.fillMaxWidth(),Icons.Rounded.ExitToApp,enabled=!busy){dialog="leave"}
            }
        }
    }
    if(!active)return
    val snap=snapshot
    CompositionLocalProvider(LocalFamilyError provides error) {
    when {
        dialog=="signout" -> FamilyConfirm("Выйти из профиля?","Личные данные на телефоне не удалятся. Для нового входа понадобятся ID и пароль.",busy,{dialog=""}){
            perform{client.signOut();accountId=null;selected=null;clearShared();loginId="";password="";showBackup=false;info="Вы вышли из профиля"}
        }
        dialog=="create"||dialog=="join" -> FamilySpaceDialog(dialog=="create",busy,{dialog=""}){payload->
            perform{
                val result=client.rpc(if(dialog=="create")"create" else "join",payload) as JSONObject
                val id=result.getString("id");dialog="";selected=id;section="Обзор";monthOffset=0
                try{refresh(id,0)}catch(e:Exception){snapshot=null;failed(e);info="Пространство добавлено. Обновите список."}
            }
        }
        snap!=null && snap.canWrite && dialog.startsWith("resource:") -> FamilyResourceDialog(dialog.substringAfter(":"),edited,snap.space.currency,busy,{dialog=""},{payload->
            update("resource_save",payload.put("space_id",snap.space.id))
        },{dialog="archive"})
        snap!=null && dialog=="archive" && edited!=null->FamilyConfirm("Архивировать "+edited!!.name+"?","Старые операции сохранятся, новые больше нельзя будет привязать к этой записи.",busy,{dialog=""}){
            val item=edited!!;update("resource_archive",familyJson("space_id" to snap.space.id,"id" to item.id,"version" to item.version))
        }
        snap!=null&&snap.canWrite&&dialog=="entry" -> FamilyEntryDialog(snap,busy,{dialog=""}){payload->update("entry_add",payload.put("space_id",snap.space.id))}
        snap!=null&&dialog=="reverse"&&targetEntry!=null -> FamilyConfirm("Отменить операцию?","Сумма будет исключена из общих итогов; запись и автор останутся в истории.",busy,{dialog=""}){
            update("entry_reverse",familyJson("space_id" to snap.space.id,"id" to targetEntry!!.id))
        }
        snap!=null&&snap.owner&&dialog=="invite" -> FamilyInviteDialog(busy,{dialog=""}){role->
            update("invite",familyJson("space_id" to snap.space.id,"role" to role)){inviteCode=(it as JSONObject).getString("code")}
        }
        snap!=null&&snap.owner&&dialog=="revoke"&&targetInvite!=null -> FamilyConfirm("Отозвать приглашение?","Код больше не позволит присоединиться.",busy,{dialog=""}){
            update("revoke_invite",familyJson("space_id" to snap.space.id,"id" to targetInvite!!.id)){inviteCode=""}
        }
        snap!=null&&snap.owner&&dialog=="member"&&targetMember!=null -> FamilyMemberDialog(targetMember!!,busy,{dialog=""},onRole={role->
            update("member_role",familyJson("space_id" to snap.space.id,"user_id" to targetMember!!.id,"role" to role))
        },onRemove={dialog="remove"},onTransfer={dialog="transfer"})
        snap!=null&&snap.owner&&dialog in listOf("remove","transfer")&&targetMember!=null -> FamilyConfirm(
            if(dialog=="remove")"Отозвать доступ?" else "Передать права владельца?",
            if(dialog=="remove")"Участник не сможет читать и изменять общие записи. Его прошлые операции сохранятся." else "Другой участник сможет управлять ролями и приглашениями. Вы станете редактором.",busy,{dialog=""}){
            val action=if(dialog=="remove")"remove_member" else "transfer_owner"
            update(action,familyJson("space_id" to snap.space.id,"user_id" to targetMember!!.id)){inviteCode=""}
        }
        snap!=null&&dialog=="leave" -> FamilyConfirm("Покинуть пространство?","Доступ к общим финансам будет закрыт. Личный бюджет не изменится.",busy,{dialog=""}){
            update("leave",familyJson("space_id" to snap.space.id)){snapshot=null;selected=null}
        }
    }
    }
}

@Composable private fun FamilyField(label:String,value:String,onChange:(String)->Unit,isPassword:Boolean=false,number:Boolean=false,enabled:Boolean=true){
    OutlinedTextField(value,onChange,Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,enabled=enabled,
        visualTransformation=if(isPassword)PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(isPassword)KeyboardType.Password else if(number)KeyboardType.Decimal else KeyboardType.Text))
}
@Composable private fun FamilyDialog(title:String,busy:Boolean,onDismiss:()->Unit,content:@Composable ColumnScope.()->Unit){
    Dialog(onDismissRequest={if(!busy)onDismiss()}){
        ObsidianDialogSurface(Modifier.fillMaxWidth()){
            Column(Modifier.fillMaxWidth().heightIn(max=620.dp).verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                if(LocalFamilyError.current.isNotBlank())Text(LocalFamilyError.current,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                content()
                ObsidianGlassButton("Закрыть",Modifier.fillMaxWidth(),enabled=!busy,onClick=onDismiss)
            }
        }
    }
}
@Composable private fun FamilyConfirm(title:String,message:String,busy:Boolean,onDismiss:()->Unit,onConfirm:()->Unit){
    FamilyDialog(title,busy,onDismiss){
        Text(message,style=MaterialTheme.typography.bodyMedium)
        ObsidianGoldButton("Подтвердить",Modifier.fillMaxWidth(),enabled=!busy,danger=true,onClick=onConfirm)
    }
}
@Composable private fun FamilyChoices(label:String,values:List<Pair<String,String>>,selected:String,onSelect:(String)->Unit){
    Text(label,style=MaterialTheme.typography.labelMedium,color=LocalVipFinish.current.accent)
    values.forEach{(value,title)->
        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
            RadioButton(selected==value,{onSelect(value)})
            Text(title,Modifier.weight(1f))
        }
    }
}
@Composable private fun FamilySpaceDialog(create:Boolean,busy:Boolean,onDismiss:()->Unit,onSubmit:(JSONObject)->Unit){
    var name by remember{mutableStateOf("")}
    var nickname by remember{mutableStateOf("")}
    var currency by remember{mutableStateOf("RUB")}
    var kind by remember{mutableStateOf("family")}
    var code by remember{mutableStateOf("")}
    val id=remember{uuid()}
    FamilyDialog(if(create)"Новое пространство" else "Вступить по приглашению",busy,onDismiss){
        FamilyField("Ваше имя в пространстве",nickname,{nickname=it.take(60)},enabled=!busy)
        if(create){
            FamilyField("Название",name,{name=it.take(80)},enabled=!busy)
            FamilyChoices("Тип",listOf("family" to "Семейный бюджет","business" to "Бизнес / команда"),kind){kind=it}
            FamilyChoices("Валюта общих счетов",listOf("RUB" to "RUB · рубль","USD" to "USD · доллар","EUR" to "EUR · евро"),currency){currency=it}
        }else FamilyField("Одноразовый код",code,{code=it.trim().take(80)},enabled=!busy)
        ObsidianGoldButton(if(create)"Создать" else "Присоединиться",Modifier.fillMaxWidth(),
            enabled=!busy&&nickname.isNotBlank()&&(if(create)name.isNotBlank() else code.lowercase().matches(Regex("[0-9a-f]{64}")))){
            onSubmit(if(create)familyJson("space_id" to id,"nickname" to nickname.trim(),"name" to name.trim(),"currency" to currency,"space_type" to kind) else familyJson("nickname" to nickname.trim(),"code" to code.lowercase()))
        }
    }
}
@Composable private fun FamilyResourceDialog(kind:String,item:FamilyResource?,currency:String,busy:Boolean,onDismiss:()->Unit,onSubmit:(JSONObject)->Unit,onArchive:()->Unit){
    var name by remember{mutableStateOf(item?.name.orEmpty())}
    var amount by remember{mutableStateOf(item?.let{familyAmount(it.amount)}?:if(kind=="account")"0" else "")}
    val id=remember{item?.id?:uuid()}
    val minor=familyMinor(amount,kind=="account")
    FamilyDialog(if(item==null)"Добавить: "+kindLabel(kind) else "Изменить: "+kindLabel(kind),busy,onDismiss){
        FamilyField("Название",name,{name=it.take(80)},enabled=!busy)
        FamilyField((if(kind=="account")"Начальный баланс" else "Лимит / цель")+" ($currency)",amount,{amount=it},number=true,enabled=!busy&&!(kind=="account"&&item!=null))
        if(kind=="account"&&item!=null)Text("Баланс меняется только через операции, чтобы сохранить историю.",style=MaterialTheme.typography.bodySmall,color=LocalVipFinish.current.muted)
        ObsidianGoldButton("Сохранить",Modifier.fillMaxWidth(),enabled=!busy&&name.isNotBlank()&&minor!=null){
            onSubmit(familyJson("id" to id,"name" to name.trim(),"kind" to kind,"amount_minor" to minor,"version" to (item?.version?:0)))
        }
        if(item!=null)ObsidianGlassButton("Архивировать",Modifier.fillMaxWidth(),enabled=!busy,onClick=onArchive)
    }
}
@Composable private fun FamilyEntryDialog(snap:FamilySnapshot,busy:Boolean,onDismiss:()->Unit,onSubmit:(JSONObject)->Unit){
    val accounts=snap.resources.filter{it.kind=="account"&&!it.archived}
    val budgets=snap.resources.filter{it.kind=="budget"&&!it.archived}
    val goals=snap.resources.filter{it.kind=="goal"&&!it.archived}
    val projects=snap.resources.filter{it.kind=="project"&&!it.archived}
    var title by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var date by remember{mutableStateOf(todayIso())}
    var kind by remember{mutableStateOf("expense")}
    var account by remember{mutableStateOf(accounts.firstOrNull()?.id.orEmpty())}
    var budget by remember{mutableStateOf("")};var goal by remember{mutableStateOf("")};var project by remember{mutableStateOf("")}
    val id=remember{uuid()};val minor=familyMinor(amount)
    FamilyDialog("Новая общая операция",busy,onDismiss){
        FamilyChoices("Тип",listOf("expense" to "Расход","income" to "Доход","saving" to "Пополнение общей цели"),kind){kind=it}
        FamilyField("Описание",title,{title=it.take(160)},enabled=!busy)
        FamilyField("Сумма ("+snap.space.currency+")",amount,{amount=it},number=true,enabled=!busy)
        FamilyField("Дата (ГГГГ-ММ-ДД)",date,{date=it.take(10)},enabled=!busy)
        FamilyChoices("Общий счёт",accounts.map{it.id to it.name},account){account=it}
        if(kind=="expense"){
            FamilyChoices("Бюджет",listOf("" to "Без бюджета")+budgets.map{it.id to it.name},budget){budget=it}
            FamilyChoices("Проект",listOf("" to "Без проекта")+projects.map{it.id to it.name},project){project=it}
        }else if(kind=="saving")FamilyChoices("Цель",goals.map{it.id to it.name},goal){goal=it}
        Text("Запись появится только в общем пространстве. Личный бюджет не меняется.",style=MaterialTheme.typography.bodySmall,color=LocalVipFinish.current.muted)
        val validDate=runCatching{SimpleDateFormat("yyyy-MM-dd",Locale.US).apply{isLenient=false}.parse(date)!=null}.getOrDefault(false)&&date.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
        ObsidianGoldButton("Добавить",Modifier.fillMaxWidth(),enabled=!busy&&title.isNotBlank()&&minor!=null&&validDate&&account.isNotBlank()&&(kind!="saving"||goal.isNotBlank())){
            onSubmit(familyJson("id" to id,"title" to title.trim(),"kind" to kind,"amount_minor" to minor,"date" to date,"account_id" to account,
                "budget_id" to budget.takeIf{kind=="expense"&&it.isNotBlank()},"goal_id" to goal.takeIf{kind=="saving"&&it.isNotBlank()},"project_id" to project.takeIf{kind=="expense"&&it.isNotBlank()}))
        }
    }
}
@Composable private fun FamilyInviteDialog(busy:Boolean,onDismiss:()->Unit,onInvite:(String)->Unit){
    var role by remember{mutableStateOf("editor")}
    FamilyDialog("Пригласить участника",busy,onDismiss){
        FamilyChoices("Разрешения",listOf("editor" to "Редактор: добавляет и изменяет записи","viewer" to "Наблюдатель: только просмотр"),role){role=it}
        Text("Код одноразовый, действует 24 часа.",color=LocalVipFinish.current.muted)
        ObsidianGoldButton("Получить код",Modifier.fillMaxWidth(),enabled=!busy){onInvite(role)}
    }
}
@Composable private fun FamilyMemberDialog(member:FamilyMember,busy:Boolean,onDismiss:()->Unit,onRole:(String)->Unit,onRemove:()->Unit,onTransfer:()->Unit){
    var role by remember{mutableStateOf(member.role)}
    FamilyDialog(member.nickname,busy,onDismiss){
        FamilyChoices("Права доступа",listOf("editor" to "Редактор","viewer" to "Наблюдатель"),role){role=it}
        ObsidianGoldButton("Сохранить права",Modifier.fillMaxWidth(),enabled=!busy&&role!=member.role){onRole(role)}
        ObsidianGlassButton("Передать владение",Modifier.fillMaxWidth(),enabled=!busy,onClick=onTransfer)
        ObsidianGlassButton("Удалить участника",Modifier.fillMaxWidth(),enabled=!busy,onClick=onRemove)
    }
}
