"""Actual Android UI for category rule preview, persistence, undo and manual override."""
from functional import *
from signed_candidate_upgrade import start, device_day
from quick_entry import prefs, ledger, open_expense, verified_description
from datetime import timedelta

def open_autopilot():
    home()
    click_menu_tile("Центр банковской сверки")

def visible(label):
    for _ in range(24):
        _,ns=dump()
        matches=match(ns,label)
        if matches and 220<center(matches[0])[1]<1650:
            return matches[0]
        if matches and center(matches[0])[1]<=220:
            adb("shell","input","swipe",540,800,540,1190,420)
        else:
            adb("shell","input","swipe",540,1400,540,1000,420)
        time.sleep(.5)
    raise AssertionError(f"Unobstructed {label} not found: {values(ns)}")

def fixture():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    adb("shell","cmd","notification","disallow_listener",PKG+"/.BankNotificationListener",check=False)
    timestamp=int((device_day()-timedelta(days=1)+timedelta(hours=9)).timestamp()*1000)
    root=ET.Element("map")
    data={
      "accounts":[dict(name="QACard",balance=10000,currency="RUB")],
      "transactions":[dict(id=101,title="QACoffee old",amount=75,income=False,accountName="QACard",currency="RUB",category="Продукты",timestamp=timestamp,balanceApplied=True),
                      dict(id=102,title="QACoffee income",amount=200,income=True,accountName="QACard",currency="RUB",category="Зарплата",timestamp=timestamp,balanceApplied=True),
                      dict(id=103,title="QA unrelated",amount=50,income=False,accountName="QACard",currency="RUB",category="Продукты",timestamp=timestamp,balanceApplied=True)],
      "auto_cat_rules":[dict(id=501,keyword="QACoffee",category="Рестораны и кафе",income=False)]
    }
    for k,v in data.items(): ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
        input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    assert_amount("category_initial_balance",10000)
    return "Three isolated synthetic operations and one expense-only rule"

def current(id):
    return next(t for t in ledger()[1] if t["id"]==id)

def preview_confirm():
    original=ledger()
    open_autopilot()
    tap(visible("Предпросмотр изменений"))
    seek("Предпросмотр изменений")
    seek("Продукты → Рестораны и кафе")
    seek("Применить (1)")
    assert ledger()==original,"preview changed the ledger"
    snap("category_preview")
    click("Отмена",bottom=True)
    assert ledger()==original,"cancel changed the ledger"
    tap(visible("Предпросмотр изменений"))
    click("Применить (1)",bottom=True)
    time.sleep(1)
    assert current(101)["category"]=="Рестораны и кафе"
    assert current(102)["category"]=="Зарплата"
    assert current(103)["category"]=="Продукты"
    assert ledger()[0]==original[0]
    assert len(ledger()[1])==3
    return "Preview/cancel did not mutate; confirmation changes only exact matching expense"

def restart_undo():
    adb("shell","am","force-stop",PKG);start()
    assert current(101)["category"]=="Рестораны и кафе"
    open_autopilot()
    tap(visible("Отменить категорию"))
    seek("Отменить категорию?")
    snap("category_undo")
    click("Восстановить",bottom=True)
    time.sleep(.8)
    assert current(101)["category"]=="Продукты"
    home()
    assert_amount("category_undo_balance",10000)
    return "Persisted rule application can be undone after restart without balance change"

def manual_choice_and_record():
    home()
    open_expense()
    edt("Сумма",0,"100")
    verified_description("QACoffeeManual")
    seek("Автокатегория: Рестораны и кафе")
    _,nodes=dump()
    check=[n for n in nodes if n.get("checkable")=="true" and n.get("checked")=="true"]
    assert check,values(nodes)
    tap(check[-1]); snap("category_manual_override")
    save()
    assert ledger()[1][-1]["category"]=="Продукты",ledger()[1][-1]
    open_expense()
    edt("Сумма",0,"50")
    verified_description("QACoffeeAuto")
    seek("Автокатегория: Рестораны и кафе")
    save()
    after=ledger()[1][-1]
    assert after["category"]=="Рестораны и кафе",after
    assert_amount("category_auto_actual_balance",9850)
    open_autopilot()
    tap(visible("Отменить категорию"))
    click("Восстановить",bottom=True)
    assert current(after["id"])["category"]=="Продукты"
    home()
    assert_amount("category_auto_undo_balance",9850)
    return "New expense suggestion visibly optional, accepted application reversible"

if __name__=="__main__":
    for name,fn in [("fixture",fixture),("preview_confirm",preview_confirm),("restart_undo",restart_undo),("manual_choice_and_record",manual_choice_and_record)]:
        if not test(name,fn): raise SystemExit(1)
