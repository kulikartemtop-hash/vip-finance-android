"""Real Android QA for permission-preserving listener recovery and missed bank pushes."""
from functional import *

TAPP="com.idamob.tinkoff.android"
COMP=PKG+"/.BankNotificationListener"
FIXTURE=os.environ["TBANK_FIXTURE_APK"]

def granted():
    return PKG in adb("shell","settings","get","secure","enabled_notification_listeners")

def wait_grant(timeout=18):
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        if granted(): return
        time.sleep(.5)
    raise AssertionError("Android did not persist listener permission: "+adb("shell","settings","get","secure","enabled_notification_listeners"))

def wait_ui(label, timeout=35):
    limit=time.monotonic()+timeout
    while time.monotonic()<limit:
        _,ns=dump()
        if match(ns,label): return match(ns,label)[0]
        time.sleep(.6)
    raise AssertionError(f"Missing {label}: {values(ns)}")

def launch():
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,ns=dump()
    for label in ("Allow","Разрешить","Позже"):
        if match(ns,label): click(label)

def post(scenario):
    adb("shell","am","start","-W","-n",TAPP+"/ru.vtb24.mobilebanking.android.PostActivity","--es","scenario",scenario)
    time.sleep(2)

def open_center():
    click_menu_tile("Центр банковской сверки")
    wait_ui("Последняя проверка")

def seed():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("install","-g",FIXTURE,timeout=90)
    adb("shell","cmd","notification","disallow_listener",COMP,check=False)
    adb("shell","pm","clear",PKG)
    root=ET.Element("map")
    ET.SubElement(root,"string",name="accounts").text=json.dumps([dict(name="Т-Банк 1234",balance=2000,currency="RUB",type="Карта")],ensure_ascii=False)
    for k,v in (("style","titanium_carbon"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    ET.SubElement(root,"boolean",name="sms_import_enabled",value="false")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    launch()
    wait_ui("ОБЩИЙ БАЛАНС")
    assert_amount("reconnect_seed",2000)
    open_center()
    wait_ui("Нет доступа")
    assert not granted()
    click("Проверить сейчас",scroll=True)
    time.sleep(3)
    assert not granted(), "App must never grant itself notification access"
    home()
    return "No permission is granted by the app; synthetic ledger untouched"

def grant_once():
    adb("shell","cmd","notification","allow_listener",COMP)
    wait_grant()
    time.sleep(2)
    open_center()
    click("Проверить сейчас",scroll=True)
    wait_ui("Доступ есть")
    home()
    return "Authorized once; real listener receives Android connection"

def intentional_unbind():
    assert granted()
    adb("logcat","-c")
    adb("shell","am","broadcast","-n",PKG+"/.PushRecoveryQaReceiver","-a",PKG+".QA_UNBIND_PUSH")
    deadline=time.monotonic()+35
    while time.monotonic()<deadline:
        logs=adb("logcat","-d","-s","VipBankPush:I")
        if "QA listener unbind requested" in logs and "Listener rebind requested" in logs and "Listener connected" in logs: break
        time.sleep(.8)
    assert "QA listener unbind requested" in logs and "Listener rebind requested" in logs and "Listener connected" in logs,logs
    assert granted(), "Permission was not toggled"
    open_center()
    click("Проверить сейчас",scroll=True)
    wait_ui("Доступ есть")
    snap("recovered_push_access")
    home()
    return "Actual requestUnbind and automatic requestRebind produce a new connection without permission changes"

def missed_purchase():
    # Stop only the synthetic app process; keep the existing notification listener grant.
    adb("shell","am","force-stop",PKG)
    assert granted()
    post("merchant")
    assert granted()
    launch()
    wait_ui("Добавить операцию?")
    wait_ui("700,50")
    wait_ui("Т-Банк 1234")
    snap("recovered_tbank_purchase")
    click("Добавить")
    wait_ui("Сверить баланс?")
    wait_ui("1 290,00")
    click("Скорректировать")
    home()
    assert_amount("recovered_tbank_balance",1290)
    assert granted()
    adb("shell","am","force-stop",PKG)
    launch()
    wait_ui("ОБЩИЙ БАЛАНС")
    assert_amount("no_duplicate_after_reconnect",1290)
    open_center()
    click("Проверить сейчас",scroll=True)
    wait_ui("Доступ есть")
    wait_ui("Нет ожидающих решений")
    snap("recovered_scan_no_duplicates")
    return "Missed T-Bank merchant notification processed on relaunch; amount and independent balance verified without duplicates"

if __name__=="__main__":
    if test("denied",seed) and test("grant_once",grant_once):
        test("automatic_rebind",intentional_unbind)
        test("missed_merchant_purchase",missed_purchase)
    (OUT/"reconnect_results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("RECONNECT_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if len(RESULTS)!=4 or any(x["status"]!="PASS" for x in RESULTS): raise SystemExit(1)
