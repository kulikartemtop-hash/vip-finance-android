"""Receipt UI: fiscal QR, manually reviewed item, matching bank operation without debit."""
from functional import *
from signed_candidate_upgrade import start, device_day
from quick_entry import prefs, ledger
from datetime import timedelta
import shlex, base64, tempfile, os
QR_PNG = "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"

def move_up():
    adb("shell","input","swipe",540,540,540,1500,300);time.sleep(.35)
def move_down():
    adb("shell","input","swipe",540,1400,540,850,400);time.sleep(.45)
def to_top():
    for _ in range(20):
        _,ns=dump()
        if match(ns,"Умные чеки • локально"):return
        move_up()
    raise AssertionError("Receipt header not found "+str(values(ns)))
def visible(label):
    # First try current page; on failure restart from top so a previous seek
    # never traps a later locator below the desired control.
    for pass_no in range(2):
        if pass_no:to_top()
        for _ in range(15 if pass_no else 4):
            _,ns=dump()
            found=match(ns,label)
            if found and 250<center(found[0])[1]<1630:return found[0]
            if found and center(found[0])[1]<=250:move_up()
            else:move_down()
    raise AssertionError("Not visible "+label+" "+str(values(ns)))
def field(label,value):
    to_top()
    for _ in range(20):
        _,ns=dump()
        fields=[n for n in ns if n.get("class","").endswith("EditText")]
        found=[n for n in match(fields,label)]
        if not found:
            # Compose can expose the floating label as a separate TextView.
            # Locate its corresponding editable field geometrically from the
            # actual hierarchy, not from an arbitrary positional index.
            labels=match(ns,label)
            for item in labels:
                x1,y1,x2,y2=bounds(item)
                candidates=[n for n in fields if bounds(n)[0]<=x1<=bounds(n)[2] and
                    bounds(n)[1]-80<=y1<=bounds(n)[3]+30]
                if len(candidates)==1:found=candidates;break
        if found and 250<center(found[0])[1]<1620:
            print("RECEIPT FIELD",label,found[0].attrib,flush=True)
            tap(found[0]);adb("shell","input","keyevent","KEYCODE_MOVE_END")
            adb("shell","input","keyevent",*[67]*60)
            adb("shell","input","text",shlex.quote(value.replace(" ","%s")))
            time.sleep(.5)
            if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",adb("shell","dumpsys","input_method")):
                adb("shell","input","keyevent","4")
            time.sleep(.3)
            return
        if found and center(found[0])[1]<=250:move_up()
        else:move_down()
    raise AssertionError("Missing field "+label+" "+str(values(ns)))
def run():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    from datetime import datetime
    day=datetime(2026,12,31,12,0)
    root=ET.Element("map")
    data={"accounts":[dict(name="QACard",balance=820.2,currency="RUB")],
          "transactions":[dict(id=101,title="QABankPurchase",amount=179.8,income=False,accountName="QACard",currency="RUB",category="Продукты",timestamp=int(day.timestamp()*1000),balanceApplied=True)]}
    for k,v in data.items():ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")):ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start();home();click_menu_tile("Чеки и выписки")
    before=ledger()
    print("LEDGER BEFORE RECEIPT",json.dumps(before,ensure_ascii=False),flush=True)
    assert len(before[0])==1 and before[0][0]["balance"]==820.2
    assert len(before[1])==1 and before[1][0]["id"]==101 and before[1][0]["amount"]==179.8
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
    after=ledger()
    print("LEDGER AFTER RECEIPT",json.dumps(after,ensure_ascii=False),flush=True)
    assert after==before, "Receipt altered real ledger: before="+str(before)+" after="+str(after)
    assert len(after[0])==1 and after[0][0]["balance"]==820.2 and len(after[1])==1 and after[1][0]["amount"]==179.8
    rows=json.loads(prefs().get("smart_receipts","[]"))
    assert len(rows)==1 and rows[0]["transactionId"]==101 and rows[0]["items"][0]["quantity"]==2
    adb("shell","am","force-stop",PKG);start()
    assert ledger()==before
    assert len(json.loads(prefs().get("smart_receipts","[]")))==1
    return "Actual gallery fiscal QR PNG + editable receipt item linked to existing debit; ledger unchanged after restart"
if __name__=="__main__" and not test("savings_receipts",run):raise SystemExit(1)
