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
    # The API 24 emulator has a real 640×1280 display; the old horizontal
    # header consumed the entire list viewport. Check normal history remains
    # actually reachable, using its measured scroll bounds (not fixed pixels).
    for _ in range(12):
        _,nodes=dump()
        visible=match(nodes,"QACompatExpense")
        if visible: break
        lists=[n for n in nodes if n.get("scrollable")=="true" and bounds(n)[3]-bounds(n)[1]>85]
        assert lists, ("History viewport too small to access rows",values(nodes))
        scroll=max(lists,key=lambda n:bounds(n)[3]-bounds(n)[1])
        x1,y1,x2,y2=bounds(scroll)
        x=(x1+x2)//2
        adb("shell","input","swipe",x,y2-12,x,y1+12,400)
        time.sleep(.5)
    else: raise AssertionError("Persisted operation not visible: "+str(values(nodes)))
    from quick_entry import ledger
    accounts,tx=ledger()
    assert len(accounts)==1 and accounts[0]["balance"]==875,(accounts,tx)
    assert len(tx)==1 and tx[0]["title"]=="QACompatExpense" and tx[0]["amount"]==125,tx
    snap("compat_persisted_history")
    logs=adb("logcat","-d","-s","AndroidRuntime:E","*:S")
    assert not ("FATAL EXCEPTION" in logs and "Process: "+PKG in logs),logs[-2000:]
    return f"Android API {api}: install, actual cold launch, account/expense, theme switch and restart preserve 875 RUB and history."
if __name__=="__main__" and not test("platform_compatibility",compat): raise SystemExit(1)
