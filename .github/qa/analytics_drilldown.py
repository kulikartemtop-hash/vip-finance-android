"""Drilldown from real chart selectors to exact operation IDs on disposable emulator."""
from financial_pulse import *
from premium_dialogs import reopen_home
from compact_history import navigate_dock

DAY=datetime.now()
TODAY=DAY.strftime("%d.%m")
WEEK_START=((DAY.day-1)//7)*7+1
WEEK_LABEL=str(WEEK_START) if DAY.day==WEEK_START else f"{WEEK_START}–{DAY.day}"
TAIL=["QATail1","QATail2"]
FORBIDDEN=["QALiteralOther","QAMonthOther","QAHidden","QAFuture","QATransfer","QAUnknownFX","QAOld"]

def seed():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    now=int(time.time()*1000)
    today=int(DAY.replace(hour=0,minute=0,second=0,microsecond=0).timestamp()*1000)
    stamp=max(today+1,now-30000)
    accounts=[dict(name="QA Card",balance=20000,currency="RUB",type="Карта"),dict(name="QA Reserve",balance=10000,currency="RUB",type="Счёт",hidden=True)]
    tx=[]
    def add(id,title,category,amount,income=False,account="QA Card",currency="RUB",timestamp=stamp,applied=True,kind=None):
        tx.append(dict(id=id,title=title,amount=amount,income=income,accountName=account,category=category,
            timestamp=timestamp,currency=currency,balanceApplied=applied,operationType=kind or ("income" if income else "expense"),
            toAccountName="QA Reserve" if kind=="transfer" else ""))
    add(1,"QALiteralOther","Прочее",900)
    add(2,"QAMonthOther","Другие категории",800)
    for i,amt in enumerate([700,600,500,400],3): add(i,f"QATop{i}",f"QA-Cat{i}",amt)
    add(7,"QATail1","QA-Small1",30);add(8,"QATail2","QA-Small2",20)
    add(9,"QAIncome","QA-Доход",10000,True)
    add(10,"QAHidden","Прочее",5000,account="QA Reserve")
    add(11,"QAFuture","Прочее",7000,timestamp=now+3*86400000,applied=False)
    add(12,"QATransfer","Прочее",6000,kind="transfer")
    add(13,"QAUnknownFX","Прочее",8000,currency="USD")
    add(14,"QAOld","Прочее",123,timestamp=now-20*86400000)
    root=ET.Element("map")
    for key,val in dict(accounts=accounts,transactions=tx).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("compact_history","true"),("auto_conversion","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
        input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    reopen_home()
    assert_amount("drill_seed_balance",20000)

def dock_top(ns):
    height=max(bounds(n)[3] for n in ns)
    candidates=[]
    for node in ns:
        if bounds(node)[1]<height/2: continue
        labels={item.get("text") for item in node.iter("node")}
        if {"Главная","Меню"} <= labels: candidates.append(bounds(node)[1])
    assert candidates,"Floating dock not found"
    return min(candidates)

def above_dock(node,ns):
    b=bounds(node)
    return 250<b[1]<b[3]<dock_top(ns)-8

def scroll_chart_margin(direction,before,target=None):
    # Sankey and donut selectors can consume a central swipe. Locate the real
    # vertical scroll container and gesture on its padded edge, not its chart.
    columns=[n for n in before if n.get("scrollable")=="true" and
             bounds(n)[3]-bounds(n)[1]>.8*(bounds(n)[2]-bounds(n)[0]) and
             bounds(n)[2]>bounds(n)[0]]
    assert columns,("Chart viewport missing",values(before))
    node=max(columns,key=lambda n:(bounds(n)[2]-bounds(n)[0])*(bounds(n)[3]-bounds(n)[1]))
    x0,y0,x1,y1=bounds(node)
    limit=min(y1,dock_top(before))
    span=limit-y0
    assert span>250,(bounds(node),limit)
    inset=min(26,max(12,(x1-x0)//40))
    midpoint=int(y0+.52*span)
    distance=int(.30*span)
    if target is not None:
        b=bounds(target)
        needed=b[3]-(limit-40) if direction>0 else 280-b[1]
        distance=max(140,min(distance,max(0,needed)+130))
    ylow=max(y0+60,midpoint-distance//2)
    yhigh=min(limit-60,ylow+distance)
    def signature(nodes):
        return sorted(((n.get("text") or n.get("content-desc"),tuple(bounds(n))) for n in nodes
            if (n.get("text") or n.get("content-desc")) and
            y0<bounds(n)[1] and bounds(n)[3]<limit and bounds(n)[2]>x0 and bounds(n)[0]<x1))
    original=signature(before)
    for x in (x1-inset,x0+inset):
        adb("shell","input","swipe",x,yhigh if direction>0 else ylow,x,ylow if direction>0 else yhigh,480)
        time.sleep(.55)
        _,after=dump()
        moved=signature(after)!=original
        print("CHART_SCROLL",direction,"x",x,"viewport_moved",moved,flush=True)
        if moved:return True
    return False

def safe_tap(label):
    # Search in both directions. A label exposed in the tree behind the dock
    # is not an actionable target; remeasure after each verified scroll.
    for direction in (1,-1):
        for _ in range(28):
            _,ns=dump()
            options=match(ns,label)
            if options:
                visible=[n for n in options if above_dock(n,ns)]
                if visible:
                    target=max(visible,key=lambda n:(n.get("clickable")=="true",(bounds(n)[2]-bounds(n)[0])*(bounds(n)[3]-bounds(n)[1])))
                    print(f"CHART TAP {label} {bounds(target)} dock_top={dock_top(ns)}",flush=True)
                    tap(target)
                    return
                target=options[0]
                step=-1 if bounds(target)[1]<=250 else 1
                print(f"CHART CLIPPED {label} {bounds(target)} dock_top={dock_top(ns)}",flush=True)
                moved=scroll_chart_margin(step,ns,target)
            else:
                moved=scroll_chart_margin(direction,ns)
            if not moved:break
    raise AssertionError(f"Chart target {label} not fully visible above dock: {values(ns)}")

def chart_top(marker):
    # Source chart scroll is intentionally preserved when returning from operations.
    # Scroll to the top only when the following test needs period controls.
    for _ in range(24):
        _,ns=dump()
        if any(bounds(n)[3]>bounds(n)[1] and bounds(n)[3]<dock_top(ns) for n in match(ns,marker)): return
        if not scroll_chart_margin(-1,ns):break
    _,ns=dump()
    assert any(bounds(n)[3]>bounds(n)[1] and bounds(n)[3]<dock_top(ns) for n in match(ns,marker)),f"Chart header {marker} not reachable: {values(ns)}"

def active_ops_tab():
    _,ns=dump()
    height=max(bounds(node)[3] for node in ns)
    tabs=[node for node in ns if node.get("clickable")=="true" and center(node)[1]>height/2 and
          any("Операции"==v for item in node.iter("node") for v in (item.get("text"),item.get("content-desc"))) and
          not any(v in {"Главная","Бюджеты","Меню"} for item in node.iter("node") for v in (item.get("text"),item.get("content-desc")))]
    assert tabs,"Operations dock tab not found"
    target=max(tabs,key=lambda node:(bounds(node)[2]-bounds(node)[0])*(bounds(node)[3]-bounds(node)[1]))
    for _ in range(3):
        tap(target)
        time.sleep(1)
        _,ns=dump()
        if not match(ns,"ИЗ ГРАФИКА") and match(ns,"14 записей"): return
    raise AssertionError("Tapping active Operations tab did not clear selection: "+str(values(ns)))

def go_home(): navigate_dock("Главная","ОБЩИЙ БАЛАНС")
def open_ops(): navigate_dock("Операции","ИСТОРИЯ ДВИЖЕНИЯ")
def open_page(label,marker):
    navigate_dock("Меню","Все инструменты управления капиталом")
    safe_tap(label)
    chart_top(marker)
def open_analytics(): open_page("Аналитика","ПЕРИОД АНАЛИЗА")
def open_monthly(): open_page("Итоги месяца","ИТОГИ МЕСЯЦА")
def assert_selection(name,count,amount,titles,forbidden):
    seek("ИЗ ГРАФИКА");seek(f"{count} записей")
    ns=snap(name)
    obs=" | ".join(values(ns)).replace("\u00a0"," ").replace("\u202f"," ")
    assert cash_text(amount) in obs,obs
    for title in titles: seek(title,scroll=True)
    for title in forbidden:
        assert title not in obs,(title,obs)
    # Compact preference remains even after navigation.
    raw=adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml")
    assert ET.fromstring(raw).find("./boolean[@name='compact_history']").get("value")=="true"

def tail_selection():
    open_ops()
    click("Перевод");seek("QATransfer")
    go_home();open_analytics()
    click("7 дней")
    seek("Не учтено операций без курса: 1",scroll=True)
    safe_tap("Категория диаграммы: Прочее (2)")
    safe_tap("Операции категории")
    assert_selection("drill_tail_gold",2,50,TAIL,FORBIDDEN)
    click("Назад к графику")
    seek("ПРОЧЕЕ (2)")
    seek("Операции категории")
    safe_tap("Категория диаграммы: Прочее")
    safe_tap("Операции категории")
    assert_selection("drill_literal_other",1,900,["QALiteralOther"],["QATail1","QATail2","QAMonthOther","QAHidden","QAFuture","QATransfer","QAUnknownFX","QAOld"])
    click("Очистить выборку")
    seek("ИСТОРИЯ ДВИЖЕНИЯ")
    ns=snap("drill_cleared")
    assert not match(ns,"ИЗ ГРАФИКА"),values(ns)
    seek("14 записей")
    return "Grouped tail and literal Other exact IDs; old transfer filter reset, compact mode and clearing preserved"

def days_and_month():
    go_home();open_analytics()
    safe_tap("День графика: "+TODAY)
    safe_tap("Операции графика: Доходы")
    assert_selection("drill_day_income",1,10000,["QAIncome"],FORBIDDEN+TAIL)
    click("Назад к графику")
    seek("Операции графика: Все")
    go_home();open_monthly()
    safe_tap("Неделя графика: "+WEEK_LABEL)
    safe_tap("Операции графика: Доходы")
    assert_selection("drill_month_week_income",1,10000,["QAIncome"],FORBIDDEN+TAIL)
    adb("shell","input","keyevent","4")
    seek("Операции графика: Все")
    safe_tap("Категория месяца: Другие категории (2)")
    safe_tap("Операции категории")
    assert_selection("drill_month_tail",2,50,TAIL,FORBIDDEN)
    go_home()
    open_ops()
    ns=snap("drill_normal_navigation")
    assert not match(ns,"ИЗ ГРАФИКА"),values(ns)
    seek("14 записей")
    return "7-day and monthly-week exact income IDs, monthly literal collision tail, normal dock clears selection"

def themes_and_privacy():
    for style,key in THEMES[1:]:
        go_home();select_theme(style);reopen_home()
        open_analytics();click("7 дней")
        safe_tap("Категория диаграммы: Прочее (2)")
        safe_tap("Операции категории")
        assert_selection("drill_tail_"+key,2,50,TAIL,FORBIDDEN)
        active_ops_tab()
    go_home()
    # Home chart opens the same factual month operations, excluding hidden, future, transfer and unavailable currency.
    safe_tap("Операции месяца")
    # January 1 has all current-day fixture entries; older fixture may still be in the same month on later calendar days.
    old_in_month=(DAY-timedelta(days=20)).month == DAY.month
    seek("ИЗ ГРАФИКА");seek(f"{9+int(old_in_month)} записей")
    ns=snap("drill_home_month")
    assert "QAUnknownFX" not in values(ns)
    go_home();open_analytics()
    click("Скрыть баланс")
    ns=snap("drill_private_analytics")
    assert match(ns,"Суммы скрыты") and not match(ns,"PDF / Wrapped") and not match(ns,"Категория диаграммы: Прочее"),values(ns)
    click("Скрыть баланс");chart_top("ПЕРИОД АНАЛИЗА")
    go_home();assert_amount("drill_final_balance",20000)
    return "All three themes, Home month flow, privacy hides charts/export, ledger unchanged"

if __name__=="__main__":
    if not(test("drill_seed",seed) and test("drill_categories",tail_selection) and test("drill_days_month",days_and_month) and test("drill_themes_privacy",themes_and_privacy)):
        raise SystemExit(1)
