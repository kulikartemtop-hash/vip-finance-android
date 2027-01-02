"""Receipt UI: fiscal QR, manually reviewed item, matching bank operation without debit."""
from functional import *
from signed_candidate_upgrade import start, device_day
from quick_entry import prefs, ledger
from datetime import timedelta
import shlex, base64, tempfile, os
QR_PNG = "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"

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
    from datetime import datetime
    day=datetime(2027,1,2,12,0)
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
    # Real synthetic PNG, generated from fixed fiscal QR payload (no user imagery).
    with tempfile.NamedTemporaryFile(suffix=".png") as f:
        f.write(base64.b64decode(QR_PNG));f.flush()
        adb("shell","mkdir","-p","/sdcard/Pictures")
        adb("push",f.name,"/sdcard/Pictures/QAFiscalReceipt.png")
    adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file:///sdcard/Pictures/QAFiscalReceipt.png")
    time.sleep(2)
    tap(visible("QR из галереи"))
    for _ in range(14):
        _,ns=dump()
        match_file=[n for n in ns if "QAFiscalReceipt" in (n.get("text","")+n.get("content-desc",""))]
        if match_file:
            tap(match_file[0]);break
        browse=match(ns,"Browse") or match(ns,"Обзор")
        if browse:tap(browse[0]);time.sleep(.6);continue
        pictures=match(ns,"Pictures")
        if pictures:tap(pictures[0]);time.sleep(.6);continue
        # Android Photo Picker may show thumbnail accessibility description instead of name.
        images=[n for n in ns if n.get("clickable")=="true" and ("Photo taken" in n.get("content-desc","") or "Image" in n.get("content-desc",""))]
        if len(images)==1:tap(images[0]);break
        time.sleep(1)
    else:raise AssertionError("Synthetic QR image not visible in gallery "+str(values(ns)))
    time.sleep(2)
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
    return "Actual gallery fiscal QR PNG + editable receipt item linked to existing debit; ledger unchanged after restart"
if __name__=="__main__" and not test("savings_receipts",run):raise SystemExit(1)
