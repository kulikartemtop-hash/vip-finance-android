"""Actual local subscription increase and persistent price history."""
from functional import *
from signed_candidate_upgrade import start, device_day
from subscription_stages import visible
from compact_history import navigate_dock
from menu_layout import menu_nodes
from datetime import timedelta

def open_subscriptions():
    navigate_dock("Меню","Настроить меню")
    tap(menu_nodes("Радар подписок")[0])
    seek("РАДАР ПОДПИСОК • В МЕСЯЦ")

def home():
    navigate_dock("Главная","ОБЩИЙ БАЛАНС")

def scenario():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    now=device_day()-timedelta(days=1)
    timestamp=int((now+timedelta(hours=12)).timestamp()*1000)
    root=ET.Element("map")
    data={"accounts":[dict(name="QACard",balance=850,currency="RUB",type="Карта")],
          "transactions":[dict(id=20,title="QAPlus",amount=150,income=False,accountName="QACard",currency="RUB",category="Подписки",timestamp=timestamp,balanceApplied=True)],
          "subscriptions":[dict(id=10,name="QAPlus",amount=100,currency="RUB",accountName="QACard",period="Месяц",intervalCount=3,nextDate=now.strftime("%d.%m.%Y"),active=True)]}
    for k,v in data.items(): ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    assert_amount("price_before",850)
    open_subscriptions()
    visible("Обнаружено подорожание")
    visible("переплата за год")
    assert "200,00" in " | ".join(values(snap("subscription_price_increase")))
    tap(visible("Проверить цену"))
    seek("Подтвердить новую цену?")
    click("Отмена",bottom=True)
    tap(visible("Проверить цену"))
    click("Обновить цену",bottom=True)
    tap(visible("История стоимости"))
    seek("Подтверждённый платёж")
    snap("subscription_price_history")
    click("Закрыть",bottom=True)
    home()
    assert_amount("price_after_confirmation",850)
    adb("shell","am","force-stop",PKG); start()
    open_subscriptions()
    tap(visible("История стоимости"))
    seek("Подтверждённый платёж")
    snap("subscription_price_history_restart")
    click("Закрыть",bottom=True)
    prefs=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    stored=json.loads(prefs.find("string[@name='subscriptions']").text)
    assert stored[0]["amount"]==150 and str(20) in stored[0]["priceReviewed"],stored
    home()
    assert_amount("price_after_restart",850)
    return "Exact booked increase 100→150, quarterly annual extra 200, confirmation only, price history and balance persisted"

if __name__=="__main__":
    if not test("subscription_price_increase",scenario): raise SystemExit(1)
