from functional import *

def voice_open():
    # Enter through the same dashboard Voice Input card as the user.
    for _ in range(14):
        _,nodes=dump()
        matches=match(nodes,"Голосовой ввод")
        if matches:
            tap(matches[0]);break
        adb("shell","input","swipe",540,1400,540,650,450)
        time.sleep(.5)
    else:
        raise AssertionError("Voice Input card not visible")
    seek("Распознанная фраза",scroll=True)
    click("Получил зарплату 2000",scroll=True)
    # The inserted draft moves the examples downward; return to transcript.
    for _ in range(6):
        _,nodes=dump()
        fields=[n for n in nodes if n.get("class","").endswith("EditText") and n.get("text","").endswith("2000") and center(n)[1]>0]
        if fields: return fields[0]
        adb("shell","input","swipe",540,640,540,1350,430)
        time.sleep(.5)
    raise AssertionError("Voice transcript field not found")

def salary_replace(number, expected, screenshot):
    node=voice_open()
    tap(node)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",67,67,67,67)
    adb("shell","input","text",number)
    time.sleep(.5)
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4");time.sleep(.5)
    seek(expected,scroll=True)
    n=snap(screenshot)
    ui=" | ".join(values(n))
    assert expected in ui, ui
    assert "РАЗБОР ОПЕРАЦИИ" in ui or "Доход" in ui, ui
    click("Записать",bottom=True)
    time.sleep(.8)

def home_top():
    click("Главная",bottom=True)
    for _ in range(14):
        _,nodes=dump()
        if match(nodes,"ОБЩИЙ БАЛАНС"):return
        adb("shell","input","swipe",540,650,540,1400,420)
        time.sleep(.5)
    raise AssertionError("Main balance not visible")

def voice_test():
    new_account("QAVoice",0)
    salary_replace("2.000","2000 ₽","voice_salary_2dot000")
    home_top()
    assert_amount("voice_balance_2000",2000)
    salary_replace("2,800","2800 ₽","voice_salary_2comma800")
    home_top()
    assert_amount("voice_balance_4800",4800)
    salary_replace("2,50","2,50 ₽","voice_salary_real_kopecks")
    home_top()
    assert_amount("voice_balance_4802_50",4802.5)
    adb("shell","am","force-stop",PKG);launch()
    assert_amount("voice_balance_persisted",4802.5)
    click("Операции",bottom=True)
    seek("Зарплат",scroll=True)
    n=snap("voice_income_history")
    ui=" | ".join(values(n)).replace("\u00a0"," ").replace("\u202f"," ")
    assert cash_text(2000) in ui and cash_text(2800) in ui and cash_text(2.5) in ui,ui
    return "Actual voice studio saved 2000 + 2800 + 2.50 as three income transactions and retained total 4802.50 after restart."

try:
    if test("launch",launch): test("voice_thousands_and_real_kopecks",voice_test)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
