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
    navigate_dock("Меню","Настроить меню")
    tap(find_visible("Аналитика",True))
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

def integrated_navigation():
    def open_products():
        # Return from prior graph at any scroll position; the exact Directions label
        # scopes the selection to the Sankey, not another Products chart.
        find_visible("Направления",True)
        tap(find_visible("Продукты",True))
        find_visible("Выбрано: Продукты",True)
        tap(find_visible("Открыть операции",True))
        find_visible("ИЗ ГРАФИКА",True)
        find_visible("Sankey • Расходы: Продукты",True)
        find_visible("2 записей")
        find_visible("Shop1",True)
        find_visible("Shop2",True)
        nodes=snap("sankey_integrated_drilldown")
        vals=" | ".join(values(nodes))
        assert not any(name in vals for name in ("Rent","Bus","Hidden","Future","Transfer")),vals
    open_products()
    tap(find_visible("Назад к графику",True))
    find_visible("Денежные потоки",True)
    open_products()
    tap(find_visible("Очистить выборку",True))
    find_visible("ИСТОРИЯ ДВИЖЕНИЯ",True)
    assert not match(dump()[1],"ИЗ ГРАФИКА"), values(dump()[1])
    return "Real Sankey drilldown opens exactly Shop1 & Shop2, back to chart and clear work"

if __name__=="__main__":
    if test("fixture",install_fixture):
        test("finishes_and_real_flow_selection",themes)
        test("privacy",privacy)
        if os.environ.get("VIP_INTEGRATED_ANALYTICS") == "1":
            test("integrated_sankey_drilldown", integrated_navigation)
    expected=4 if os.environ.get("VIP_INTEGRATED_ANALYTICS") == "1" else 3
    if len(RESULTS)!=expected or any(x["status"]!="PASS" for x in RESULTS):raise SystemExit(1)
