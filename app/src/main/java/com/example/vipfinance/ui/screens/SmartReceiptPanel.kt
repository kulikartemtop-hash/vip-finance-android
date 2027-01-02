package com.example.vipfinance.ui.screens
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.BinaryBitmap
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun decodeReceiptQr(bitmap:Bitmap):String {
    val ratio=(1800f/maxOf(bitmap.width,bitmap.height)).coerceAtMost(1f)
    val b=if(ratio<1f)Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),(bitmap.height*ratio).toInt().coerceAtLeast(1),true)else bitmap
    try {
        val p=IntArray(b.width*b.height)
        b.getPixels(p,0,b.width,0,0,b.width,b.height)
        return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width,b.height,p)))).text
    }finally{if(b!==bitmap)b.recycle()}
}
private data class ItemDraft(val name:String="",val count:String="1",val unitPrice:String="",val line:String="",val category:String="Без категории",val unit:String="шт"){
    fun parsed():ReceiptItem? {
        val q=receiptNumber(count)?:return null;val p=receiptNumber(unitPrice)?:return null;val sum=receiptNumber(line)?:return null
        return ReceiptItem(name.trim(),q,p,sum,category,unit.trim()).takeIf{it.name.isNotBlank()&&it.unit.isNotBlank()&&kotlin.math.abs(q*p-sum)<0.02}
    }
}
@Composable
internal fun SmartReceiptPanel(accounts:List<Account>,categories:List<Category>,tx:List<Transaction>,receipts:List<SavedReceipt>,hideBalances:Boolean,
    onSave:(SavedReceipt,String,Long?,Boolean)->Boolean){
    val context=LocalContext.current; val scope=rememberCoroutineScope()
    var raw by remember{mutableStateOf("")};var qr by remember{mutableStateOf("")};var merchant by remember{mutableStateOf("")}
    var amount by remember{mutableStateOf("")};var date by remember{mutableStateOf(receiptDateString(System.currentTimeMillis()))}
    var accountName by remember{mutableStateOf(accounts.firstOrNull{!it.hidden}?.name.orEmpty())}
    var currency by remember{mutableStateOf(accounts.firstOrNull{!it.hidden}?.currency?:"RUB")}
    var items by remember{mutableStateOf(emptyList<ItemDraft>())};var key by remember{mutableStateOf("")};var feedback by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)};var confirm by remember{mutableStateOf<String?>(null)};var selectedLink by remember{mutableStateOf<Long?>(null)}
    var prepared by remember{mutableStateOf(false)}
    var relink by remember{mutableStateOf<Pair<SavedReceipt,Transaction>?>(null)}
    fun applyText(value:String){
        raw=value;items=parseReceiptItems(value,categories).map{ItemDraft(it.name,it.quantity.toString(),it.unitPrice.toString(),it.lineTotal.toString(),it.category,it.unit)}
        val d=parseReceiptDraft(value,accounts.firstOrNull{it.name==accountName},categories)
        if(d!=null&&key.isBlank()){amount=d.amount.toString();merchant=d.title;date=receiptDateString(d.timestamp);currency=d.currency}
        prepared=true;feedback="Проверьте распознанные строки, сумму и дату. Остальные строки можно добавить вручную."
    }
    fun applyQr(value:String){
        qr=value
        val fiscal=parseFiscalReceipt(value)
        if(fiscal==null){feedback="Не удалось прочитать фискальный QR покупки. Поддерживается формат t/s/fn/i/fp/n=1.";return}
        key=fiscal.key;date=receiptDateString(fiscal.timestamp);currency="RUB";amount=fiscal.total.toString()
        if(accounts.none{it.name==accountName&&it.currency=="RUB"})accountName=accounts.firstOrNull{!it.hidden&&it.currency=="RUB"}?.name.orEmpty()
        prepared=true;feedback="QR содержит дату, сумму и реквизиты. Список товаров не содержится в QR: добавьте фото или строки."
    }
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null){busy=true;scope.launch{
            runCatching{recognizeRussianText(context,uri)}.onSuccess{applyText(it)}.onFailure{feedback="Не удалось распознать фото. Введите текст вручную."};busy=false
        }}
    }
    val qrGallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null){busy=true;scope.launch{
            runCatching{withContext(Dispatchers.IO){
                val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}
                require(opts.outWidth>0&&opts.outHeight>0)
                val sample=(maxOf(opts.outWidth,opts.outHeight)/1800).coerceAtLeast(1)
                val b=context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}?:error("image")
                try{decodeReceiptQr(b)}finally{b.recycle()}
            }}.onSuccess{applyQr(it)}.onFailure{feedback="QR не найден. Попробуйте более чёткое фото или вставьте его текст."};busy=false
        }}
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->
        if(bitmap!=null){busy=true;scope.launch{
            runCatching{withContext(Dispatchers.Default){decodeReceiptQr(bitmap)}}.onSuccess{applyQr(it)}.onFailure{feedback="QR не найден. Используйте фото QR из галереи."};busy=false
        }}
    }
    fun reset(){raw="";qr="";merchant="";amount="";date=receiptDateString(System.currentTimeMillis());items=emptyList();key="";prepared=false;selectedLink=null}
    val parsedItems=items.mapNotNull{it.parsed()}
    val account=accounts.firstOrNull{it.name==accountName&&!it.hidden&&it.currency==currency}
    val draft=SavedReceipt(System.currentTimeMillis(),merchant,receiptDate(date)?:0L,currency,receiptNumber(amount)?:0.0,parsedItems,fiscalKey=key)
    val duplicate=receipts.any{key.isNotBlank()&&it.fiscalKey==key}
    val matches=receiptMatches(draft,account,tx,receipts)
    val alreadyLinked=tx.any{t->receiptMatches(draft,account,listOf(t),emptyList()).isNotEmpty()&&receipts.any{it.transactionId==t.id}}
    val valid=prepared&&receiptValid(draft)&&parsedItems.size==items.size&&!duplicate
    VipCard(modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Умные чеки • локально",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text("Фото и QR обрабатываются на телефоне. Сохраняются только проверенные текстовые данные.")
            Button(onClick={photo.launch("image/*")},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Выбрать фото чека")}
            OutlinedButton(onClick={qrGallery.launch("image/*")},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("QR из галереи")}
            OutlinedButton(onClick={runCatching{camera.launch(null)}.onFailure{feedback="Камера недоступна. Используйте галерею."}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Сканировать QR камерой")}
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            ReceiptField(qr,{qr=it},"Текст фискального QR")
            TextButton(onClick={applyQr(qr)},enabled=qr.isNotBlank()&&!busy){Text("Прочитать QR")}
            OutlinedTextField(raw,{raw=it},label={Text("Текст чека или ручной ввод строк")},modifier=Modifier.fillMaxWidth(),minLines=2)
            TextButton(onClick={applyText(raw)},enabled=raw.isNotBlank()&&!busy){Text("Распознать строки")}
            TextButton(onClick={prepared=true}){Text("Заполнить чек вручную")}
            if(feedback.isNotBlank())Text(feedback,color=MaterialTheme.colorScheme.primary)
            if(prepared){
                ReceiptField(merchant,{merchant=it},"Магазин")
                ReceiptField(date,{date=it},"Дата и время (дд.мм.гггг чч:мм)")
                if((receiptDate(date) ?: 0L)>System.currentTimeMillis())Text("Дата чека не может быть в будущем. Исправьте дату и время.",color=MaterialTheme.colorScheme.error)
                ReceiptField(amount,{amount=it},"Итог чека")
                Row(Modifier.horizontalScroll(rememberScrollState())){listOf("RUB","USD","EUR","GBP","CNY","JPY","CHF").forEach{c->FilterChip(currency==c,{currency=c},label={Text(c)})}}
                Text("Товары ("+items.size+")",fontWeight=FontWeight.Bold)
                items.forEachIndexed{i,d->
                    fun change(new:ItemDraft){items=items.mapIndexed{j,old->if(j==i)new else old}}
                    HorizontalDivider()
                    ReceiptField(d.name,{change(d.copy(name=it))},"Товар "+(i+1))
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedTextField(d.count,{change(d.copy(count=it))},label={Text("Кол-во")},modifier=Modifier.weight(1f),singleLine=true)
                        OutlinedTextField(d.unit,{change(d.copy(unit=it))},label={Text("Ед.")},modifier=Modifier.weight(1f),singleLine=true)
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedTextField(d.unitPrice,{change(d.copy(unitPrice=it))},label={Text("Цена/ед.")},modifier=Modifier.weight(1f),singleLine=true)
                        OutlinedTextField(d.line,{change(d.copy(line=it))},label={Text("Сумма строки")},modifier=Modifier.weight(1f),singleLine=true)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        (listOf("Без категории")+categories.filter{it.kind=="expense"}.map{it.name}).distinct().forEach{c->FilterChip(c==d.category,{change(d.copy(category=c))},label={Text(c)})}
                    }
                    TextButton(onClick={items=items.filterIndexed{j,_->j!=i}}){Text("Удалить строку")}
                }
                OutlinedButton(onClick={items=items+ItemDraft()},enabled=items.size<200){Text("Добавить товар")}
                if(items.isNotEmpty()&&parsedItems.size!=items.size)Text("Проверьте количество, цену и сумму каждой строки.",color=MaterialTheme.colorScheme.error)
                if(parsedItems.isNotEmpty()&&kotlin.math.abs(parsedItems.sumOf{it.lineTotal}-draft.total)>0.02)Text("Сумма товаров отличается от итога: проверьте скидки и пропущенные строки.",color=MaterialTheme.colorScheme.error)
                Text("Счёт для сопоставления")
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){accounts.filter{!it.hidden&&it.currency==currency}.forEach{a->FilterChip(a.name==accountName,{accountName=a.name;selectedLink=null},label={Text(a.name)})}}
                if(duplicate)Text("Этот фискальный чек уже сохранён.",color=MaterialTheme.colorScheme.error)
                if(alreadyLinked)Text("Похожая операция уже связана с чеком. Не создавайте повторный расход.")
                if(matches.isNotEmpty()){
                    Text("Возможные совпадения: выберите существующую операцию",fontWeight=FontWeight.Bold)
                    matches.forEach{t->FilterChip(t.id==selectedLink,{selectedLink=t.id},label={Text(t.title+" • "+t.accountName+" • "+receiptDateString(t.timestamp))})}
                    Button(onClick={confirm="link"},enabled=valid&&account!=null&&matches.any{it.id==selectedLink}){Text("Связать с операцией")}
                }
                Button(onClick={confirm="save"},enabled=valid,modifier=Modifier.fillMaxWidth()){Text("Сохранить чек без списания")}
                OutlinedButton(onClick={confirm="new"},enabled=valid&&account!=null&&matches.isEmpty()&&!alreadyLinked,modifier=Modifier.fillMaxWidth()){Text("Создать новый расход")}
                TextButton(onClick={reset();feedback=""}){Text("Отменить чек")}
            }
        }
    }
    if(confirm!=null) AlertDialog(onDismissRequest={confirm=null}, title={Text("Подтвердите сохранение")},text={Text(when(confirm){"new"->"Создать отдельный расход на указанном счёте?";"link"->"Привязать к существующей операции без повторного списания?";else->"Сохранить историю товаров без изменения баланса?"})},confirmButton={TextButton(onClick={
        val ok=onSave(draft,accountName,if(confirm=="link")selectedLink else null,confirm=="new")
        confirm=null;if(ok){reset();feedback="Чек сохранён."}else feedback="Не удалось сохранить. Проверьте сумму, счёт и существующие чеки."
    }){Text("Подтвердить")}},dismissButton={TextButton(onClick={confirm=null}){Text("Отмена")}})
    VipCard(modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Сохранённые чеки",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            if(receipts.isEmpty())Text("Пока нет чеков.")
            receipts.sortedByDescending{it.timestamp}.take(30).forEach{r->
                Text(r.merchant+" • "+receiptDateString(r.timestamp),fontWeight=FontWeight.Bold)
                Text((if(hideBalances)"••••" else money(r.total,r.currency))+" • "+r.items.size+" товаров"+(if(r.transactionId!=null&&tx.any{it.id==r.transactionId})" • связан с операцией" else ""))
                r.items.forEach{x->Text(x.name+" · "+x.quantity+" "+x.unit+(if(hideBalances)"" else " · "+money(x.lineTotal,r.currency)))}
                if(tx.none{it.id==r.transactionId}) {
                    if(r.transactionId!=null)Text("Связанная операция удалена. Чек сохранён для истории цен.")
                    receiptMatches(r,null,tx,receipts).filter{t->accounts.any{!it.hidden&&it.name==t.accountName&&it.currency==t.currency}}.forEach{t->
                        TextButton(onClick={relink=r to t}){Text("Связать позже: "+t.title+" • "+t.accountName+" • "+receiptDateString(t.timestamp))}
                    }
                }
                HorizontalDivider()
            }
        }
    }
    relink?.let{(receipt,operation)-> AlertDialog(onDismissRequest={relink=null},title={Text("Связать сохранённый чек?")},text={Text("Привязать к "+operation.title+" без повторного списания?")},confirmButton={TextButton(onClick={
        val ok=onSave(receipt,operation.accountName,operation.id,false);relink=null;feedback=if(ok)"Чек связан." else "Операция недоступна."
    }){Text("Подтвердить")}},dismissButton={TextButton(onClick={relink=null}){Text("Отмена")}}) }
    PriceHistoryPanel(receipts = receipts.flatMap { r -> r.items.mapIndexedNotNull { i,item -> PriceObservation.fromReceipt(r.id,i,r.merchant,r.timestamp,r.currency,item.name,item.quantity,item.unit,item.lineTotal) } }, hideBalances = hideBalances)
}
@Composable private fun ReceiptField(value:String,change:(String)->Unit,label:String){OutlinedTextField(value,change,label={Text(label)},singleLine=true,modifier=Modifier.fillMaxWidth())}
