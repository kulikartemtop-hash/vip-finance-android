"""Deterministic cross-source bank alerts through actual Android confirmation UI.
Debug-only protected fixture uses production parser + repository; existing bank-center
suite independently exercises a real NotificationListenerService.
"""
from functional import *

APK = "app/build/outputs/apk/debug/app-debug.apk"

def inject(scenario):
    out = adb("shell","am","broadcast","-n",PKG+"/.BankAccuracyQaReceiver",
        "-a",PKG+".QA_BANK_ACCURACY","--es","scenario",scenario)
    assert "Broadcast completed" in out,out
    time.sleep(.5)

def queue():
    return json.loads(adb("shell","run-as",PKG,"cat","no_backup/bank-review-v1.json"))

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return {n.get("name"):n.text for n in root if n.tag=="string"}

def bank_balance():
    return next(x["balance"] for x in json.loads(prefs()["accounts"]) if x["name"]=="Sber-4582")

def decisions():
    return json.loads(adb("shell","run-as",PKG,"cat","no_backup/bank-check-history-v1.json"))["decisions"]

def restart():
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    for _ in range(4):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow"); continue
        time.sleep(.5)
        break

def fresh():
    adb("install","-g",APK,timeout=90)
    adb("shell","cmd","notification","disallow_listener",PKG+"/.BankNotificationListener",check=False)
    adb("shell","pm","clear",PKG)
    adb("shell","pm","grant",PKG,"android.permission.POST_NOTIFICATIONS",check=False)
    root=ET.Element("map")
    ET.SubElement(root,"string",name="accounts").text=json.dumps([dict(name="Sber-4582",balance=1000,currency="RUB",type="Карта")])
    for key,value in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=key).text=value
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    ET.SubElement(root,"boolean",name="sms_import_enabled",value="false")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
        input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    # First launch creates the application cache. Broadcast after the package is
    # no longer in force-stopped state.
    restart()
    seek("ОБЩИЙ БАЛАНС")
    assert bank_balance()==1000
    return "Fresh synthetic account, no network or private data."

def confirmed_first():
    inject("first")
    restart()
    seek("Добавить операцию?")
    seek("100,00")
    assert bank_balance()==1000
    snap("bank_accuracy_first")
    click("Добавить")
    seek("Сверить баланс?")
    seek("Остатки совпадают",scroll=True)
    click("Оставить как есть")
    assert bank_balance()==900
    assert len(queue())==1 and queue()[0]["operationResolved"],queue()
    return "First confirmation debits 100 once."

def conflicting_second():
    inject("second")
    restart()
    seek("Добавить операцию?")
    seek("Сбер")
    assert bank_balance()==900
    alerts=queue()
    assert len(alerts)==2,alerts
    assert any(not x["operationResolved"] and x["balance"]==800 for x in alerts),alerts
    snap("bank_accuracy_conflicting_second")
    # Possible manual duplicate remains an explicit choice, not a dropped alert.
    click("Всё равно добавить")
    seek("Сверить баланс?")
    seek("Остатки совпадают",scroll=True)
    click("Оставить как есть")
    assert bank_balance()==800
    restart()
    seek("ОБЩИЙ БАЛАНС")
    assert not match(dump()[1],"Добавить операцию?")
    assert sum(x["decision"]=="RECORDED" for x in decisions())==2
    inject("duplicate")
    restart()
    seek("ОБЩИЙ БАЛАНС")
    assert not match(dump()[1],"Добавить операцию?")
    alerts=queue()
    assert len(alerts)==2,alerts
    duplicate=next(x for x in alerts if x["balance"]==800)
    assert duplicate["operationResolved"] and duplicate["balanceResolved"],duplicate
    assert set(duplicate["sources"])=={"Push","SMS"},duplicate
    assert duplicate["balanceObservedAt"]-duplicate["timestamp"]==30000,duplicate
    assert bank_balance()==800
    assert sum(x["decision"]=="RECORDED" for x in decisions())==2
    return "Distinct same-merchant purchase with conflicting balance is confirmable, then actual Push/SMS duplicate remains resolved."

def stale_balance():
    inject("third")
    restart()
    seek("Добавить операцию?")
    _,ns=dump()
    click("Всё равно добавить" if match(ns,"Всё равно добавить") else "Добавить")
    seek("Сверить баланс?")
    seek("650,00",scroll=True)
    assert bank_balance()==700
    before=sum(x["decision"]=="BALANCE_ADJUSTED" for x in decisions())
    # Broadcast does not background the activity; old 650 correction is still displayed.
    inject("newer")
    seek("650,00",scroll=True)
    snap("bank_accuracy_stale")
    click("Скорректировать")
    seek("Сверить баланс?")
    seek("620,00",scroll=True)
    assert bank_balance()==700
    assert sum(x["decision"]=="BALANCE_ADJUSTED" for x in decisions())==before
    snap("bank_accuracy_fresh")
    click("Скорректировать")
    assert bank_balance()==620
    assert sum(x["decision"]=="BALANCE_ADJUSTED" for x in decisions())==before+1
    return "Stale 650 cannot overwrite ledger; only explicit latest 620 correction applies."


def simultaneous_conflicting_balance():
    before=len(queue())
    inject("invalid-amount")
    assert len(queue())==before,"Malformed monetary token entered the queue"
    inject("same-time-a")
    inject("same-time-b")
    restart()
    seek("Добавить операцию?")
    assert bank_balance()==620
    click("Добавить")
    seek("Добавить операцию?")
    assert bank_balance() in (590,600),bank_balance()
    click("Добавить")
    seek("ОБЩИЙ БАЛАНС")
    assert not match(dump()[1],"Сверить баланс?"),"Contradictory timestamp led to an arbitrary correction"
    assert bank_balance()==570,bank_balance()
    assert sum(x["decision"]=="BALANCE_ADJUSTED" for x in decisions())==1
    assert sum(x["decision"]=="RECORDED" for x in decisions())==5
    restart()
    seek("ОБЩИЙ БАЛАНС")
    assert not match(dump()[1],"Сверить баланс?")
    assert bank_balance()==570
    return "Malformed 1.234 refused; both simultaneous operations confirmed but neither contradictory balance applied."

if __name__=="__main__":
    try:
        if test("bank_accuracy_seed",fresh) and test("bank_accuracy_first",confirmed_first):
            if test("bank_accuracy_conflicting",conflicting_second) and test("bank_accuracy_stale",stale_balance):
                test("bank_accuracy_same_time",simultaneous_conflicting_balance)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
        if len(RESULTS)!=5 or any(x["status"]!="PASS" for x in RESULTS): raise SystemExit(1)
