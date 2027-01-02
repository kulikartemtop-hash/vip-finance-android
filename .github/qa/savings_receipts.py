"""Receipt UI: fiscal QR, manually reviewed item, matching bank operation without debit."""
from functional import *
from signed_candidate_upgrade import start, device_day
from quick_entry import prefs, ledger
from datetime import timedelta
import shlex

def visible(label):
    for _ in range(25):
        _,ns=dump()
        found=match(ns,label)
        if found and 250<center(found[0])[1]<1630:return found[0]
        if found and center(found[0])[1]<=250:adb("shell","input","swipe",540,800,540,1210,400)
        else:adb("shell","input","swipe",540,1410,540,990,400)
        time.sleep(.5)
    raise AssertionError("Not visible "+label+" "+str(values(ns)))
def field(label,value):
    for _ in range(22):
        _,ns=dump()
        found=[n for n in match(ns,label) if n.get("class","").endswith("EditText")]
        if found and 250<center(found[0])[1]<1620:
            tap(found[0]);adb("shell","input","keyevent","KEYCODE_MOVE_END")
            adb("shell","input","keyevent",*[67]*60)
            adb("shell","input","text",shlex.quote(value.replace(" ","%s")))
            time.sleep(.5)
            if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",adb("shell","dumpsys","input_method")):
                adb("shell","input","keyevent","4")
            return
        if found and center(found[0])[1]<=250:adb("shell","input","swipe",540,800,540,1210,400)
        else:adb("shell","input","swipe",540,1400,540,950,400)
    raise AssertionError("Missing field "+label)
def run():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    day=device_day()-timedelta(days=1)+timedelta(hours=12)
    root=ET.Element("map")
    data={"accounts":[dict(name="QACard",balance=820.2,currency="RUB")],
          "transactions":[dict(id=101,title="QABankPurchase",amount=179.8,income=False,accountName="QACard",currency="RUB",category="Продукты",timestamp=int(day.timestamp()*1000),balanceApplied=True)]}
    for k,v in data.items():ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")):ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start();home();click_menu_tile("Чеки")
    before=ledger()
    qr="t="+day.strftime("%Y%m%dT%H%M")+"&s=179.80&fn=123456&i=42&fp=12345&n=1"
    field("Текст фискального QR",qr);tap(visible("Прочитать QR"))
    seek("Список товаров не содержится в QR")
    field("Текст чека или ручной ввод строк","QAMilk 2 x 89.90 179.80");tap(visible("Распознать строки"))
    field("Магазин","QAStore")
    tap(visible("QABankPurchase"));tap(visible("Связать с операцией"))
    seek("Подтвердите сохранение");assert ledger()==before
    click("Подтвердить",bottom=True);time.sleep(1)
    assert ledger()==before,"Receipt altered real ledger"
    rows=json.loads(prefs().get("smart_receipts","[]"))
    assert len(rows)==1 and rows[0]["transactionId"]==101 and rows[0]["items"][0]["quantity"]==2
    adb("shell","am","force-stop",PKG);start()
    assert ledger()==before
    assert len(json.loads(prefs().get("smart_receipts","[]")))==1
    return "Explicit real fiscal QR + editable receipt item linked to existing debit; ledger unchanged after restart"
if __name__=="__main__" and not test("savings_receipts",run):raise SystemExit(1)
