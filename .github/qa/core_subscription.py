"""Real Android manual subscription charging: currency guard, atomic date/ledger update."""
from functional import *
from signed_candidate_upgrade import start, slow_find, device_day
from datetime import timedelta

APK="app/build/outputs/apk/debug/app-debug.apk"

def read():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return [json.loads(root.find("string[@name='"+key+"']").text) for key in ("accounts","transactions","subscriptions")]

def seed(currency, active=True):
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    first=(device_day().replace(day=28)+timedelta(days=4)).replace(day=5)
    nextmonth=(first.replace(day=28)+timedelta(days=4)).replace(day=5)
    root=ET.Element("map")
    for key,val in dict(accounts=[dict(name="QACard",balance=1000,currency="RUB",type="Карта")],
                        transactions=[],subscriptions=[dict(id=11,name="QAService",amount=125,currency=currency,
                           accountName="QACard",period="Месяц",nextDate=first.strftime("%d.%m.%Y"),active=active)]).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    return first.strftime("%d.%m.%Y"),nextmonth.strftime("%d.%m.%Y")

def open_charge():
    click_menu_tile("Радар подписок")
    slow_find("QAService",True)
    tap(slow_find("Списать",True))
    time.sleep(1)

def mismatch():
    due,_=seed("USD")
    before=read()
    open_charge()
    snap("charge_currency_mismatch")
    assert read()==before,read()
    assert before[0][0]["balance"]==1000 and not before[1] and before[2][0]["nextDate"]==due,before
    return "Named RUB account cannot debit a USD-denominated subscription; no money or date changes."

def charge(paused=False):
    due,next_due=seed("RUB", active=not paused)
    open_charge()
    for _ in range(10):
        a,t,s=read()
        if len(t)==1 and a[0]["balance"]==875 and s[0]["nextDate"]==next_due: break
        time.sleep(.5)
    assert a[0]["balance"]==875 and len(t)==1 and t[0]["amount"]==125 and t[0]["accountName"]=="QACard" and t[0]["currency"]=="RUB", (a,t,s)
    assert s[0]["nextDate"]==next_due and s[0]["id"]==11 and s[0]["active"] is (not paused),s
    adb("shell","am","force-stop",PKG)
    start()
    assert read()==[a,t,s],read()
    assert_amount("charge_paused_restart" if paused else "charge_restart",875)
    return "Paused explicit charge debits 125, advances the next date and remains paused after restart." if paused else "125 RUB manual charge and next monthly due date commit atomically; restart preserves the exact ledger."

if __name__=="__main__":
    for name,fn in [("charge_currency_guard",mismatch),("charge_date_ledger",charge),("charge_paused_manual",lambda: charge(paused=True))]:
        if not test(name,fn): raise SystemExit(1)
