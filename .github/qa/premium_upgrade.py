"""Validate in-place upgrade of the previous public release on an isolated emulator."""
from signed_candidate_upgrade import *
from financial_pulse import select_theme

def signed_upgrade():
    os.environ["VIP_PACED_INPUT"] = "1"
    adb("install","-g",os.environ["PREVIOUS_APK"],timeout=120)
    start()
    # Wait out the first configuration change of the emulator before tapping the old APK.
    time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    assert "versionName=18.0.0" in adb("shell","dumpsys","package",PKG)
    new_account("QA-Upgrade",1000)
    # Both entries deliberately share a past calendar date, so a New Year
    # rollover during this UI test cannot split their monthly report.
    day=device_day().replace(day=1)-timedelta(days=1)
    dated_transaction("Доход",300,"QAIncome",day)
    dated_transaction("Расход",120,"QAExpense",day)
    assert_amount("signed_before_update",1180)
    select_theme("Royal Sapphire")
    assert_amount("signed_before_update_sapphire",1180)

    adb("install","-g",os.environ["TBANK_FIXTURE_APK"],timeout=120)
    adb("shell","cmd","notification","allow_listener",PKG+"/.BankNotificationListener")
    wait_grant()
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n","com.idamob.tinkoff.android/ru.vtb24.mobilebanking.android.PostActivity","--es","scenario","merchant")
    time.sleep(2)
    adb("install","-r","-g","VIP-Finance.apk",timeout=120)
    start(allow_pending=True)
    wait_grant()
    for _ in range(9):
        _,ns=dump()
        if match(ns,"Добавить операцию?"): break
        time.sleep(.7)
    if not match(ns,"Добавить операцию?"):
        click_menu_tile("Центр банковской сверки")
        click("Проверить сейчас",scroll=True)
        for _ in range(10):
            _,ns=dump()
            if match(ns,"К подтверждениям"): break
            time.sleep(.7)
        click("К подтверждениям",scroll=True)
    seek("Добавить операцию?")
    seek("700,50",scroll=True)
    snap("signed_recovered_tbank_push")
    click("Не добавлять")
    seek("Сверить баланс?")
    click("Оставить как есть")
    home()
    assert_amount("signed_after_update",1180)
    click("Операции",bottom=True)
    seek("QAIncome",scroll=True)
    seek("QAExpense",scroll=True)
    home()
    compare_month(day)
    seek("ROYAL SAPPHIRE")
    assert_amount("signed_after_all_migrations",1180)
    pkg=adb("shell","dumpsys","package",PKG)
    assert "versionName=18.1.0" in pkg and "versionCode=1810" in pkg
    return "Signed 18.0.0 to 18.1.0 in place; Sapphire, permission, missed push, ledger 1180 and report 300/120/180 retained"

if __name__ == "__main__" and not test("signed_upgrade",signed_upgrade):
    raise SystemExit(1)
