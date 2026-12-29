"""Black-box QA of the published APK on an isolated Android emulator."""
import json, re, subprocess, time, traceback, xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path("qa-results")
OUT.mkdir(exist_ok=True)
PKG = "com.example.vipfinance"
RESULTS = []

def adb(*args, binary=False, check=True, timeout=30):
    p = subprocess.run(["adb", *map(str,args)], stdout=subprocess.PIPE,
                       stderr=subprocess.PIPE, timeout=timeout, check=check)
    return p.stdout if binary else p.stdout.decode(errors="replace").strip()

def dump():
    for _ in range(3):
        try:
            adb("shell","uiautomator","dump","/sdcard/vipqa.xml",timeout=30)
            s = adb("exec-out","cat","/sdcard/vipqa.xml")
            root = ET.fromstring(s[s.index("<?xml"):] if "<?xml" in s else s[s.index("<hierarchy"):])
            return s, list(root.iter("node"))
        except (ValueError, ET.ParseError, subprocess.SubprocessError):
            time.sleep(1)
    raise RuntimeError("UI automation hierarchy unavailable")

def values(nodes):
    return [v for n in nodes for v in (n.get("text",""),n.get("content-desc","")) if v]

def bounds(node):
    q = list(map(int,re.findall(r"\d+",node.get("bounds",""))))
    return q if len(q)==4 else [0,0,0,0]

def center(node):
    x,y,x2,y2 = bounds(node)
    return (x+x2)//2,(y+y2)//2

def match(nodes, label):
    exact = [n for n in nodes if label in (n.get("text"),n.get("content-desc")) and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
    if exact: return exact
    return [n for n in nodes if any(label in (n.get(a) or "") for a in ("text","content-desc")) and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]

def snap(name):
    try:
        (OUT/f"{name}.png").write_bytes(adb("exec-out","screencap","-p",binary=True))
        s,n = dump()
        (OUT/f"{name}.xml").write_text(s,encoding="utf-8")
        print(f"SCREEN {name}: {' | '.join(values(n))[:2500]}",flush=True)
        return n
    except Exception as e:
        print(f"SCREEN {name} error: {e}",flush=True)
        return []

def tap(n):
    x,y = center(n)
    adb("shell","input","tap",x,y)
    time.sleep(.65)

def seek(label, bottom=False, scroll=False):
    for i in range(5 if scroll else 3):
        _,nodes = dump()
        found = match(nodes,label)
        if found:
            return sorted(found,key=lambda n:center(n)[1],reverse=bottom)[0]
        if scroll:
            adb("shell","input","swipe",540,1750,540,750,450)
        time.sleep(.6)
    raise RuntimeError(f"UI target not found: {label}; observed: {' | '.join(values(nodes))[:1500]}")

def click(label, bottom=False, scroll=False):
    node=seek(label,bottom,scroll)
    print(f"TAP {label} at {center(node)}",flush=True)
    tap(node)

def edt(label,index,text):
    for i in range(4):
        _,nodes=dump()
        fields=[n for n in nodes if n.get("class","").endswith("EditText") and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
        fields.sort(key=lambda n:center(n)[1])
        direct=match(fields,label)
        if direct:
            target=direct[0]; break
        if len(fields)>index:
            target=fields[index]; break
        adb("shell","input","swipe",540,1750,540,800,400);time.sleep(.4)
    else:
        raise RuntimeError(f"Editable field {label} unavailable: {values(nodes)[:30]}")
    tap(target)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",*[67]*60)
    adb("shell","input","text",text)
    time.sleep(.45)
    # Back dismisses the IME, not the dialog; only send if InputMethod is visible.
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4")
        time.sleep(.45)
    print(f"ENTER {label}: {text}",flush=True)

def home():
    click("Главная",bottom=True)
    seek("ОБЩИЙ БАЛАНС")

def sheet(kind):
    click("Добавить",bottom=True)
    seek("Что хотите добавить?")
    click(kind,bottom=True)

def save():
    node=seek("Сохранить",bottom=True)
    if node.get("enabled")=="false":
        raise RuntimeError("Сохранить is disabled")
    tap(node)
    time.sleep(.9)

def new_account(name, balance):
    sheet("Счёт / карта")
    seek("Новый счёт")
    edt("Название",0,name)
    edt("Начальный баланс",1,str(balance))
    snap("form_account_"+name+"_"+str(balance))
    save()

def new_transaction(kind,amount,title,change_source=None):
    sheet(kind)
    seek({"Доход":"Новый доход","Расход":"Новый расход","Перевод":"Новый перевод"}[kind])
    edt("Сумма",0,str(amount))
    edt("Описание",1,title)
    if change_source:
        click(change_source,scroll=True)
        snap("transfer_changed_source")
    snap("form_"+title)
    save()

def cash_text(amount):
    return f"₽{amount:,.2f}".replace(","," ").replace(".",",")

def assert_amount(name,amount):
    expect=cash_text(amount)
    for i in range(3):
        _,nodes=dump()
        observed=" | ".join(values(nodes)).replace("\u00a0"," ").replace("\u202f"," ")
        if expect in observed:
            snap(name)
            return
        time.sleep(1)
    snap(name+"_unexpected")
    raise AssertionError(f"Expected visible amount {expect}; observed {observed[:1500]}")

def test(name, fn):
    try:
        detail=fn()
        RESULTS.append({"name":name,"status":"PASS","detail":detail or ""})
    except Exception as e:
        RESULTS.append({"name":name,"status":"FAIL_OR_BLOCKED","detail":str(e)})
        snap("failure_"+name)
        print(traceback.format_exc(),flush=True)
    print("RESULT "+json.dumps(RESULTS[-1],ensure_ascii=False),flush=True)
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    return RESULTS[-1]["status"]=="PASS"

def launch():
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(5)
    # Android permission prompt can appear on first install.
    _,n=dump()
    for label in ("Allow","Разрешить"):
        if match(n,label):
            click(label)
            break
    seek("ОБЩИЙ БАЛАНС")
    snap("01_launch")
    return "Published APK launched on fresh emulator"

def accounts():
    new_account("QAA",1000)
    assert_amount("02_account_a",1000)
    new_account("QAB",500)
    assert_amount("03_account_b",1500)
    return "Accounts 1000 + 500; capital 1500"

def income():
    new_transaction("Доход",300,"QAIncome")
    assert_amount("04_income",1800)
    return "Income 300; capital 1800"

def expense():
    new_transaction("Расход",120,"QAExpense")
    assert_amount("05_expense",1680)
    return "Expense 120; capital 1680"

def transfer():
    new_transaction("Перевод",200,"QATransfer")
    assert_amount("06_transfer",1680)
    click("Операции",bottom=True)
    seek("QATransfer",scroll=True)
    ns=snap("07_operations")
    screen=" ".join(values(ns))
    if "QAIncome" not in screen or "QAExpense" not in screen:
        print("Not all rows presently visible; checking via type filters.",flush=True)
    click("Доход")
    seek("QAIncome",scroll=True)
    snap("08_income_filter")
    click("Расход")
    seek("QAExpense",scroll=True)
    snap("09_expense_filter")
    click("Перевод")
    seek("QATransfer",scroll=True)
    snap("10_transfer_filter")
    click("Все")
    home()
    return "Transfer 200; unchanged capital; three operation type filters show correct entries"

def account_balances():
    click("Меню",bottom=True)
    click("Счета",scroll=True)
    seek("Счета и карты")
    seek("QAA",scroll=True)
    assert_amount("11_account_a_980",980)
    seek("QAB",scroll=True)
    assert_amount("12_account_b_700",700)
    home()
    return "QAA=980, QAB=700 after same-currency transfer"

def persistence():
    adb("shell","am","force-stop",PKG)
    launch()
    assert_amount("13_restart_balance",1680)
    click("Операции",bottom=True)
    seek("QATransfer",scroll=True)
    snap("14_restart_operations")
    home()
    return "Capital and saved operations survived process restart"

def screens():
    click("Аналитика",bottom=True)
    snap("15_analytics")
    home()
    click("Меню",bottom=True)
    click("Категории",scroll=True)
    snap("16_categories")
    click("Меню",bottom=True)
    click("Бюджеты",scroll=True)
    snap("17_budgets")
    click("Меню",bottom=True)
    click("Календарь",scroll=True)
    snap("18_calendar")
    home()
    return "Analytics, categories, budgets, calendar screens opened (navigation only)"

def self_transfer():
    sheet("Перевод")
    seek("Новый перевод")
    edt("Сумма",0,"50")
    edt("Описание",1,"QASelf")
    click("QAB",scroll=True)
    ns=snap("19_self_transfer_selected")
    btn=seek("Сохранить",bottom=True)
    if btn.get("enabled")=="false":
        click("Отмена",bottom=True)
        return "Invalid transfer prevented by disabled Save"
    tap(btn)
    time.sleep(1)
    ns=snap("20_self_transfer_result")
    data=" | ".join(values(ns))
    if cash_text(1630) in data:
        raise AssertionError("Reproduced money loss: changing sender to previous recipient allowed a self-transfer; capital fell from 1680 to 1630.")
    if match(ns,"Новый перевод"):
        click("Отмена",bottom=True)
        return "Self-transfer form did not accept save"
    click("Операции",bottom=True)
    seek("QASelf",scroll=True)
    snap("21_self_transfer_history")
    home()
    raise AssertionError("Self-transfer was recorded even though source became its previous recipient (not a valid transfer).")

def duplicate_account():
    home()
    new_account("QAA",100)
    time.sleep(1)
    ns=snap("22_duplicate_account_result")
    if not match(ns,"ОБЩИЙ БАЛАНС"):
        raise AssertionError("After saving duplicate account name QAA the app left the home screen; inspect crash log.")
    click("Меню",bottom=True)
    click("Счета",scroll=True)
    time.sleep(1)
    snap("23_duplicate_accounts")
    try:
        seek("QAA",scroll=True)
    except RuntimeError as err:
        raise AssertionError("Account list unavailable after duplicate name was saved; inspect crash log.") from err
    raise AssertionError("A duplicate account name was accepted. Account names are used as identity keys; inspect list and crash log.")

if __name__ == "__main__":
    try:
        if test("launch",launch) and test("create_accounts",accounts) and test("income",income) and test("expense",expense):
            if test("transfer_and_filters",transfer):
                test("account_balances",account_balances)
                test("persistence",persistence)
                test("navigate_screens",screens)
            try:
                home()
                test("self_transfer",self_transfer)
            except Exception as e: print(f"Self-transfer setup blocked: {e}",flush=True)
            try:
                test("duplicate_account",duplicate_account)
            except Exception as e: print(f"Duplicate-account setup blocked: {e}",flush=True)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
        try:
            (OUT/"logcat.txt").write_text(adb("logcat","-d","-t","2000","-v","brief"),encoding="utf-8")
        except Exception: pass
        if not RESULTS or any(r["status"]!="PASS" for r in RESULTS):
            raise SystemExit(1)
