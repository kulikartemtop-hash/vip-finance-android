"""Monthly report black-box tests with synthetic demo data on isolated emulator."""
from functional import *
from financial_pulse import select_theme
from datetime import datetime,timedelta

THEMES=[("Graphite Gold","graphite_gold"),("Royal Sapphire","royal_sapphire"),("Titanium Carbon","titanium_carbon")]
APK="app/build/outputs/apk/debug/app-debug.apk"
SEED_DAY=None

def seed():
    global SEED_DAY
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    now=datetime.now()
    SEED_DAY=now.day
    first=now.replace(day=1,hour=0,minute=0,second=0,microsecond=0)
    prev=(first-timedelta(days=1)).replace(day=1)
    def d(month,day):
        return int((month+timedelta(days=min(day,now.day)-1,minutes=1)).timestamp()*1000)
    accounts=[dict(name="Основная карта",balance=75000,currency="RUB",type="Карта"),
              dict(name="Резерв",balance=90000,currency="RUB",hidden=True)]
    tx=[]
    def add(id, month, day, amount, category, income=False, account="Основная карта", typ=None, applied=True):
        tx.append(dict(id=id,title=category,amount=amount,income=income,accountName=account,category=category,
                       timestamp=d(month,day),currency="RUB",operationType=typ or ("income" if income else "expense"),balanceApplied=applied))
    add(1,first,1,90000,"Зарплата",True)
    add(2,first,2,16000,"Продукты")
    add(3,first,8,8000,"Рестораны и кафе")
    add(4,first,15,6000,"Транспорт")
    add(5,first,20,4000,"Развлечения")
    add(6,first,25,3000,"Подписки")
    add(7,prev,1,80000,"Зарплата",True)
    add(8,prev,2,20000,"Продукты")
    add(9,prev,3,4000,"Рестораны и кафе")
    add(10,prev,4,10000,"Транспорт")
    add(11,prev,5,11000,"Покупки")
    add(12,first,1,9000,"Перевод",typ="transfer")
    add(13,first,1,4000,"Покупки",account="Резерв")
    add(14,first,1,7000,"Будущий платёж",applied=False)
    # A due but unapplied past operation is correctly settled by the app at launch.
    # Seed a genuinely future operation to verify it does not affect the balance.
    tx[-1]["timestamp"]=int((now+timedelta(days=1)).timestamp()*1000)
    root=ET.Element("map")
    for k,v in (("accounts",accounts),("transactions",tx)):
        ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"], input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    for _ in range(4):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow"); continue
        if match(ns,"Позже"): click("Позже"); continue
        if match(ns,"ОБЩИЙ БАЛАНС"): break
        time.sleep(.5)
    assert_amount("monthly_before",75000)
    return "Synthetic month pair loaded, hidden account omitted from capital"

def report_top():
    # Chart drilldown navigation retains LazyColumn position deliberately.
    # Reaching the report is not enough to act on an offscreen month arrow.
    for _ in range(18):
        _,ns=dump()
        heading=match(ns,"ИТОГИ МЕСЯЦА")
        if heading and bounds(heading[0])[3]>bounds(heading[0])[1] and match(ns,"Следующий месяц") and match(ns,"Чистый денежный поток"):
            return
        # Start near the measured vertical list edge, outside interactive chart
        # center (center swipes can select a week instead of scrolling).
        containers=[n for n in ns if n.get("scrollable")=="true" and bounds(n)[3]-bounds(n)[1]>300]
        if containers:
            x1,y1,x2,y2=bounds(max(containers,key=lambda n:bounds(n)[3]-bounds(n)[1]))
            x=x1+max(8,(x2-x1)//18)
            adb("shell","input","swipe",x,y1+(y2-y1)//5,x,y1+4*(y2-y1)//5,450)
        else:
            adb("shell","input","swipe",75,650,75,1460,450)
        time.sleep(.6)
    raise AssertionError(f"Report header not reachable by scrolling up: {values(ns)}")

def report_screen(restored_details=False):
    click_menu_tile("Итоги месяца")
    if restored_details:
        # The prior scenario stopped at the selected category and advice.
        # Verify the retained interaction/scroll first, then move to month controls.
        seek("Рестораны и кафе: операций 1")
        seek("Где можно сэкономить")
        snap("monthly_restored_details")
    report_top()
    time.sleep(1)

def frame(label, screenshot=None, max_y=1250, exact=False):
    # The report uses a scrollable LazyColumn under a floating dock.
    # Scroll both directions if a prior swipe passed an offscreen section.
    for direction in (1,-1):
        for _ in range(18):
            _,ns=dump()
            n=match(ns,label)
            if exact:
                n=[node for node in n if label in (node.get("text"),node.get("content-desc"))]
            if n:
                y=center(n[0])[1]
                b=bounds(n[0])
                # Keep the actual target clear of the header and bottom dock.
                if 245<y<max_y and b[1]>200 and b[3]<1700:
                    time.sleep(.7)
                    return snap(screenshot) if screenshot else ns
                if y<=245 or b[1]<=200:
                    adb("shell","input","swipe",540,700,540,1000,400)
                else:
                    adb("shell","input","swipe",540,1420,540,1040,450)
            else:
                adb("shell","input","swipe",540,1420 if direction==1 else 700,540,1050 if direction==1 else 1070,450)
            time.sleep(.4)
    raise AssertionError(f"Report section {label} missing: {values(ns)}")

def choose(title,key):
    home()
    select_theme(title)
    report_screen()
    ns=snap("monthly_"+key)
    observed=" | ".join(values(ns))
    for s in ("ИТОГИ МЕСЯЦА","Чистый денежный поток","53 000,00","90 000,00","37 000,00","Доля накоплений"):
        assert s in observed,(s,observed)
    return "Real premium report rendered correctly with theme; transfers/hidden/future excluded"

def details():
    frame("СРАВНЕНИЕ")
    frame("80 000,00")
    frame("45 000,00","monthly_comparison")
    frame("Изменение чистого потока")
    frame("Денежный поток по неделям")
    # Current-month bars stop at the current day. On day 1 the actual label is
    # "1"; on days 2–6 it is "1–N"; from day 7 onward it is "1–7".
    current_day=int(adb("shell","date","+%d"))
    last_day=min(7,current_day)
    first_week="1" if last_day==1 else f"1–{last_day}"
    ns=frame(first_week,"monthly_weeks",exact=True)
    candidates=[n for n in match(ns,first_week) if first_week in (n.get("text"),n.get("content-desc"))]
    assert len(candidates)==1,(first_week,values(ns))
    tap(candidates[0])
    ns=frame("Дни "+first_week+":","monthly_week_selected")
    selected=[v.replace(chr(160)," ").replace(chr(8239)," ") for v in values(ns) if v.startswith("Дни "+first_week+":")]
    # Current fixture puts each transaction on min(its day, seed day).
    # All expenses are in week one through day 7; later only 16,000 is.
    expected_expense=37000 if SEED_DAY<=7 else 16000
    assert len(selected)==1 and cash_text(90000) in selected[0] and cash_text(expected_expense) in selected[0],(selected,expected_expense)
    frame("Куда ушли деньги")
    frame("Рестораны и кафе")
    click("Рестораны и кафе")
    frame("операций 1")
    snap("monthly_category_selected")
    frame("Где можно сэкономить")
    frame("Резерв в категории",max_y=1670)
    ns=frame("≈ ₽800,00","monthly_tips",max_y=1670)
    assert "Резерв в категории" in " | ".join(values(ns)) and "≈ ₽800,00" in " | ".join(values(ns)),values(ns)
    return "Comparison, week interaction, category selection and 10% optional savings scenario verified"

def month_navigation_privacy():
    home();report_screen(restored_details=True)
    click("Предыдущий месяц")
    ns=snap("monthly_previous")
    text=" | ".join(values(ns))
    assert "80 000,00" in text and "45 000,00" in text,text
    click("Следующий месяц")
    seek("53 000,00")
    click("Скрыть баланс")
    ns=snap("monthly_private")
    text=" | ".join(values(ns))
    assert "Суммы скрыты" in text and "53 000,00" not in text and "90 000,00" not in text and "Где можно сэкономить" not in text,text
    click("Скрыть баланс")
    seek("53 000,00")
    home(); assert_amount("monthly_after",75000)
    return "Selected category and scroll retained on re-entry; month navigation/restoration and privacy work; report never mutates balances"

if __name__=="__main__":
    try:
        if test("monthly_seed",seed):
            for title,key in THEMES: test(key,lambda t=title,k=key:choose(t,k))
            test("monthly_interactions",details)
            test("monthly_navigation_privacy",month_navigation_privacy)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        print("MONTHLY_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
        if len(RESULTS)!=6 or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
