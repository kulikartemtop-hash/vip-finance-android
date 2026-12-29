from functional import *

def goals_page():
    click("Меню",bottom=True)
    click("Цели",scroll=True)
    seek("Копилка с округлением")

def check_goal(reached):
    goals_page()
    seek("QAGoal",scroll=True)
    if reached:
        seek("Цель достигнута",scroll=True)
        seek("Осталось: ₽0,00",scroll=True)
    else:
        seek("Осталось: ₽2,00",scroll=True)
    snap("round_goal_"+("complete" if reached else "empty"))
    home()

def roundup():
    new_account("QARound",1000)
    sheet("Цель")
    seek("Новая цель")
    edt("Название цели",0,"QAGoal")
    edt("Целевая сумма",1,"2")
    click("Создать",bottom=True)
    home()
    goals_page()
    click("до 100",scroll=True)
    seek("Шаг 100")
    snap("round_goal_config")
    home()
    new_transaction("Расход",93,"QARoundExpense")
    assert_amount("round_01_capped_debit",905)
    check_goal(True)
    adb("shell","am","force-stop",PKG)
    launch()
    assert_amount("round_02_restart",905)
    click("Операции",bottom=True)
    seek("QARoundExpense")
    click("Удалить",scroll=True)
    time.sleep(1)
    # Undo immediately, proving the saved automatic contribution survives restart.
    click("Отменить")
    home()
    assert_amount("round_03_undo",905)
    check_goal(True)
    click("Операции",bottom=True)
    seek("QARoundExpense")
    click("Удалить",scroll=True)
    home()
    assert_amount("round_04_restored_balance",1000)
    check_goal(False)
    return "Expense 93 + capped contribution 2; 905 balance, restart and undo restore correctly, deletion returns 1000 and goal 0"

try:
    if test("launch",launch): test("round_up_cap_and_reversal",roundup)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
