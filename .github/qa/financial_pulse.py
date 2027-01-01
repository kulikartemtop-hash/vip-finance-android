from functional import *
from datetime import datetime, timedelta
import tempfile

THEMES = [("Graphite Gold","graphite_gold"), ("Royal Sapphire","royal_sapphire"), ("Titanium Carbon","titanium_carbon")]

def seed_demo():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    # Only synthetic fixture data, on a fresh emulator (never a real user's database).
    today=datetime.now().replace(hour=9,minute=0,second=0,microsecond=0)
    ts=lambda d:int((today+timedelta(days=d)).timestamp()*1000)
    date=lambda d:(today+timedelta(days=d)).strftime("%d.%m.%Y")
    accounts=[dict(name="Основная карта",balance=68400,currency="RUB",type="Карта"),
              dict(name="Наличные",balance=16000,currency="RUB",type="Наличные"),
              dict(name="Резерв",balance=50000,currency="RUB",hidden=True)]
    tx=[dict(id=1,title="Зарплата",amount=95000,income=True,accountName="Основная карта",category="Зарплата",timestamp=ts(-15),currency="RUB",balanceApplied=True,operationType="income")]
    for i in range(1,15):
        tx.append(dict(id=i+10,title="Продукты",amount=650+(i%4)*120,income=False,accountName="Основная карта",category="Продукты",timestamp=ts(-i),currency="RUB",balanceApplied=True,operationType="expense"))
    tx += [dict(id=100,title="Кофе и продукты",amount=780,income=False,accountName="Основная карта",category="Продукты",timestamp=min(ts(0)-8*3600000,int(time.time()*1000)),currency="RUB",balanceApplied=True,operationType="expense"),
           dict(id=101,title="Зарплата",amount=95000,income=True,accountName="Основная карта",category="Зарплата",timestamp=ts(12),currency="RUB",balanceApplied=False,operationType="income")]
    budgets=[dict(id=1000,name="Продукты",category="Продукты",limit=19000,currency="RUB",period="Месяц"),
             dict(id=1001,name="Транспорт",category="Транспорт",limit=8000,currency="RUB",period="Месяц")]
    reminders=[dict(id=2000,title="Квартплата",amount=8500,date=date(4),repeat="Один раз",done=False)]
    debts=[dict(id=3000,person="Рассрочка",amount=4200,mine=True,dueDate=date(9),paid=0)]
    subscriptions=[dict(id=4000,name="Подписка",amount=1290,currency="RUB",category="Подписки",accountName="Основная карта",period="Месяц",nextDate=date(6),active=True)]
    root=ET.Element("map")
    for key,val in dict(accounts=accounts,transactions=tx,budgets=budgets,reminders=reminders,debts=debts,subscriptions=subscriptions).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    file=OUT/"synthetic_demo_prefs.xml"
    ET.ElementTree(root).write(file,encoding="utf-8",xml_declaration=True)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=file.read_bytes(),check=True)
    assert "68400" in adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml")
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    for _ in range(5):
        _,ns=dump()
        if match(ns,"Позже"): tap(match(ns,"Позже")[0]);continue
        if match(ns,"Allow"): tap(match(ns,"Allow")[0]);continue
        if match(ns,"ОБЩИЙ БАЛАНС"): break
        time.sleep(1)
    seek("ОБЩИЙ БАЛАНС")
    assert_amount("demo_hero",84400)
    return "Synthetic accounts, salary and bills loaded; hidden reserve excluded"

def frame_pulse(name):
    for _ in range(12):
        _,ns=dump()
        top=match(ns,"ФИНАНСОВЫЙ ПУЛЬС")
        bottom=match(ns,"Детали прогноза") or match(ns,"Календарь")
        if top and bottom and match(ns,"Дневной ориентир") and match(ns,"Платежи впереди"):
            time.sleep(1.5)
            return snap(name)
        if top and center(top[0])[1] < 230:
            adb("shell","input","swipe",540,680,540,1000,350)
        else:
            adb("shell","input","swipe",540,1460,540,980,350)
        time.sleep(.6)
    raise AssertionError("Whole pulse card not visible: "+str(values(ns)))

def select_theme(title):
    _, ns = dump()
    if not match(ns, "VIP STUDIO"):
        click("Настройки")
    # Scroll the modal itself slowly in both directions; fast swipes can skip style tiles.
    for direction in (1, -1):
        for _ in range(15):
            _,ns=dump()
            if match(ns,title):
                tap(match(ns,title)[0])
                seek("Выбрана: "+title,scroll=False)
                click("Закрыть")
                return
            adb("shell","input","swipe",540,1100 if direction==1 else 780,540,780 if direction==1 else 1100,550)
            time.sleep(.4)
    raise AssertionError("Theme tile not found: "+str(values(ns)))

def choose(title,key):
    select_theme(title)
    ns=frame_pulse("pulse_"+key)
    observed=" | ".join(values(ns))
    for label in ("ФИНАНСОВЫЙ ПУЛЬС","До зарплаты","Дневной ориентир","Прогноз остатка","Платежи впереди","13 990,00","Траты сегодня","Ориентир/день"):
        assert label in observed, (label,observed)
    return "Real dashboard screenshot with selected theme and live forecast"

def privacy():
    click("Скрыть баланс")
    ns=frame_pulse("pulse_private")
    observed=" | ".join(values(ns))
    assert "Суммы скрыты" in observed and "13 990,00" not in observed and "До зарплаты" not in observed,observed
    click("Скрыть баланс")
    ns=frame_pulse("pulse_restored")
    assert "13 990,00" in " | ".join(values(ns))
    return "Pulse hides financial quantities and private horizon immediately"

if __name__ == "__main__":
    try:
        if test("synthetic_seed",seed_demo):
            for title,key in THEMES:
                test(key,lambda t=title,k=key:choose(t,k))
            test("privacy",privacy)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
        if len(RESULTS)!=5 or any(x["status"]!="PASS" for x in RESULTS): raise SystemExit(1)
