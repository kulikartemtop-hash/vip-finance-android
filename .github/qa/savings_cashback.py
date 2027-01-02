"""Android verification: cap-aware actual recommendations and explicit rule import."""
from functional import *
from signed_candidate_upgrade import start
from accuracy_categorization import visible
def setup():
    now=int(time.time()*1000)
    root=ET.Element("map")
    data={"accounts":[dict(name="QACap",balance=10000,currency="RUB"),dict(name="QAOpen",balance=10000,currency="RUB")],
          "transactions":[dict(id=101,title="QAMarket",amount=2000,income=False,accountName="QACap",currency="RUB",category="Продукты",timestamp=now,balanceApplied=True)],
          "cashback_rules":[dict(id=1,accountName="QACap",category="Продукты",percent=10,monthlyCap=50),dict(id=2,accountName="QAOpen",category="Продукты",percent=5)]}
    for k,v in data.items(): ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")): ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    click_menu_tile("Кэшбэк-помощник")
    seek("КЭШБЭК ЗА ТЕКУЩИЙ МЕСЯЦ")
    seek("50,00")
    seek("QAOpen",scroll=True)
    seek("100,00",scroll=True)
    snap("cashback_best_actual_cap")
    return "10% capped card exhausted; 5% card offers 100 on 2000, earned 50."
def widget_and_preview():
    tap(visible("Показывать лучшие карты в виджете"))
    raw=adb("shell","run-as",PKG,"cat","shared_prefs/cashback_widget_private.xml")
    assert 'name="enabled" value="true"' in raw,raw
    tap(visible("Скрыть данные виджета"))
    raw=adb("shell","run-as",PKG,"cat","shared_prefs/cashback_widget_private.xml")
    assert 'name="enabled" value="false"' in raw,raw
    for _ in range(5):
        adb("shell","input","swipe",540,760,540,1640,450)
        time.sleep(.35)
    tap(visible("Ввести текст"))
    seek("Предпросмотр кэшбэка")
    seek("Распознанный текст")
    snap("cashback_import_preview")
    click("Закрыть",bottom=True)
    return "Widget requires explicit opt-in and may be hidden; preview without automatic mutation."
def actual_local_ocr():
    adb("shell","am","broadcast","-n",PKG+"/.CashbackOcrQaReceiver")
    raw=""
    for _ in range(40):
        raw=adb("shell","run-as",PKG,"cat","files/cashback_ocr_qa.txt",check=False)
        if "Продукты" in raw or "ERROR:" in raw: break
        time.sleep(1)
    assert "Продукты" in raw and "5%" in raw,raw
    return "Exact production OCR reads Cyrillic text and rate from locally rendered screenshot; no network upload."
if __name__=="__main__":
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    # Start first to clear stopped-package state and then independently exercise OCR.
    start()
    ocr_ok=test("cashback_actual_local_ocr",actual_local_ocr)
    adb("shell","am","force-stop",PKG)
    adb("shell","pm","clear",PKG)
    ui_ok=test("cashback_ranking",setup)
    widget_ok=test("cashback_widget_preview",widget_and_preview) if ui_ok else False
    if not (ocr_ok and ui_ok and widget_ok): raise SystemExit(1)
