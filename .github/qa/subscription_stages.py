"""Subscription forecast stage 1: real calendar and balance screens, synthetic data only."""
from functional import *
from datetime import datetime,timedelta
APK="app/build/outputs/apk/debug/app-debug.apk"

def seed():
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    now=datetime.now()
    nextmonth=(now.replace(day=28)+timedelta(days=4)).replace(day=1)
    due=nextmonth.replace(day=5).strftime("%d.%m.%Y")
    paused=nextmonth.replace(day=6).strftime("%d.%m.%Y")
    root=ET.Element("map")
    data={"accounts":[dict(name="QACard",balance=1000,currency="RUB",type="Карта"),dict(name="QASecond",balance=0,currency="RUB",type="Карта")],
          "transactions":[],
          "subscriptions":[dict(id=1,name="QAPlus",amount=125,currency="RUB",accountName="QACard",period="Месяц",nextDate=due,active=True),
                           dict(id=2,name="QAPaused",amount=250,currency="RUB",accountName="QACard",period="Месяц",nextDate=paused,active=False)]}
    for k,v in data.items(): ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity"); time.sleep(8)
    for _ in range(5):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow");continue
        if match(ns,"Позже"): click("Позже");continue
        if match(ns,"ОБЩИЙ БАЛАНС"): break
    assert_amount("before_subscription_forecast",1000)
    return "Stored legacy subscription loaded; synthetic capital 1000"

def visible(label):
    for _ in range(15):
        _,ns=dump()
        found=match(ns,label)
        if found and 250<center(found[0])[1]<1750:return found[0]
        if found and center(found[0])[1]<=250: adb("shell","input","swipe",540,800,540,1200,400)
        else: adb("shell","input","swipe",540,1420,540,1050,400)
        time.sleep(.4)
    raise AssertionError(f"Unobstructed {label} unavailable: {values(ns)}")

def subscription_event_above_dock(title, secondary, amount):
    """Require each actual field of the same event row fully above floating navigation."""
    # The title can be exposed while its lower subtitle and debit are clipped.
    # Keep the original visible() helper intact for unrelated suites.
    for _ in range(12):
        _,nodes=dump()
        screen_height=max(bounds(n)[3] for n in nodes)
        dock=[]
        for n in nodes:
            if bounds(n)[1] < screen_height/2:
                continue
            labels={item.get("text") for item in n.iter("node")}
            if {"Главная","Меню"} <= labels:
                dock.append(bounds(n)[1])
        assert dock,"Bottom navigation is missing"
        title_nodes=[n for n in match(nodes,title) if title in (n.get("text"),n.get("content-desc"))]
        if title_nodes:
            anchor=title_nodes[0]
            y=center(anchor)[1]
            # The subtitle and debit must be rendered in this very row, not
            # another amount elsewhere on the screen.
            secondary_nodes=[n for n in match(nodes,secondary) if abs(center(n)[1]-y)<170]
            amount_nodes=[n for n in match(nodes,amount) if abs(center(n)[1]-y)<170]
            row=[anchor]+secondary_nodes[:1]+amount_nodes[:1]
            if len(row)==3 and all(bounds(n)[1]>250 and bounds(n)[3]<min(dock)-4 for n in row):
                return row
            if bounds(anchor)[1]<=250:
                adb("shell","input","swipe",540,800,540,1100,420)
            else:
                adb("shell","input","swipe",540,1420,540,1140,420)
        else:
            adb("shell","input","swipe",540,1420,540,1140,420)
        time.sleep(.5)
    raise AssertionError(f"Subscription row not fully above dock ({title}, {secondary}, {amount}): {values(nodes)}")

def calendar_forecast():
    click_menu_tile("Календарь")
    seek("Месяц")
    click("Следующий")
    click("5")
    visible("QAPlus")
    subscription_event_above_dock("QAPlus","Подписка • запланировано","−"+cash_text(125))
    ns=snap("calendar_subscription_date")
    obs=" | ".join(values(ns))
    assert "QAPlus" in obs and "125,00" in obs and "Подписка • запланировано" in obs,obs
    # Return to the top without changing selected month.
    for _ in range(5): adb("shell","input","swipe",540,600,540,1300,400)
    click("Прогноз")
    visible("Прогнозный остаток")
    ns=snap("forecast_subscription_balance")
    obs=" | ".join(values(ns))
    assert "875,00" in obs and "1 000,00" in obs,obs
    visible("QAPlus")
    due=((datetime.now().replace(day=28)+timedelta(days=4)).replace(day=5)).strftime("%d.%m.%Y")
    subscription_event_above_dock("QAPlus",due,"−"+cash_text(125))
    ns=snap("forecast_subscription_due")
    obs=" | ".join(values(ns))
    assert due in obs and "125,00" in obs and "QAPaused" not in obs,obs
    home();assert_amount("after_subscription_forecast",1000)
    return "Exact dated subscription appears in day and forecast; paused excluded; future balance 875; actual balance unchanged"
    
def subscription_interval():
    click_menu_tile("Радар подписок")
    click("Добавить")
    seek("Новая подписка")
    edt("Название",0,"QAQuarter")
    edt("Сумма",1,"300")
    edt("Каждые (число)",2,"3")
    # Month is the default, with the custom count set explicitly.
    ns=snap("custom_subscription_interval")
    assert "Каждые (число)" in " | ".join(values(ns)),values(ns)
    click("Добавить",bottom=True)
    visible("QAQuarter")
    ns=snap("quarterly_subscription_created")
    obs=" | ".join(values(ns))
    assert "Каждые 3 мес." in obs and "300,00" in obs,obs
    # Return to the top: existing monthly 125 + new quarterly 300/3 = 225.
    for _ in range(5): adb("shell","input","swipe",540,600,540,1300,400)
    assert_amount("quarterly_monthly_equivalent",225)
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    click_menu_tile("Радар подписок")
    visible("QAQuarter")
    ns=snap("quarterly_subscription_restart")
    assert "Каждые 3 мес." in " | ".join(values(ns)),values(ns)
    home()
    return "Created quarterly subscription through UI, monthly equivalent 225 incl legacy; persisted after restart"

def select_calendar_day(day):
    _,ns=dump()
    # Actual Material3 emulator semantics: "Thursday, January 14, 2027".
    label_pattern=re.compile(r"\b"+str(day)+r",\s*\d{4}$")
    exact=[n for n in ns if any(label_pattern.search(n.get(a) or "") for a in ("text","content-desc")) and
           not any("Current selection:" in (n.get(a) or "") for a in ("text","content-desc")) and
           bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
    if not exact:
        exact=[n for n in ns if n.get("text")==str(day) and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
    assert exact, [(n.get("text"),n.get("content-desc"),bounds(n)) for n in ns if str(day) in str(n.attrib)]
    tap(exact[0])

def subscription_date_picker():
    click_menu_tile("Радар подписок")
    click("Добавить")
    seek("Новая подписка")
    edt("Название",0,"QACalendar")
    edt("Сумма",1,"75")
    date_button=seek("Дата списания:",scroll=True)
    old_date=date_button.get("text") or date_button.get("content-desc")
    tap(date_button)
    seek("Выбрать дату списания")
    ns=snap("subscription_calendar_picker")
    assert "Применить дату" in " | ".join(values(ns)),values(ns)
    select_calendar_day(14)
    click("Отмена",bottom=True)
    seek(old_date,scroll=True)
    click("Дата списания:",scroll=True)
    select_calendar_day(12)
    click("Применить дату",bottom=True)
    due=((datetime.now().replace(day=28)+timedelta(days=4)).replace(day=12)).strftime("%d.%m.%Y")
    seek("Дата списания: "+due,scroll=True)
    snap("subscription_calendar_date_selected")
    click("Добавить",bottom=True)
    visible("QACalendar")
    ns=snap("subscription_calendar_date_saved")
    assert due in " | ".join(values(ns)) and "QACalendar" in " | ".join(values(ns)),values(ns)
    home();assert_amount("calendar_selection_not_a_debit",1000)
    return "Calendar chooses exact 12th, cancelling preserves original date, saved date visible on card; no ledger mutation"

def subscription_edit():
    click_menu_tile("Радар подписок")
    click("Изменить подписку QAPlus")
    seek("Изменить подписку")
    edt("Сумма",1,"777")
    click("Отмена",bottom=True)
    visible("QAPlus")
    ns=snap("subscription_edit_cancelled")
    assert "125,00" in " | ".join(values(ns)) and "777,00" not in " | ".join(values(ns)),values(ns)
    click("Изменить подписку QAPlus")
    seek("Изменить подписку")
    edt("Название",0,"QAUpdated")
    edt("Сумма",1,"180")
    edt("Каждые (число)",2,"3")
    click("QASecond",scroll=True)
    click("Дата списания:",scroll=True)
    select_calendar_day(12)
    click("Применить дату",bottom=True)
    due=((datetime.now().replace(day=28)+timedelta(days=4)).replace(day=12)).strftime("%d.%m.%Y")
    seek("Дата списания: "+due,scroll=True)
    snap("subscription_edit_form")
    click("Сохранить",bottom=True)
    visible("QAUpdated")
    ns=snap("subscription_edit_saved")
    obs=" | ".join(values(ns))
    assert "QAUpdated" in obs and "QAPlus" not in obs and "180,00" in obs and "QASecond" in obs and "Каждые 3 мес." in obs and due in obs,obs
    # Inspect only synthetic app data on the isolated emulator to verify identity and count.
    prefs=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    stored=json.loads(prefs.find("string[@name='subscriptions']").text)
    assert len(stored)==2,stored
    updated=next(item for item in stored if item["id"]==1)
    assert updated["name"]=="QAUpdated" and updated["amount"]==180 and updated["intervalCount"]==3 and updated["nextDate"]==due and updated["accountName"]=="QASecond" and updated["active"],updated
    assert next(item for item in stored if item["id"]==2)["active"]==False
    home();assert_amount("edit_actual_balance",1000)
    click_menu_tile("Календарь")
    click("Следующий")
    click("Прогноз")
    visible("Прогнозный остаток")
    ns=snap("subscription_edit_recalculated_forecast")
    obs=" | ".join(values(ns))
    assert "820,00" in obs and "QAUpdated" in obs and due in obs and "QAPlus" not in obs,obs
    home()
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    click_menu_tile("Радар подписок")
    visible("QAUpdated")
    ns=snap("subscription_edit_restart")
    assert "QAUpdated" in " | ".join(values(ns)) and due in " | ".join(values(ns)),values(ns)
    return "In-place edit preserves id=1 and paused record; all fields update; cancel leaves original unchanged; forecast 820, actual balance 1000, persists on restart"

if __name__=="__main__":
    stages=[("1","subscription_calendar_and_forecast",calendar_forecast),
            ("2","subscription_custom_interval",subscription_interval),
            ("3","subscription_date_picker",subscription_date_picker),
            ("4","subscription_edit",subscription_edit)]
    chosen=os.environ.get("VIP_SUBSCRIPTION_STAGE","4")
    selected=[(n,label,fn) for n,label,fn in stages if chosen in ("all",n)]
    assert selected,chosen
    try:
        for n,label,fn in selected:
            if test("subscription_seed_"+n,seed): test(label,fn)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        if len(RESULTS)!=2*len(selected) or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
