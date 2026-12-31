from functional import *
def start():
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,ns=dump()
    for label in ("Allow","Разрешить","Позже"):
        if match(ns,label): click(label)
    seek("ОБЩИЙ БАЛАНС")

def signed_upgrade():
    adb("install","-g",os.environ["PREVIOUS_APK"],timeout=120)
    start()
    new_account("QA-Upgrade",1000)
    new_transaction("Доход",300,"QAIncome")
    new_transaction("Расход",120,"QAExpense")
    assert_amount("signed_before_update",1180)
    adb("shell","am","force-stop",PKG)
    adb("install","-r","-g","VIP-Finance.apk",timeout=120)
    start()
    assert_amount("signed_after_update",1180)
    click("Операции",bottom=True)
    seek("QAIncome",scroll=True)
    seek("QAExpense",scroll=True)
    home()
    click("Меню",bottom=True)
    click("Итоги месяца",scroll=True)
    seek("ИТОГИ МЕСЯЦА")
    ns=snap("signed_monthly_after_update")
    observed=" | ".join(values(ns))
    assert "300,00" in observed and "120,00" in observed and "180,00" in observed,observed
    pkg=adb("shell","dumpsys","package",PKG)
    assert "versionName=17.0.0" in pkg and "versionCode=1700" in pkg
    return "Signed v16.1.0 updated in place to 17.0.0; same package, real ledger and report retained"

if not test("signed_upgrade",signed_upgrade):
    raise SystemExit(1)
