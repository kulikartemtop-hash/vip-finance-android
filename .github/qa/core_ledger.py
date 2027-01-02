"""Real Android goal deposit/ledger reversal: no double refund, exact preservation after restart."""
from functional import *
from signed_candidate_upgrade import start, slow_find

def read_core():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return [json.loads(root.find("string[@name='"+key+"']").text) for key in ("accounts","transactions","goals")]

def wait_core(balance, saved, count):
    for _ in range(10):
        a,t,g=read_core()
        if len(t)==count and abs(a[0]["balance"]-balance)<0.001 and abs(g[0]["saved"]-saved)<0.001:
            return a,t,g
        time.sleep(.5)
    raise AssertionError((a,t,g,balance,saved,count))

def run():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    root=ET.Element("map")
    for key,val in dict(accounts=[dict(name="QACard",balance=1000,currency="RUB",type="Карта")],
                        transactions=[],goals=[dict(id=10,name="QAGoal",target=500,saved=0,currency="RUB")]).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    click_menu_tile("Цели")
    tap(slow_find("+ Пополнить",True))
    seek("Пополнить цель")
    edt("Сколько добавить",0,"125")
    click("Пополнить",bottom=True)
    a,t,g=wait_core(875,125,1)
    assert t[0]["roundUpGoalId"]==10 and t[0]["roundUpDebit"]==0 and t[0]["roundUpCredit"]==125,t
    assert t[0]["amount"]==125 and t[0]["balanceApplied"],t
    adb("shell","am","force-stop",PKG)
    start()
    wait_core(875,125,1)
    assert_amount("core_goal_after_restart",875)
    click("Операции",bottom=True)
    slow_find("Пополнение цели: QAGoal",True)
    _,nodes=dump()
    ordinary=[n for n in match(nodes,"Удалить") if n.get("text")=="Удалить" or n.get("content-desc")=="Удалить"]
    if ordinary:
        tap(slow_find("Удалить",True))
    else:
        tap(slow_find("Действия: Пополнение цели: QAGoal",True))
        click("Удалить",bottom=True)
    wait_core(1000,0,0)
    adb("shell","am","force-stop",PKG)
    start()
    wait_core(1000,0,0)
    assert_amount("core_goal_reversed_after_restart",1000)
    return "Exact direct goal contribution 125 and same-account debit saved together; removal restores balance and goal precisely after restart."

if __name__=="__main__":
    if not test("core_goal_ledger",run):raise SystemExit(1)
