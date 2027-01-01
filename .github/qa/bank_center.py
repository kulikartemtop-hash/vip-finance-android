from functional import *
from financial_pulse import select_theme
from datetime import datetime

def scroll_center(label):
    # A scrolling card can appear in the accessibility tree even behind the
    # floating navigation dock. Require the complete target to be above the
    # measured dock before taking screenshots or tapping real controls.
    for _ in range(16):
        _,ns=dump()
        screen_height=max(bounds(n)[3] for n in ns)
        dock=[]
        for node in ns:
            if bounds(node)[1]<screen_height/2: continue
            labels={item.get("text") for item in node.iter("node")}
            if {"Главная","Меню"} <= labels: dock.append(bounds(node)[1])
        assert dock, "Bottom navigation is missing"
        options=match(ns,label)
        if options and bounds(options[0])[1]>250 and bounds(options[0])[3]<min(dock)-8:
            print(f"VISIBLE {label} bounds={bounds(options[0])}, dock_top={min(dock)}",flush=True)
            return options[0]
        if options and bounds(options[0])[1]<=250:
            adb("shell","input","swipe",540,800,540,1160,420)
        else:
            adb("shell","input","swipe",540,1420,540,1050,420)
        time.sleep(.5)
    raise AssertionError(f'Center label {label} not fully visible above dock: {values(ns)}')

APK = "app/build/outputs/apk/debug/app-debug.apk"
FIXTURE = os.environ.get("BANK_FIXTURE_APK")
THEMES = [("Graphite Gold","graphite_gold"),("Royal Sapphire","royal_sapphire"),("Titanium Carbon","titanium_carbon")]

def start():
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    for _ in range(5):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow"); continue
        if match(ns,"Позже"): click("Позже"); continue
        if match(ns,"Проверить позже"): click("Проверить позже"); continue
        if match(ns,"ОБЩИЙ БАЛАНС"): break
        time.sleep(.5)
    seek("ОБЩИЙ БАЛАНС")

def fresh():
    adb("install","-g",APK,timeout=90)
    adb("shell","cmd","notification","disallow_listener",PKG+"/.BankNotificationListener",check=False)
    adb("shell","pm","clear",PKG)
    adb("shell","pm","grant",PKG,"android.permission.POST_NOTIFICATIONS",check=False)
    adb("shell","pm","grant",PKG,"android.permission.READ_SMS",check=False)
    adb("shell","pm","grant",PKG,"android.permission.RECEIVE_SMS",check=False)
    # The only seeded wallet entries are synthetic emulator data.
    root=ET.Element("map")
    a=[dict(name="VTB-4582",balance=1000,currency="RUB",type="Карта"),
       dict(name="Sber-4582",balance=500,currency="RUB",type="Карта")]
    ET.SubElement(root,"string",name="accounts").text=json.dumps(a)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    ET.SubElement(root,"boolean",name="sms_import_enabled",value="false")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
        input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    assert_amount("bank_center_initial_balance",1500)
    return "Fresh synthetic accounts, bank SMS disabled at first launch"

def center_screen():
    click_menu_tile("Центр банковской сверки")
    seek("БАНКОВСКАЯ СВЕРКА")
    time.sleep(2)

def history_json():
    raw=adb("shell","run-as",PKG,"cat","no_backup/bank-check-history-v1.json")
    return json.loads(raw)

def denied_and_manual():
    center_screen()
    seek("Последняя проверка")
    seek("Нет доступа")
    initial=history_json()
    assert any(x["trigger"]=="LAUNCH" for x in initial["checks"]),initial
    click("Проверить сейчас",scroll=True)
    time.sleep(3)
    assert history_json()["checks"][0]["trigger"]=="MANUAL",history_json()
    snap("bank_center_no_access")
    home()
    assert_amount("bank_center_denied_no_change",1500)
    return "Launch and manual history persist; disabled sources do not create ledger entries"

def post(scenario):
    adb("shell","am","start","-W","-n","ru.vtb24.mobilebanking.android/.PostActivity","--es","scenario",scenario)
    time.sleep(2)
    adb("shell","am","start","-W","-n",PKG+"/.MainActivity",check=False)
    time.sleep(2)

def confirm_and_skip():
    assert FIXTURE, "BANK_FIXTURE_APK required"
    adb("install","-g",FIXTURE,timeout=90)
    adb("shell","cmd","notification","allow_listener",PKG+"/.BankNotificationListener")
    time.sleep(2)
    post("purchase")
    seek("Добавить операцию?")
    seek("VTB-4582")
    seek("250,00")
    click("Добавить")
    seek("Сверить баланс?")
    seek("750,00")
    seek("700,00",scroll=True)
    click("Скорректировать")
    home()
    assert_amount("bank_center_confirmed",1200)
    post("otp")
    _,ns=dump()
    assert "Добавить операцию?" not in values(ns)
    assert_amount("bank_center_otp_ignored",1200)
    post("unknown")
    seek("Добавить операцию?")
    seek("Выберите счёт или карту")
    # Some Compose builds report enabled=True on the nested Text even though its Button is disabled.
    # Exercise the actual control instead: without an account selection the dialog must stay open and no decision is recorded.
    before=history_json()["decisions"]
    snap("bank_center_unmatched_no_account")
    click("Добавить")
    seek("Добавить операцию?")
    seek("Выберите счёт или карту")
    assert history_json()["decisions"]==before,history_json()
    # Nested themed pickers must be real, cancelable, and leave the ledger untouched.
    click("Выберите счёт или карту",scroll=True)
    seek("ДОСТУПНЫЕ ВАРИАНТЫ")
    snap("bank_modal_account_picker")
    click("VTB-4582")
    seek("Добавить операцию?")
    seek("VTB-4582",scroll=True)
    click("Категория:",scroll=True)
    seek("Выбрать категорию")
    snap("bank_modal_category_picker")
    click("Отмена")
    seek("Добавить операцию?")
    assert history_json()["decisions"]==before,history_json()
    click("Не добавлять")
    home()
    assert_amount("bank_center_skipped",1200)
    decisions=history_json()["decisions"]
    for action in ("RECORDED","BALANCE_ADJUSTED","SKIPPED"):
        assert any(x["decision"]==action for x in decisions),decisions
    return "Real pushes: explicit operation and balance decisions recorded; OTP ignored; unmatched card not auto-recorded"

def pending_and_refresh():
    # An additional, real fresh fixture; leave pending for screenshots.
    post("manual")
    seek("Добавить операцию?")
    click("Проверить позже")
    center_screen()
    click("Проверить сейчас",scroll=True)
    time.sleep(3)
    last=history_json()["checks"][0]
    assert last["trigger"]=="MANUAL" and last["operations"]==1 and last["push"]["status"]=="READY",last
    raw=json.dumps(history_json())
    assert "4582" not in raw and "amount" not in raw and "Market" not in raw
    home()
    assert_amount("bank_center_pending_unchanged",1200)
    return "Manual refresh saw one pending unique operation, history contains no raw content, ledger unchanged"

def choose(title,key):
    home()
    select_theme(title)
    time.sleep(2)
    _,ns=dump()
    if match(ns,"Проверить позже"): click("Проверить позже")
    center_screen()
    seek("Последняя проверка")
    snap("bank_center_"+key)
    tap(scroll_center("К подтверждениям"))
    seek("Добавить операцию?")
    snap("bank_modal_"+key)
    click("Проверить позже")
    # Return to the same scroll position: the pending card is still present.
    scroll_center("Ожидают подтверждения")
    scroll_center("История проверок")
    snap("bank_history_"+key)
    scroll_center("История решений")
    scroll_center("Остаток скорректирован")
    snap("bank_decisions_"+key)
    return "Real app center, checks and decision history in selected theme"

def restart_and_verify():
    adb("shell","am","force-stop",PKG)
    start()
    assert_amount("bank_center_restart_no_duplicate",1200)
    center_screen()
    scroll_center("Ожидают подтверждения")
    scroll_center("ВТБ")
    assert any(x["decision"]=="RECORDED" for x in history_json()["decisions"])
    return "Decision history and pending operations survive restart, no duplicates"

try:
    if test("fresh",fresh) and test("denied_and_manual",denied_and_manual) and test("confirmation_and_otp",confirm_and_skip) and test("pending_and_refresh",pending_and_refresh):
        for title,key in THEMES: test(key,lambda t=title,k=key:choose(t,k))
        test("restart_and_verify",restart_and_verify)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if len(RESULTS)!=8 or any(x["status"]!="PASS" for x in RESULTS): raise SystemExit(1)
