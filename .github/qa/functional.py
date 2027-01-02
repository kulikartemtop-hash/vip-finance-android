"""Black-box QA of the published APK on an isolated Android emulator."""
import os, json, re, subprocess, time, traceback, xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path(os.environ.get("VIP_QA_OUT", "qa-results"))
OUT.mkdir(exist_ok=True)
PKG = "com.example.vipfinance"
RESULTS = []

def adb(*args, binary=False, check=True, timeout=30):
    p = subprocess.run(["adb", *map(str,args)], stdout=subprocess.PIPE,
                       stderr=subprocess.PIPE, timeout=timeout, check=check)
    return p.stdout if binary else p.stdout.decode(errors="replace").strip()

def dump():
    # A busy boot or activity transition can outlast the accessibility idle window.
    # Do not let a failed dump recycle the preceding screen's XML.
    error = ""
    for attempt in range(5):
        try:
            adb("shell","rm -f /sdcard/vipqa.xml && uiautomator dump /sdcard/vipqa.xml",timeout=35)
            s = adb("exec-out","cat","/sdcard/vipqa.xml")
            root = ET.fromstring(s[s.index("<?xml"):] if "<?xml" in s else s[s.index("<hierarchy"):])
            return s, list(root.iter("node"))
        except (ValueError, ET.ParseError, subprocess.SubprocessError) as exc:
            error = str(exc)
            print("Waiting for UI",attempt+1,error,flush=True)
            time.sleep(1+attempt)
    raise RuntimeError("UI automation hierarchy unavailable: "+error)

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
            adb("shell","input","swipe",540,1400,540,750,450)
        time.sleep(.6)
    raise RuntimeError(f"UI target not found: {label}; observed: {' | '.join(values(nodes))[:1500]}")

def click(label, bottom=False, scroll=False):
    node=seek(label,bottom,scroll)
    print(f"TAP {label} at {center(node)}",flush=True)
    tap(node)

def actionable_parent(node,nodes):
    # Compose exposes text and icon descendants, but their clickable ancestor owns the hit target.
    parents={child:parent for parent in nodes for child in parent if child.tag=="node"}
    current=node
    while current is not None:
        if current.get("clickable")=="true":
            return current
        current=parents.get(current)
    return None

def hub_open(nodes):
    height=max(bounds(n)[3] for n in nodes)
    # The fixed toolbar title is independent of the menu's scroll position.
    return any(n.get("text")=="Меню" and 0<center(n)[1]<height//3 for n in nodes)

def dock_top(nodes):
    height=max(bounds(n)[3] for n in nodes)
    candidates=[]
    for n in nodes:
        if bounds(n)[1]<height//2:continue
        labels=set(values(n.iter("node")))
        if {"Главная","Операции","Бюджеты","Меню"} <= labels:candidates.append(bounds(n)[1])
    return min(candidates) if candidates else height

def click_menu_tile(label):
    # Verify the hub really opened. On a slow emulator the previous tap on the
    # non-clickable text at (921,1838) never reached its parent, and a script
    # then silently scrolled the Home screen instead of the intended menu.
    for _ in range(6):
        _,nodes=dump()
        if hub_open(nodes):break
        height=max(bounds(n)[3] for n in nodes)
        icons=[n for n in nodes if n.get("content-desc")=="Меню" and center(n)[1]>height//2]
        target=next((p for n in icons if (p:=actionable_parent(n,nodes)) is not None and p.get("enabled")!="false"),None)
        if target is None:
            time.sleep(.8);continue
        tap(target);time.sleep(.7)
    else:
        raise AssertionError(f"Menu toolbar did not open: {values(nodes)}")
    # Use the measured viewport and dock. The CI wm override may actually leave
    # a 1080x1920 screen, so a hard-coded assumed viewport is unreliable.
    for direction in (1,-1):
        for _ in range(16):
            _,nodes=dump()
            if not hub_open(nodes):raise AssertionError(f"Menu unexpectedly closed before {label}: {values(nodes)}")
            width=max(bounds(n)[2] for n in nodes)
            upper=260;lower=dock_top(nodes)-12
            found=[n for n in match(nodes,label) if n.get("text")==label]
            if found and upper<bounds(found[0])[1]<bounds(found[0])[3]<lower:
                tap(found[0]);return
            high=max(upper+200,lower-100);low=max(upper+60,int(high*.60))
            scroll_up=found and bounds(found[0])[1]<=upper or not found and direction==-1
            adb("shell","input","swipe",width//2,low if scroll_up else high,width//2,high if scroll_up else low,450)
            time.sleep(.5)
    raise AssertionError(f"Unobstructed menu tile {label} not found: {values(nodes)}")

def enter_text(text):
    # Pace input on the old signed app while its IME is opening under software rendering.
    if not os.environ.get("VIP_PACED_INPUT"):
        adb("shell","input","text",text.replace(" ","%s"))
        return
    time.sleep(.6)
    for char in text:
        adb("shell","input","text",char.replace(" ","%s"))
        time.sleep(.18)
    time.sleep(.5)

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
        adb("shell","input","swipe",540,1400,540,800,400);time.sleep(.4)
    else:
        raise RuntimeError(f"Editable field {label} unavailable: {values(nodes)[:30]}")
    tap(target)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",*[67]*12)
    enter_text(text)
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
    seek("Выберите другой счёт для перевода")
    snap("19_self_transfer_selected")
    tap(seek("Сохранить",bottom=True))
    seek("Новый перевод")
    click("Отмена",bottom=True)
    assert_amount("20_self_transfer_blocked",1680)
    return "Invalid transfer stays unsaved; capital unchanged at 1680"

def duplicate_account():
    home()
    sheet("Счёт / карта")
    seek("Новый счёт")
    edt("Название",0,"QAA")
    edt("Начальный баланс",1,"100")
    seek("Счёт с таким названием уже существует")
    snap("22_duplicate_rejected")
    tap(seek("Сохранить",bottom=True))
    seek("Новый счёт")
    click("Отмена",bottom=True)
    assert_amount("23_duplicate_no_balance_change",1680)
    account_balances()
    return "Duplicate rejected; account list opens and both balances are unchanged"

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
