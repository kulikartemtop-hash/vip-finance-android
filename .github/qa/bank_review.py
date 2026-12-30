from functional import *
from pathlib import Path

CURRENT = os.environ["CURRENT_DEBUG_APK"]
PREVIOUS = os.environ["PREVIOUS_DEBUG_APK"]
FIXTURE = os.environ["BANK_FIXTURE_APK"]

def start(wait_for_update=False):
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
        if match(ns,"ОБЩИЙ БАЛАНС") and (not wait_for_update or i>=4):
            return
        time.sleep(1)
    seek("ОБЩИЙ БАЛАНС")
def restart():
    adb("shell","am","force-stop",PKG)
    start()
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
    adb("emu","sms","send","900","Purchase card 4582 100 RUB Balance 400 RUB")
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
    # LazyColumn may show the heading before the filter chips enter the viewport.
    tap(find_setting("48 ч"))
    snap("settings_period_48")
    tap(find_setting("72 ч"))
    snap("settings_period")
    click("Закрыть")
    time.sleep(2)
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
def post(scenario):
    adb("shell","am","start","-W","-n","ru.vtb24.mobilebanking.android/.PostActivity","--es","scenario",scenario)
    time.sleep(2)
    # Return/bring existing app to front if needed, ensure launch/resume scan.
    adb("shell","am","start","-W","-n",PKG+"/.MainActivity",check=False)
    time.sleep(1)
def push():
    adb("install","-g",FIXTURE,timeout=90)
    adb("shell","cmd","notification","allow_listener",PKG+"/.BankNotificationListener")
    time.sleep(2)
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
    assert any(n.get("enabled")=="false" for n in buttons),[(n.get("text"),n.get("enabled")) for n in buttons]
    snap("unmatched_card_requires_selection")
    click("Не добавлять")
    assert_amount("dismiss_no_change",1100)
    restart()
    assert_amount("dismiss_persists",1100)
    return "OTP filtered, unknown card not assigned, skipped alert never modifies account or reappears"
try:
    if test("fresh_install",fresh) and test("upgrade_preserves_data",upgrade):
        if test("historical_sms_and_period",enable_sms) and test("actual_push_balance_and_dedup",push):
            test("otp_unknown_card_dismiss",other)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if len(RESULTS)!=5 or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
