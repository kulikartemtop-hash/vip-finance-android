"""Smoke through real UI on min supported and target Android versions."""
from functional import *
from signed_candidate_upgrade import start
from compact_history import navigate_dock, open_history
from financial_pulse import select_theme

def compat():
    api=int(adb("shell","getprop","ro.build.version.sdk"))
    assert api==int(os.environ["EXPECTED_API"]),api
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    start()
    time.sleep(3)
    os.environ["VIP_PACED_INPUT"]="1"
    new_account("QACompat",1000)
    navigate_dock("Главная","ОБЩИЙ БАЛАНС")
    assert_amount("compat_account",1000)
    new_transaction("Расход",125,"QACompatExpense")
    navigate_dock("Главная","ОБЩИЙ БАЛАНС")
    assert_amount("compat_expense",875)
    select_theme("Titanium Carbon")
    assert_amount("compat_theme",875)
    adb("shell","am","force-stop",PKG)
    start()
    assert_amount("compat_restart",875)
    open_history()
    seek("QACompatExpense",scroll=True)
    snap("compat_persisted_history")
    logs=adb("logcat","-d","-s","AndroidRuntime:E","*:S")
    assert not ("FATAL EXCEPTION" in logs and "Process: "+PKG in logs),logs[-2000:]
    return f"Android API {api}: install, actual cold launch, account/expense, theme switch and restart preserve 875 RUB and history."
if __name__=="__main__" and not test("platform_compatibility",compat): raise SystemExit(1)
