"""Exercise the actual Sankey diagram on a disposable Android emulator."""
from financial_pulse import *
from compact_history import navigate_dock
from datetime import datetime

def install_fixture():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    now=int(time.time()*1000)
    ac=[dict(name="Sankey Card",balance=2200,currency="RUB"),dict(name="Hidden Reserve",balance=100000,currency="RUB",hidden=True)]
    tx=[]
    def add(i,name,category,amount,income,**kw):
        item=dict(id=i,title=name,category=category,amount=amount,income=income,timestamp=now-30000,currency="RUB",accountName="Sankey Card",
                  operationType="income" if income else "expense",balanceApplied=True)
        item.update(kw);tx.append(item)
    add(1,"Salary","Зарплата",1000,True)
    add(2,"Freelance","Подработка",600,True)
    add(3,"Shop1","Продукты",250,False)
    add(4,"Shop2","Продукты",150,False)
    add(5,"Rent","Жильё",500,False)
    add(6,"Bus","Транспорт",100,False)
    add(7,"Hidden","HiddenCategory",9999,False,accountName="Hidden Reserve")
    add(8,"Future","FutureCategory",10000,True,timestamp=now+86400000,balanceApplied=False)
    add(9,"Transfer","TransferCategory",9000,False,operationType="transfer",toAccountName="Hidden Reserve")
    root=ET.Element("map")
    for key,value in (("accounts",ac),("transactions",tx)):
        ET.SubElement(root,"string",name=key).text=json.dumps(value,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    for _ in range(5):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow");continue
        if match(ns,"Позже"): click("Позже");continue
        if match(ns,"ОБЩИЙ БАЛАНС"):break
    seek("ОБЩИЙ БАЛАНС")
    # Use verified dock/actual clickable menu tile from functional.py, and retry only if target screen did not open.
    for _ in range(3):
        _,nodes=dump()
        if match(nodes,"ПЕРИОД АНАЛИЗА"):break
        click_menu_tile("Аналитика")
        time.sleep(1)
    seek("ПЕРИОД АНАЛИЗА")
    click("7 дней")
    return "Recorded synthetic facts, a hidden account, a transfer and future income seeded"

def find_visible(label, exact=False):
    for direction in (1,-1):
        for _ in range(20):
            _,ns=dump()
            nodes=match(ns,label)
            if exact:nodes=[n for n in nodes if n.get("text")==label or n.get("content-desc")==label]
            if nodes and 260<bounds(nodes[0])[1]<bounds(nodes[0])[3]<1650:return nodes[0]
            if nodes and bounds(nodes[0])[1]<260:
                adb("shell","input","swipe",540,700,540,1050,350)
            elif nodes:
                adb("shell","input","swipe",540,1400,540,1060,350)
            else:
                adb("shell","input","swipe",540,1320 if direction==1 else 760,540,900 if direction==1 else 1180,350)
            time.sleep(.5)
    raise AssertionError(f"Unobstructed {label} not found: {values(ns)}")

def chart(name):
    find_visible("Денежные потоки",True)
    n=find_visible("Диаграмма Sankey: денежные потоки, выберите также поток в легенде",True)
    nodes=snap("sankey_"+name)
    vals=" | ".join(values(nodes)).replace(chr(160)," ").replace(chr(8239)," ")
    assert "Диаграмма Sankey" in vals and "1 600,00" in vals and "1 000,00" in vals,vals
    # Tap a real ribbon near its source edge; the accessible legend is tested independently.
    x1,y1,x2,y2=bounds(n)
    adb("shell","input","tap",x1+max(8,(x2-x1)//8),y1+(y2-y1)//3)
    time.sleep(.8)
    find_visible("Выбрано:")
    snap("sankey_ribbon_"+name)
    find_visible("Направления",True)
    product=find_visible("Продукты",True)
    tap(product)
    find_visible("Выбрано: Продукты",True)
    find_visible("Операций: 2",True)
    nodes=snap("sankey_selected_"+name)
    vals=" | ".join(values(nodes))
    assert "400,00" in vals and "Операций: 2" in vals,vals
    residual=find_visible("Остаток периода",True);tap(residual)
    find_visible("Выбрано: Остаток периода",True)
    find_visible("Доходы выше расходов.")
    nodes=snap("sankey_surplus_"+name)
    assert "600,00" in " | ".join(values(nodes)),values(nodes)
    return "Sankey actual 1600→1000 + 600 surplus, ribbon hit, exact two grocery operations selected"

def themes():
    for title,key in THEMES:
        select_theme(title)
        # Theme modal may move list; scroll robustly via find_visible.
        chart(key)
    return "All three finishes show and allow selecting the same money flows"

def privacy():
    # The analytics page has the global toolbar visibility action.
    click("Скрыть баланс")
    find_visible("Суммы скрыты",True)
    nodes=snap("sankey_private")
    vals=" | ".join(values(nodes))
    assert "Суммы скрыты" in vals and "Диаграмма Sankey" not in vals and "Выбрано:" not in vals,vals
    click("Скрыть баланс")
    # Toolbar label changes to show balance on some builds; see functional matcher.
    find_visible("Денежные потоки",True)
    find_visible("Диаграмма Sankey: денежные потоки, выберите также поток в легенде",True)
    return "Privacy removes the chart and category details, restores after toggle"

def fixed_banner_button(label):
    # The selection banner is fixed above the history list, not in scrollable
    # content. Its labels can start above the y=260 scrolling-screen cutoff.
    for _ in range(6):
        _,nodes=dump()
        height=max(bounds(n)[3] for n in nodes)
        dock=[]
        for n in nodes:
            if bounds(n)[1] < height/2: continue
            tags={v for item in n.iter("node") for v in (item.get("text"),item.get("content-desc")) if v}
            if {"Главная","Меню"} <= tags: dock.append(bounds(n)[1])
        assert dock,"Bottom navigation missing"
        options=[]
        for n in nodes:
            if n.get("clickable")!="true" or n.get("enabled")=="false":continue
            x1,y1,x2,y2=bounds(n)
            if not (x2>x1 and 0<=y1<y2<min(dock)):continue
            tags={v for item in n.iter("node") for v in (item.get("text"),item.get("content-desc")) if v}
            if label in tags and not ({"Назад к графику","Очистить выборку"}-{label}) & tags:
                options.append(n)
        if options:
            target=min(options,key=lambda n:(bounds(n)[2]-bounds(n)[0])*(bounds(n)[3]-bounds(n)[1]))
            print(f"FIXED BANNER TAP {label} {bounds(target)}",flush=True)
            return target
        time.sleep(.5)
    raise AssertionError(f"Clickable fixed banner action {label} unavailable: {values(nodes)}")

def integrated_navigation():
    def open_products():
        # Return from prior graph at any scroll position; the exact Directions label
        # scopes the selection to the Sankey, not another Products chart.
        find_visible("Направления",True)
        tap(find_visible("Продукты",True))
        find_visible("Выбрано: Продукты",True)
        tap(find_visible("Открыть операции",True))
        # Fixed header stays visible while rows scroll; require actual exact
        # category caption, result count and two factual transactions.
        seek("ИЗ ГРАФИКА")
        seek("Sankey • Расходы: Продукты")
        seek("2 записей")
        nodes=snap("sankey_integrated_drilldown")
        vals=" | ".join(values(nodes)).replace(chr(160)," ").replace(chr(8239)," ")
        assert "ИЗ ГРАФИКА" in values(nodes) and "Sankey • Расходы: Продукты" in values(nodes),vals
        assert "2 записей" in vals and "400,00" in vals,vals
        for title in ("Shop1","Shop2"):
            seek(title,scroll=True)
        for screen in (nodes,dump()[1]):
            actual=" | ".join(values(screen))
            assert not any(name in actual for name in ("Salary","Freelance","Rent","Bus","Hidden","Future","Transfer")),actual
    open_products()
    tap(fixed_banner_button("Назад к графику"))
    find_visible("Денежные потоки",True)
    open_products()
    tap(fixed_banner_button("Очистить выборку"))
    seek("ИСТОРИЯ ДВИЖЕНИЯ")
    nodes=snap("sankey_integrated_cleared")
    assert not match(nodes,"ИЗ ГРАФИКА"), values(nodes)
    seek("9 записей")
    return "Real Sankey drilldown opens exactly Shop1 & Shop2 and 400 ₽, actual fixed back and clear restore the 9-record history"

if __name__=="__main__":
    navigation_only=os.environ.get("VIP_SANKEY_NAV_ONLY")=="1"
    integrated=os.environ.get("VIP_INTEGRATED_ANALYTICS")=="1"
    assert not navigation_only or integrated, "Navigation-only requires connected app"
    if test("fixture",install_fixture):
        if not navigation_only:
            test("finishes_and_real_flow_selection",themes)
            test("privacy",privacy)
        if integrated:
            test("integrated_sankey_drilldown", integrated_navigation)
    expected=2 if navigation_only else 4 if integrated else 3
    if len(RESULTS)!=expected or any(x["status"]!="PASS" for x in RESULTS):raise SystemExit(1)
