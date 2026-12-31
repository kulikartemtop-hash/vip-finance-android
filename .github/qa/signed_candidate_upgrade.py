from functional import *
def wait_grant(timeout=18):
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        if PKG in adb("shell","settings","get","secure","enabled_notification_listeners"): return
        time.sleep(.5)
    raise AssertionError("Android did not retain listener permission")

def start(allow_pending=False):
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,ns=dump()
    for label in ("Allow","Разрешить","Позже"):
        if match(ns,label): click(label)
    if allow_pending:
        for _ in range(10):
            _,ns=dump()
            if match(ns,"Добавить операцию?") or match(ns,"ОБЩИЙ БАЛАНС"): return
            time.sleep(.6)
    seek("ОБЩИЙ БАЛАНС")

def signed_upgrade():
    adb("install","-g",os.environ["PREVIOUS_APK"],timeout=120)
    start()
    new_account("QA-Upgrade",1000)
    new_transaction("Доход",300,"QAIncome")
    new_transaction("Расход",120,"QAExpense")
    assert_amount("signed_before_update",1180)
    # Preserve the existing permission across the signed package replacement.
    adb("install","-g",os.environ["TBANK_FIXTURE_APK"],timeout=120)
    adb("shell","cmd","notification","allow_listener",PKG+"/.BankNotificationListener")
    wait_grant()
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n","com.idamob.tinkoff.android/ru.vtb24.mobilebanking.android.PostActivity","--es","scenario","merchant")
    time.sleep(2)
    adb("install","-r","-g","VIP-Finance.apk",timeout=120)
    start(allow_pending=True)
    wait_grant()
    # The waiting purchase may open automatically or be accessible from the review center.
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
    click_menu_tile("Итоги месяца")
    seek("ИТОГИ МЕСЯЦА")
    ns=snap("signed_monthly_after_update")
    observed=" | ".join(values(ns))
    assert "300,00" in observed and "120,00" in observed and "180,00" in observed,observed
    pkg=adb("shell","dumpsys","package",PKG)
    assert "versionName=17.0.2" in pkg and "versionCode=1702" in pkg
    return "Signed v17.0.1 updated in place to 17.0.2; same grant, missed push recovered, ledger and report retained"

if not test("signed_upgrade",signed_upgrade):
    raise SystemExit(1)
