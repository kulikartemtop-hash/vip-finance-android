"""Reproduce the guest PIN storage isolation issue with fictitious test data."""
from functional import *

def scroll_until(label,limit=15,exact=False):
    for _ in range(limit):
        _,nodes=dump()
        found=match(nodes,label)
        if exact: found=[n for n in found if label in (n.get("text"),n.get("content-desc"))]
        if found: return found[0]
        if not any(n.get("package")==PKG for n in nodes):
            snap("guest_settings_left_app")
            raise RuntimeError("Not inside app while scrolling settings")
        adb("shell","input","swipe",540,1400,540,680,550)
        time.sleep(.5)
    raise RuntimeError(f"Unable to reach settings item {label}")

def setting_field(label, value):
    target=scroll_until(label)
    print(f"Test settings field {label}",flush=True)
    tap(target)
    adb("shell","input","text",value)
    time.sleep(.3)
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4")
        time.sleep(.5)

def configure():
    click("Настройки")
    seek("Настройки")
    snap("guest_settings_open")
    setting_field("PIN-код (4–6 цифр)","1357")
    scroll_until("Сохранить PIN"); click("Сохранить PIN")
    seek("PIN-код обновлён")
    setting_field("Гостевой PIN (4–6 цифр)","2468")
    # Settings form contains a separate save control for the guest PIN.
    tap(scroll_until("Сохранить",exact=True))
    seek("Гостевой PIN обновлён")
    snap("guest_01_both_pins_set")
    click("Закрыть")
    return "Both dummy PINs created (only on fresh emulator)"

def login(pin):
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(5)
    seek("Введите PIN-код для доступа")
    for digit in pin:
        click(digit)
    click("Войти",bottom=True)
    seek("ОБЩИЙ БАЛАНС")
    time.sleep(2)

def test_isolation():
    new_account("QAPrivate",1000)
    assert_amount("guest_before_account",1000)
    new_transaction("Доход",345,"QAPrivateIncome")
    assert_amount("guest_before_income",1345)
    click("Операции",bottom=True)
    seek("QAPrivateIncome")
    snap("guest_00_private_history")
    home()
    configure()
    login("2468")
    snap("guest_02_guest_home")
    click("Операции",bottom=True)
    guest=snap("guest_03_guest_history")
    if any("QAPrivateIncome" in val for val in values(guest)):
        raise AssertionError("Guest PIN exposed actual test history, so isolation is broken")
    home()
    new_transaction("Доход",77,"QAGuestIncome")
    assert_amount("guest_03b_guest_edit",18127)
    login("1357")
    assert_amount("guest_04_real_capital_after_guest",1345)
    click("Операции",bottom=True)
    real=snap("guest_05_real_history_after_guest")
    if any("QAPrivateIncome" in val for val in values(real)):
        if any("QAGuestIncome" in val or "Аванс" in val or "Кофе" in val or "Продукты" in val for val in values(real)):
            raise AssertionError("Guest transactions appeared in the private profile")
        if cash_text(345) not in " ".join(values(real)):
            raise AssertionError("Private income total changed")
        return "Private income and capital preserved after guest login and guest write; demo data absent"
    if any("Аванс" in val or "Кофе" in val or "Продукты" in val for val in values(real)):
        raise AssertionError("REPRODUCED DATA LOSS: guest demo transactions replaced private history; original QAPrivateIncome no longer visible after real PIN.")
    raise AssertionError("Original transaction no longer visible after guest login; inspect evidence")

try:
    if test("launch",launch):
        test("guest_pin_isolation",test_isolation)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
