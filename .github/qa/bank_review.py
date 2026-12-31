from functional import *
from pathlib import Path

CURRENT = os.environ["CURRENT_DEBUG_APK"]
PREVIOUS = os.environ["PREVIOUS_DEBUG_APK"]
FIXTURE = os.environ["BANK_FIXTURE_APK"]

def start(wait_for_update=False, expect_bank=False):
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    for i in range(8):
        _,ns=dump()
        if match(ns,"VIP UPDATE") and match(ns,"Позже"):
            snap("old_version_update_detected")
            tap(match(ns,"Позже")[0])
            wait_for_update=False
            continue
        permission=next((match(ns,label)[0] for label in ("Allow","Разрешить") if match(ns,label)),None)
        if permission is not None:
            tap(permission)
            continue
        if expect_bank and match(ns,"Добавить операцию?"):
            return
        if not expect_bank and match(ns,"ОБЩИЙ БАЛАНС") and (not wait_for_update or i>=4):
            return
        time.sleep(1)
    seek("Добавить операцию?" if expect_bank else "ОБЩИЙ БАЛАНС")
def restart(expect_bank=False):
    adb("shell","am","force-stop",PKG)
    start(expect_bank=expect_bank)
def fresh():
    adb("install","-g",CURRENT,timeout=90)
    start()
    snap("fresh_install")
    assert "Добавить операцию?" not in values(dump()[1])
    adb("uninstall",PKG)
    return "New build clean install and no phantom alerts"
def upgrade():
    adb("install","-g",PREVIOUS,timeout=90)
    start(wait_for_update=True)
    new_account("VTB-4582",1000)
    new_account("Sber-4582",500)
    assert_amount("old_version_seed",1500)
    print("SYNTHETIC_SMS_SENT "+adb("emu","sms","send","900","Purchase card 4582 100 RUB Balance 400 RUB"),flush=True)
    time.sleep(2)
    adb("shell","am","force-stop",PKG)
    adb("install","-r","-g",CURRENT,timeout=90)
    start()
    assert_amount("upgraded_unchanged",1500)
    return "Debug upgrade from v16.0.1 preserved both balances; old SMS did not modify ledger"
def find_setting(label):
    for _ in range(12):
        _,ns=dump()
        found=match(ns,label)
        if found: return found[0]
        adb("shell","input","swipe",540,1580,540,620,450)
        time.sleep(.4)
    raise AssertionError(f"setting not found {label}: {values(ns)}")
def qa_pref(name):
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    value=root.find(f"./*[@name='{name}']")
    return value.get("value") if value is not None else None

def enable_sms():
    click("Настройки")
    row=find_setting("Импорт банковских SMS")
    _,ns=dump()
    switches=[n for n in ns if n.get("class","").endswith("Switch") and abs(center(n)[1]-center(row)[1])<110]
    if not switches:
        # Switch appears at right edge of the same row.
        x,y=center(row)
        adb("shell","input","tap",940,y+20)
    else: tap(switches[0])
    time.sleep(1)
    for _ in range(3):
        _,ns=dump()
        if not match(ns,"Allow"): break
        click("Allow")
    assert qa_pref("sms_import_enabled")=="true", "SMS import was not enabled through the settings switch"
    # LazyColumn may show the heading before the filter chips enter the viewport.
    tap(find_setting("48 ч"))
    assert qa_pref("bank_review_hours")=="48", "48-hour selection not persisted"
    snap("settings_period_48")
    tap(find_setting("72 ч"))
    assert qa_pref("bank_review_hours")=="72", "72-hour selection not persisted"
    snap("settings_period")
    click("Закрыть")
    time.sleep(2)
    # With already-granted Android permissions there is no permission activity/resume event.
    # Exercise the intended startup backfill, and require the expected review modal.
    _,ns=dump()
    if not match(ns,"Добавить операцию?"):
        print("SYNTHETIC_SMS_INBOX "+adb("shell","content","query","--uri","content://sms/inbox","--projection","_id:address:date:date_sent:body",check=False),flush=True)
        restart(expect_bank=True)
    seek("Добавить операцию?")
    seek("Sber-4582")
    seek("100,00")
    snap("historical_sms_review")
    click("Добавить")
    seek("Сверить баланс?")
    seek("Остатки совпадают")
    click("Оставить как есть")
    assert_amount("sms_confirmed",1400)
    return "Actual emulator historical SMS discovered after opt-in; exact bank/card match, no automatic debit, balance comparison"
def post(scenario, expect_bank=None):
    # Use the actual exported launcher, not the non-exported MainActivity.
    # Leave VIP Finance in background while the independent bank fixture posts.
    adb("shell","input","keyevent","KEYCODE_HOME")
    result=adb("shell","am","start","-W","-n","ru.vtb24.mobilebanking.android/.PostActivity","--es","scenario",scenario)
    print("SYNTHETIC_PUSH_POST "+scenario+" "+result,flush=True)
    assert "Error" not in result, result
    time.sleep(5)
    notification_dump=adb("shell","dumpsys","notification")
    print("SYNTHETIC_PUSH_SYSTEM_RECORDS "+repr([line.strip() for line in notification_dump.splitlines() if ("ru.vtb24.mobilebanking.android" in line or "BankNotificationListener" in line)][:40]),flush=True)
    print("SYNTHETIC_ALERT_QUEUE "+adb("shell","run-as",PKG,"cat","no_backup/bank-review-v1.json",check=False),flush=True)
    try:
        start(expect_bank=(scenario in ("purchase","unknown","normal")) if expect_bank is None else expect_bank)
    finally:
        print("SYNTHETIC_LISTENER_TRACE "+adb("logcat","-d","-s","BankQaTrace:I","*:S",check=False),flush=True)
def grant_push_access():
    adb("install","-g",FIXTURE,timeout=90)
    # Grant on the isolated emulator through the actual Android settings screen
    # rather than assuming a silent shell command successfully changed access.
    adb("shell","am","start","-W","-a","android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
    time.sleep(2)
    snap("android_listener_list")
    click("VIP Finance",scroll=True)
    time.sleep(1)
    ns=snap("android_listener_detail")
    if match(ns,"Allow notification access"):
        tap(match(ns,"Allow notification access")[0])
    elif match(ns,"Разрешить доступ к уведомлениям"):
        tap(match(ns,"Разрешить доступ к уведомлениям")[0])
    else:
        switches=[n for n in ns if n.get("class","").endswith("Switch")]
        assert switches, "Android notification access switch unavailable"
        tap(switches[0])
    time.sleep(1)
    ns=snap("android_listener_confirmation")
    for label in ("Allow","Разрешить"):
        exact=[n for n in ns if n.get("text")==label and n.get("enabled")=="true"]
        if exact:
            tap(exact[0]); break
    time.sleep(5)
    listeners=adb("shell","settings","get","secure","enabled_notification_listeners")
    print("SYNTHETIC_LISTENERS "+listeners,flush=True)
    state=adb("shell","dumpsys","notification")
    print("SYNTHETIC_LISTENER_STATE "+repr([line.strip() for line in state.splitlines() if "BankNotificationListener" in line][:40]),flush=True)
    assert PKG in listeners or any(PKG in line and "BankNotificationListener" in line for line in state.splitlines()), "Notification access not granted in Android settings"
    start()

def push():
    grant_push_access()
    post("purchase")
    seek("Добавить операцию?")
    seek("VTB-4582")
    seek("250,00")
    snap("actual_push_review")
    click("Добавить")
    seek("Сверить баланс?")
    seek("750,00")
    seek("700,00")
    snap("balance_before_explicit_correction")
    click("Скорректировать")
    assert_amount("balance_after",1100)
    restart()
    assert_amount("rescan_no_duplicate",1100)
    return "Real NotificationListenerService recognized fixture push, applied expense and corrected balance only on separate confirmation; rescan no duplicate"
def other():
    post("otp")
    _,ns=dump()
    assert "Добавить операцию?" not in values(ns),values(ns)
    assert_amount("otp_ignored",1100)
    post("unknown")
    seek("Добавить операцию?")
    seek("Выберите счёт или карту")
    _,ns=dump()
    buttons=match(ns,"Добавить")
    assert buttons, "Confirmation label missing"
    # Text subnode may report enabled even when its Compose parent is disabled.
    # Verify actual tap cannot proceed without an account, rather than the text accessibility flag.
    tap(buttons[0])
    seek("Добавить операцию?")
    seek("Выберите счёт или карту")
    snap("unmatched_card_requires_selection")
    click("Не добавлять")
    assert_amount("dismiss_no_change",1100)
    restart()
    assert_amount("dismiss_persists",1100)
    return "OTP filtered, unknown card not assigned, skipped alert never modifies account or reappears"
def seed_push_only():
    adb("install","-g",CURRENT,timeout=90)
    start()
    new_account("VTB-4582",1000)
    new_account("Sber-4582",400)
    assert_amount("push_only_seed",1400)
    return "Fresh candidate seeded through UI, same balances as after verified historical SMS scenario"

def privacy_push():
    grant_push_access()
    post("purchase",expect_bank=False)
    trace=adb("logcat","-d","-s","BankQaTrace:I","*:S")
    assert "redacted=true" in trace, "Expected Android protected-content placeholder was not observed"
    assert_amount("redacted_push_unchanged",1400)
    post("normal")
    seek("250,00")
    click("Выберите счёт или карту")
    click("VTB-4582")
    click("Добавить")
    seek("Сверить баланс?")
    click("Выберите счёт или карту")
    click("VTB-4582")
    seek("750,00")
    seek("700,00")
    click("Скорректировать")
    assert_amount("android15_ordinary_push_balance",1100)
    restart()
    assert_amount("android15_no_duplicate",1100)
    post("otp",expect_bank=False)
    assert_amount("android15_otp_ignored",1100)
    return "Android 15 hid sensitive content, ordinary non-card push required explicit account and balance confirmation, OTP ignored"

MODE = os.environ.get("QA_MODE","full")
try:
    if MODE=="privacy":
        if test("seed_push_only",seed_push_only):
            test("android15_privacy_and_ordinary_push",privacy_push)
    elif MODE=="push_only":
        if test("seed_push_only",seed_push_only) and test("actual_push_balance_and_dedup",push):
            test("otp_unknown_card_dismiss",other)
    elif test("fresh_install",fresh) and test("upgrade_preserves_data",upgrade):
        if test("historical_sms_and_period",enable_sms) and test("actual_push_balance_and_dedup",push):
            test("otp_unknown_card_dismiss",other)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if len(RESULTS)!={"privacy":2,"push_only":3,"full":5}[MODE] or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
