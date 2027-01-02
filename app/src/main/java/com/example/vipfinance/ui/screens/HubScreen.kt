package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.example.vipfinance.defaultMenuOrder
import com.example.vipfinance.defaultHubTiles
import com.example.vipfinance.reorderMenuTile
import com.example.vipfinance.hideMenuTile
import com.example.vipfinance.restoreMenuTile
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.ui.theme.LocalVipFinish
import com.example.vipfinance.BuildConfig
import com.example.vipfinance.ui.components.*

private data class HubItem(
    val page: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
internal fun HubScreen(
    accountsCount: Int,
    categoriesCount: Int,
    budgetsCount: Int,
    goalsCount: Int,
    debtsCount: Int,
    remindersCount: Int,
    cashbackRulesCount: Int,
    subscriptionsCount: Int,
    pendingPushesCount: Int,
    shoppingCount: Int,
    projectsCount: Int,
    menuOrder: List<String> = defaultMenuOrder,
    onMenuChange: (List<String>) -> Unit = {},
    onSplitBill: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCheckUpdate: () -> Unit,
    onReplaySplash: () -> Unit
) {
    val finish = LocalVipFinish.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val error = MaterialTheme.colorScheme.error

    val financeItems = listOf(
        HubItem("Счета", "Счета и карты", "$accountsCount активных", Icons.Rounded.CreditCard, primary),
        HubItem("Категории", "Категории", "$categoriesCount в каталоге", Icons.Rounded.Category, primary),
        HubItem("Бюджеты", "Бюджеты", "$budgetsCount лимитов", Icons.Rounded.PieChart, primary),
        HubItem("Аналитика", "Аналитика", "Графики и отчёты", Icons.Rounded.DonutLarge, primary),
        HubItem("Итоги месяца", "Итоги месяца", "Сравнение и советы", Icons.Rounded.Assessment, primary),
        HubItem("Расходы", "Центр расходов", "Анализ трат", Icons.Rounded.ArrowDownward, error),
        HubItem("Доходы", "Центр доходов", "Источники", Icons.Rounded.ArrowUpward, tertiary),
        HubItem("Подписки", "Радар подписок", "$subscriptionsCount активных", Icons.Rounded.Subscriptions, primary),
        HubItem("Автопилот", "Центр банковской сверки", if (pendingPushesCount > 0) "$pendingPushesCount ожидают решения" else "История проверок и правила", Icons.Rounded.AutoFixHigh, if (pendingPushesCount > 0) tertiary else primary),
        HubItem("Кэшбэк", "Кэшбэк-помощник", "$cashbackRulesCount правил карт", Icons.Rounded.Percent, primary),
        HubItem("Календарь", "Календарь", "Прогноз и даты", Icons.Rounded.CalendarMonth, primary)
    )

    val planningItems = listOf(
        HubItem("Конверты", "Конверты 50/30/20", "Распределение дохода", Icons.Rounded.AccountBalanceWallet, primary),
        HubItem("Проекты", "Проекты и поездки", "$projectsCount активных", Icons.Rounded.FlightTakeoff, primary),
        HubItem("Покупки", "Список покупок", "$shoppingCount позиций", Icons.Rounded.ShoppingCart, primary),
        HubItem("Симулятор", "What-If симулятор", "Прогноз на 12 мес.", Icons.Rounded.ShowChart, primary),
        HubItem("Калькуляторы", "Калькуляторы", "Вклады и кредиты", Icons.Rounded.Calculate, primary),
        HubItem("Разделить чек", "Разделить чек", "С друзьями", Icons.Rounded.Groups, primary),
        HubItem("Цели", "Цели", "$goalsCount накоплений", Icons.Rounded.Flag, primary),
        HubItem("Долги", "Долги", "$debtsCount записей", Icons.Rounded.SwapHoriz, error),
        HubItem("Напоминания", "Напоминания", "$remindersCount активных", Icons.Rounded.NotificationsActive, primary),
        HubItem("Конвертер", "Конвертер", "Курсы валют", Icons.Rounded.CurrencyExchange, primary),
        HubItem("Чеки", "Чеки и выписки", "OCR + импорт", Icons.Rounded.DocumentScanner, primary),
        HubItem("VIP Центр", "VIP Центр", "Умные функции", Icons.Rounded.AutoAwesome, primary),
        HubItem("Общие финансы", "Общие финансы", "Семья, бизнес, профиль", Icons.Rounded.Groups, primary)
    )

    val allItems=(financeItems+planningItems).associateBy { it.page }
    val shown=menuOrder.mapNotNull { allItems[it] }
    val hidden=defaultHubTiles.filterNot { it in menuOrder }.mapNotNull { allItems[it] }
    val scroll=rememberScrollState()
    val haptic=LocalHapticFeedback.current
    val density=LocalDensity.current
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var restoreOpen by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var travel by remember { mutableFloatStateOf(0f) }
    var hideHover by remember { mutableStateOf(false) }
    var hover by remember { mutableStateOf<String?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var rootWidth by remember { mutableIntStateOf(0) }
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var hideBounds by remember { mutableStateOf(Rect.Zero) }
    val tileBounds=remember { mutableMapOf<String,Rect>() }
    val tileOrigins=remember { mutableMapOf<String,Offset>() }

    fun tileAt(pos:Offset):String? = shown.firstOrNull { it.page!=dragging && tileBounds[it.page]?.contains(pos)==true }?.page
    fun updateHover(){
        hideHover=hideBounds.contains(dragPosition)
        hover=if(hideHover)null else tileAt(dragPosition)
    }
    fun clearDrag(){dragging=null;hover=null;hideHover=false;travel=0f}
    fun hideSelected(id:String) {
        onMenuChange(hideMenuTile(menuOrder,id)); selected=null
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    fun moveSelected(step:Int){
        val id=selected?:return
        val from=shown.indexOfFirst { it.page==id }
        val target=shown.getOrNull(from+step)?.page?:return
        if(from>=0) onMenuChange(reorderMenuTile(menuOrder,id,target))
    }
    val edge=with(density){72.dp.toPx()}
    LaunchedEffect(dragging) {
        while(dragging!=null){
            val pos=dragPosition
            if(viewport.contains(pos)){
                val delta=when{
                    pos.y>viewport.bottom-edge -> 18f
                    pos.y<viewport.top+edge -> -18f
                    else -> 0f
                }
                if(delta!=0f){scroll.scrollBy(delta);updateHover()}
            }
            delay(24)
        }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { origin=it.positionInRoot();rootWidth=it.size.width }) {
        Column(Modifier.fillMaxSize()) {
            // Fixed header/drop zone remains reachable from any part of the scroll, even while dragging.
            if(editing){
                Surface(shape=RoundedCornerShape(18.dp),color=finish.shellMid,contentColor=finish.text,border=BorderStroke(1.dp,finish.accent.copy(alpha=.35f))){
                    Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            val hideTint=if(hideHover)Color(0xFFFF9097) else finish.accent
                            ObsidianGlassButton("Скрыть",Modifier.weight(1f)
                                .onGloballyPositioned { hideBounds=it.boundsInRoot() }
                                .border(if(hideHover)2.dp else 0.dp,hideTint,RoundedCornerShape(16.dp)),
                                Icons.Rounded.VisibilityOff,accent=hideTint,enabled=selected!=null
                            ){selected?.let(::hideSelected)}
                            ObsidianGoldButton("Готово",Modifier.weight(1f),Icons.Rounded.Done){
                                clearDrag();editing=false;selected=null
                            }
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            val name=selected?.let{allItems[it]?.title}
                            Text(name?:"Удерживайте и перетаскивайте",Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=finish.text,maxLines=2)
                            IconButton(onClick={moveSelected(-1)},enabled=shown.indexOfFirst{it.page==selected}>0){
                                Icon(Icons.Rounded.ArrowUpward,"Переместить выше",tint=finish.accent)
                            }
                            IconButton(onClick={moveSelected(1)},enabled=shown.indexOfFirst{it.page==selected} in 0 until shown.lastIndex){
                                Icon(Icons.Rounded.ArrowDownward,"Переместить ниже",tint=finish.accent)
                            }
                            TextButton(onClick={restoreOpen=true}){Text("Скрытые (${hidden.size})",color=finish.accent)}
                        }
                        Text("Перетащите на другую карточку или в «Скрыть»",style=MaterialTheme.typography.bodySmall,color=finish.muted)
                    }
                }
            }else{
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ObsidianGlassButton("Настроить меню",Modifier.weight(1f),Icons.Rounded.DragIndicator){editing=true}
                    ObsidianGlassButton("Скрытые (${hidden.size})",Modifier.weight(1f),Icons.Rounded.VisibilityOff){restoreOpen=true}
                }
            }

            Column(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned{viewport=it.boundsInRoot()}.verticalScroll(scroll).padding(top=10.dp,bottom=124.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = finish.shellMid, contentColor = finish.text),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(finish.heroStops))
                        .padding(20.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("PRIVATE WEALTH  •  ATELIER", style = MaterialTheme.typography.labelSmall, color = finish.accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                            Text("VIP Finance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = finish.text)
                            Text("Все инструменты управления капиталом", style = MaterialTheme.typography.bodySmall, color = finish.muted)
                        }
                        Icon(Icons.Rounded.Diamond, contentDescription = null, tint = finish.accent, modifier = Modifier.size(34.dp))
                    }
                }
            }
                val sections=listOf("БЫСТРЫЙ ДОСТУП" to shown.take(11),"ДРУГИЕ РАЗДЕЛЫ" to shown.drop(11))
                sections.filter{it.second.isNotEmpty()}.forEach { (title,items) ->
                    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
                        Text(title,style=MaterialTheme.typography.labelSmall,color=primary,fontWeight=FontWeight.ExtraBold,letterSpacing=1.2.sp,modifier=Modifier.padding(start=4.dp))
                        items.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                row.forEach { item ->
                                    key(item.page) {
                                        HubTileCard(
                                            item=item,
                                            modifier=Modifier.weight(1f).onGloballyPositioned {
                                                tileBounds[item.page]=it.boundsInRoot();tileOrigins[item.page]=it.positionInRoot()
                                            },
                                            selected=editing && selected==item.page,
                                            targeted=hover==item.page,
                                            dragging=dragging==item.page,
                                            onClick={if(editing)selected=item.page else if(item.page=="Разделить чек")onSplitBill() else onNavigate(item.page)},
                                            onEdit={editing=true;selected=item.page},
                                            onDragStart={local->
                                                dragPosition=(tileOrigins[item.page]?:Offset.Zero)+local
                                                editing=true;selected=item.page;dragging=item.page;travel=0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                updateHover()
                                            },
                                            onDrag={delta->dragPosition+=delta;travel+=delta.getDistance();updateHover()},
                                            onDragEnd={
                                                val target=tileAt(dragPosition)
                                                if(travel>12f){
                                                    if(hideBounds.contains(dragPosition)) hideSelected(item.page)
                                                    else if(target!=null) onMenuChange(reorderMenuTile(menuOrder,item.page,target))
                                                }
                                                clearDrag()
                                            },
                                            onDragCancel={clearDrag()}
                                        )
                                    }
                                }
                                if(row.size==1)Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                if(shown.isEmpty()){
                    Text("Меню пусто. Верните разделы через «Скрытые».",color=finish.muted,modifier=Modifier.padding(12.dp))
                }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("СИСТЕМА", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 4.dp))
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenSettings) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.Tune, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Настройки и темы", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            Text("3 премиальные темы, фоны, валюта, PIN и бэкап", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onReplaySplash) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.PlayCircle, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Повторить анимацию запуска", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Посмотреть фирменную заставку VIP Finance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onCheckUpdate) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.SystemUpdate, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Обновление приложения", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Установлена версия ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
        }
        // Floating label follows the held finger; original tile is dimmed until drop.
        dragging?.let { id ->
            val w=with(density){168.dp.toPx()}
            val xy=dragPosition-origin
            Surface(
                modifier=Modifier.zIndex(8f).offset{
                    IntOffset((xy.x-w/2).roundToInt().coerceIn(0,(rootWidth-w).roundToInt().coerceAtLeast(0)),
                        (xy.y-40f).roundToInt().coerceAtLeast(0))
                }.width(168.dp).clearAndSetSemantics {},
                shape=RoundedCornerShape(14.dp),color=finish.inner,contentColor=finish.text,border=BorderStroke(1.dp,finish.accent),shadowElevation=8.dp
            ){
                Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Icon(Icons.Rounded.DragIndicator,null,tint=finish.accent)
                    Text(allItems[id]?.title.orEmpty(),style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,maxLines=2)
                }
            }
        }
    }
    if(restoreOpen){
        VipModalDialog(title="Скрытые разделы",subtitle="Верните разделы в меню без потери данных",badge="МЕНЮ",iconVector=Icons.Rounded.Visibility,
            onDismiss={restoreOpen=false},footer={ObsidianGoldButton("Готово",Modifier.fillMaxWidth(),onClick={restoreOpen=false})}
        ){
            Column(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(hidden.isEmpty())Text("Все разделы отображаются.",color=finish.muted)
                hidden.forEach { item ->
                    ObsidianGlassButton("Вернуть ${item.title}",Modifier.fillMaxWidth(),item.icon){onMenuChange(restoreMenuTile(menuOrder,item.page))}
                }
            }
        }
    }
}

@Composable
private fun HubTileCard(
    item:HubItem,modifier:Modifier=Modifier,selected:Boolean,targeted:Boolean,dragging:Boolean,
    onClick:()->Unit,onEdit:()->Unit,onDragStart:(Offset)->Unit,onDrag:(Offset)->Unit,onDragEnd:()->Unit,onDragCancel:()->Unit
){
    val start by rememberUpdatedState(onDragStart)
    val update by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    val cancel by rememberUpdatedState(onDragCancel)
    val finish=LocalVipFinish.current
    VipCard(
        modifier=modifier.alpha(if(dragging)0.45f else 1f)
            .semantics{onLongClick(label="Переместить или скрыть"){onEdit();true}}
            .pointerInput(item.page){
                detectDragGesturesAfterLongPress(onDragStart={start(it)},onDragEnd={end()},onDragCancel={cancel()}){change,amount->
                    change.consume();update(amount)
                }
            },
        shape=RoundedCornerShape(22.dp),
        borderColor=if(targeted||selected)finish.highlight else item.accent.copy(alpha=.25f),
        containerColor=if(targeted)finish.inner else MaterialTheme.colorScheme.surface,
        onClick=onClick
    ){
        Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                VipVectorBadge(item.icon,item.accent,size=42.dp,cornerRadius=13.dp)
                if(selected||targeted)Icon(Icons.Rounded.DragIndicator,null,tint=finish.accent)
            }
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(item.title,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleSmall,maxLines=1)
                Text(item.subtitle,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
            }
        }
    }
}
