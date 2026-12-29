from functional import *
from datetime import date,timedelta

def budget_page():
    click("Меню",bottom=True)
    click("Бюджеты",scroll=True)
    seek("Бюджеты")

def backdated_expense(title,amount):
    sheet("Расход")
    seek("Новый расход")
    edt("Сумма",0,str(amount))
    edt("Описание",1,title)
    today=date.today()
    yesterday=today-timedelta(days=1)
    # On the first day of a month, use today's earlier operation; unit tests cover
    # the previous-day/new-month boundaries independently.
    day=yesterday if yesterday.month == today.month else today
    date_text=day.strftime("%d.%m.%Y")+" 08:00"
    target=seek("Дата и время",scroll=True)
    tap(target)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",*[67]*60)
    adb("shell","input","text",date_text.replace(" ","%s"))
    time.sleep(.4)
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4");time.sleep(.5)
    seek(date_text,scroll=True)
    snap("budget_backdated_expense")
    save()

def preview(name,expected,count):
    seek("Уже потрачено",scroll=True)
    nodes=snap(name)
    visible=" | ".join(values(nodes)).replace("\u00a0"," ").replace("\u202f"," ")
    if cash_text(expected) not in visible or f"Найдено операций: {count}" not in visible:
        raise AssertionError(f"Preview expected {cash_text(expected)} and {count} matching operations; actual {visible[:1800]}")

def assert_budget(name, label, amount, remaining, screenshot):
    seek(name,scroll=True)
    nodes=snap(screenshot)
    visible=" | ".join(values(nodes)).replace("\u00a0"," ").replace("\u202f"," ")
    expected=[name,label,cash_text(amount),cash_text(remaining)]
    missing=[x for x in expected if x not in visible]
    if missing: raise AssertionError(f"Budget card missing {missing}; actual {visible[:1800]}")

def budget_matching():
    new_account("QABudget",10000)
    backdated_expense("Petfood",3000)
    assert_amount("budget_expense_before_creation",7000)
    new_transaction("Расход",1000,"Fuel")
    assert_amount("budget_unrelated_expense",6000)
    budget_page()
    click("+ Бюджет")
    seek("Новый бюджет")
    edt("Название",0,"Petfood")
    edt("Лимит",1,"3000")
    preview("budget_create_preview",3000,1)
    click("Создать",bottom=True)
    assert_budget("Petfood","100%",3000,0,"budget_created")
    seek("Лимит исчерпан")
    click("Изменить")
    seek("Изменить бюджет")
    edt("Название",0,"Fuel")
    edt("Лимит",1,"2000")
    preview("budget_edit_preview",1000,1)
    click("Сохранить",bottom=True)
    assert_budget("Fuel","50%",1000,1000,"budget_edited")
    home()
    new_transaction("Расход",500,"Fuel")
    budget_page()
    assert_budget("Fuel","75%",1500,500,"budget_automatic_new_expense")
    adb("shell","am","force-stop",PKG)
    launch()
    budget_page()
    assert_budget("Fuel","75%",1500,500,"budget_restart_persistence")
    home()
    seek("Мои счета",scroll=True)
    snap("budget_account_cards_no_grid")
    return "Historical expense 3000 selected from history before creation, limit 100%; edit recomputes to 1000, another expense yields 1500, persists restart; account cards screenshot captured."

try:
    if test("launch",launch): test("smart_budget_history_edit_and_persistence",budget_matching)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
