"""Real split-bill UI: gross bank debit, personal cost and exact repayment."""
from functional import *
from signed_candidate_upgrade import start, slow_find

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return [json.loads(root.find("string[@name='"+key+"']").text) for key in ("accounts","transactions","debts")]

def eq(a,b): assert abs(a-b)<0.0001,(a,b)
def exact(label): tap(slow_find(label,True))

def run():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    start()
    new_account("QASplitCard",10000)
    new_account("QAReturn",0)
    assert_amount("split_initial",10000)
    click_menu_tile("Разделить чек")
    seek("Общий чек")
    edt("Название",0,"QASplitDinner")
    edt("Общая сумма",1,"3000")
    exact("QASplitCard")
    edt("Имя друга",2,"Anna")
    exact("+")
    edt("Имя друга",2,"Peter")
    exact("+")
    snap("split_preview")
    # Footer is outside the scrolling content of the premium dialog.
    click("Разделить",bottom=True)
    time.sleep(2)
    a,t,d=prefs()
    assert len(t)==1 and len(d)==2,(t,d)
    eq(next(x["balance"] for x in a if x["name"]=="QASplitCard"),7000)
    eq(t[0]["amount"],1000);eq(t[0]["splitTotal"],3000)
    assert {x["person"] for x in d}=={"Anna","Peter"}
    assert all(x["amount"]==1000 and x["splitTransactionId"]==t[0]["id"] and not x["mine"] for x in d)
    home()
    assert_amount("split_gross_debit",7000)
    click_menu_tile("Долги")
    seek("Anna",scroll=True)
    snap("split_two_receivables")
    click("Погасить",scroll=True)
    seek("Возврат долга")
    edt("Сумма",0,"400")
    exact("QAReturn")
    click("Записать",bottom=True)
    time.sleep(2)
    a,t,d=prefs()
    eq(next(x["balance"] for x in a if x["name"]=="QASplitCard"),7000)
    eq(next(x["balance"] for x in a if x["name"]=="QAReturn"),400)
    assert len(t)==2 and len(d)==2,(t,d)
    eq(sum(x["paid"] for x in d),400)
    assert len([x for x in t if x["income"] and x["operationType"]!="transfer"])==0,t
    eq(sum(x["amount"] for x in t if not x["income"] and x["operationType"]!="transfer"),1000)
    assert sum(1 for x in t if "reimbursementDebtId" in x)==1,t
    home()
    assert_amount("split_balance_refund",7400)
    adb("shell","am","force-stop",PKG)
    start()
    assert_amount("split_after_restart",7400)
    click_menu_tile("Долги")
    seek("Anna",scroll=True)
    snap("split_persisted_debts")
    click("Операции",bottom=True)
    seek("QASplitDinner",scroll=True)
    snap("split_persisted_operations")
    return "3000 debit from 10000, 1000 personal expense and two 1000 debts; 400 reimbursement on other account, no income; persistence verified"

if __name__=="__main__":
    if not test("accuracy_split",run):raise SystemExit(1)
