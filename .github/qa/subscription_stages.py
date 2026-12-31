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
    data={"accounts":[dict(name="QACard",balance=1000,currency="RUB",type="Карта")],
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

def calendar_forecast():
    click_menu_tile("Календарь")
    seek("Месяц")
    click("Следующий")
    click("5")
    visible("QAPlus")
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
    ns=snap("forecast_subscription_due")
    obs=" | ".join(values(ns))
    due=((datetime.now().replace(day=28)+timedelta(days=4)).replace(day=5)).strftime("%d.%m.%Y")
    assert due in obs and "125,00" in obs and "QAPaused" not in obs,obs
    home();assert_amount("after_subscription_forecast",1000)
    return "Exact dated subscription appears in day and forecast; paused excluded; future balance 875; actual balance unchanged"
    
def subscription_interval():
    click_menu_tile("Подписки")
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
    click_menu_tile("Подписки")
    visible("QAQuarter")
    ns=snap("quarterly_subscription_restart")
    assert "Каждые 3 мес." in " | ".join(values(ns)),values(ns)
    home()
    return "Created quarterly subscription through UI, monthly equivalent 225 incl legacy; persisted after restart"

if __name__=="__main__":
    try:
        if test("subscription_seed",seed) and test("subscription_calendar_and_forecast",calendar_forecast): test("subscription_custom_interval",subscription_interval)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        if len(RESULTS)!=3 or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
