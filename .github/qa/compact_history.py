"""Point 20: compact history, exercised on a disposable Android emulator."""
from financial_pulse import *
from premium_dialogs import reopen_home

def seed_history():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    now=int((datetime.now().replace(hour=12,minute=0,second=0,microsecond=0)-timedelta(days=1)).timestamp()*1000)
    accounts=[dict(name="QA Card",balance=8200,currency="RUB",type="Карта"),dict(name="QA Cash",balance=1400,currency="RUB",type="Наличные")]
    tx=[dict(id=100+i,title=f"QARow{i:02}",amount=100+i,income=False,accountName="QA Card",category="Продукты",timestamp=now-i*60000,currency="RUB",balanceApplied=True,operationType="expense",note="QADetails" if i==1 else "",tags="QA-tag" if i==1 else "") for i in range(1,9)]
    tx += [dict(id=201,title="QAIncome",amount=4321,income=True,accountName="QA Card",category="Зарплата",timestamp=now-20*60000,currency="RUB",balanceApplied=True,operationType="income"),
           dict(id=202,title="QATransfer",amount=777,income=False,accountName="QA Card",toAccountName="QA Cash",category="Перевод",timestamp=now-25*60000,currency="RUB",balanceApplied=True,operationType="transfer",toAmount=777,toCurrency="RUB")]
    root=ET.Element("map")
    for key,val in dict(accounts=accounts,transactions=tx).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    file=OUT/"synthetic_history_prefs.xml"
    ET.ElementTree(root).write(file,encoding="utf-8",xml_declaration=True)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=file.read_bytes(),check=True)
    reopen_home()
    assert_amount("history_seed_balance",9600)

def navigate_dock(label, destination):
    # Use the actual clickable tab in the floating dock, not a nested text
    # or icon node's bounds. A busy Compose transition can consume a touch;
    # after each real tap wait for the real destination, never assume success.
    for attempt in range(4):
        _,ns=dump()
        if match(ns,destination):
            return
        height=max(bounds(node)[3] for node in ns)
        candidates=[]
        for node in ns:
            x,y=center(node)
            if y<height/2 or node.get("clickable")!="true" or node.get("enabled")=="false":
                continue
            tags={v for item in node.iter("node") for v in (item.get("text"),item.get("content-desc")) if v}
            if label in tags and not ({"Главная","Операции","Бюджеты","Меню"}- {label}) & tags:
                candidates.append(node)
        assert candidates, f"Clickable dock tab {label} unavailable: {values(ns)}"
        target=max(candidates,key=lambda node:(bounds(node)[2]-bounds(node)[0])*(bounds(node)[3]-bounds(node)[1]))
        print(f"DOCK TAP {label} attempt {attempt+1} bounds={bounds(target)}",flush=True)
        tap(target)
        for _ in range(3):
            _,ns=dump()
            if match(ns,destination):
                return
            time.sleep(.8)
    raise AssertionError(f"Dock did not navigate to {destination}: {values(ns)}")

def home():
    navigate_dock("Главная","ОБЩИЙ БАЛАНС")

def open_history():
    navigate_dock("Операции","ИСТОРИЯ ДВИЖЕНИЯ")
    seek("Обычный")

def row_count(ns):
    # Count distinct names above floating nav, including combined semantics nodes.
    return len(set(v for n in ns if 260<center(n)[1]<1700 for v in re.findall(r"QARow\d{2}", n.get("text",""))))

def preference():
    raw=adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml")
    el=ET.fromstring(raw).find("./boolean[@name='compact_history']")
    return el is not None and el.get("value")=="true"

def density_and_details():
    open_history()
    comfortable=snap("history_comfortable_gold")
    assert not preference()
    assert match(comfortable,"QARow01")
    click("Компактный")
    time.sleep(.8)
    compact=snap("history_compact_gold")
    assert preference()
    assert row_count(compact)>row_count(comfortable),(row_count(compact),row_count(comfortable),values(compact))
    assert not any(v=="QADetails" for v in values(compact)),values(compact)
    tap(seek("QARow01"))
    seek("QADetails")
    snap("history_expanded")
    click("Изменить")
    seek("Новый расход")
    seek("QARow01")
    snap("history_edit")
    click("Отмена",bottom=True)
    seek("QADetails")
    click("Свернуть")
    n=seek("QARow01")
    x,y=center(n)
    adb("shell","input","swipe",x,y,x,y,1200)
    seek("Подробнее")
    seek("Повторить")
    seek("Удалить")
    snap("history_longpress")
    adb("shell","input","keyevent","4")
    seek("Компактный")
    return f"Compact rows increased {row_count(comfortable)} → {row_count(compact)}; expanded details, edit/cancel and contextual long press preserved"

def filters_and_restart():
    click("Перевод")
    n=seek("QATransfer")
    ns=snap("history_transfer_filter")
    assert not match(ns,"QARow01") and not match(ns,"QAIncome"),values(ns)
    click("Действия: QATransfer")
    ns=snap("history_transfer_actions")
    assert match(ns,"Подробнее") and not match(ns,"Изменить"),values(ns)
    adb("shell","input","keyevent","4")
    click("Доход")
    seek("QAIncome")
    ns=snap("history_income_filter")
    assert not match(ns,"QATransfer"),values(ns)
    click("Все")
    adb("shell","am","force-stop",PKG)
    reopen_home()
    open_history()
    assert preference()
    seek("Действия: QARow01")
    home()
    assert_amount("history_restart_balance",9600)
    return "Filters and transfer-only actions retained, compact preference and ledger persisted after full process restart"

def themes_and_privacy():
    for title,key in THEMES[1:]:
        home()
        select_theme(title)
        reopen_home()
        open_history()
        assert preference()
        seek("QARow01")
        snap("history_compact_"+key)
    home()
    click("Скрыть или показать баланс")
    open_history()
    ns=snap("history_compact_private")
    obs=" | ".join(values(ns)).replace("\u00a0"," ").replace("\u202f"," ")
    assert "••••••" in obs and "101,00" not in obs and "4 321,00" not in obs,obs
    click("Обычный")
    ns=snap("history_comfortable_private")
    obs=" | ".join(values(ns)).replace("\u00a0"," ").replace("\u202f"," ")
    assert "••••••" in obs and "101,00" not in obs and "4 321,00" not in obs,obs
    assert not preference()
    home()
    click("Скрыть или показать баланс")
    assert_amount("history_unhidden_balance",9600)
    return "Themes, hidden numeric amounts, and reverting to comfortable mode verified"

if __name__=="__main__":
    if not(test("seed_history",seed_history) and test("density_details",density_and_details) and test("filters_restart",filters_and_restart) and test("themes_privacy",themes_and_privacy)):
        raise SystemExit(1)
