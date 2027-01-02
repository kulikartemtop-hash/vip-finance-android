"""Actual Android checks for 18.5 monthly rollover and redistribution."""
from functional import *
from signed_candidate_upgrade import start, slow_find, device_day
from budget_indicators import go_budgets, find_label_frame, visible_text
from datetime import timedelta

APK = "app/build/outputs/apk/debug/app-debug.apk"

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return {n.get("name"):n.text if n.tag=="string" else n.get("value") for n in root}

def data():
    p=prefs()
    return [json.loads(p[k]) for k in ("accounts","transactions","budgets")]

def fixture(budgets=None):
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    now=device_day()
    first=now.replace(day=1)
    previous=(first-timedelta(days=1)).replace(day=1)
    src=dict(id=11,name="QAFood",category="QAFood",limit=1000,currency="RUB",period="Месяц",matchingMode="category")
    dst=dict(src,id=12,name="QAFuel",category="QAFuel")
    if budgets is None: budgets=[src,dst]
    tx=[dict(id=1,title="QAFood",amount=400,income=False,accountName="QACard",category="QAFood",timestamp=int(previous.timestamp()*1000)+3600000,currency="RUB",operationType="expense",balanceApplied=True),
        dict(id=2,title="QAFood",amount=200,income=False,accountName="QACard",category="QAFood",timestamp=int(first.timestamp()*1000),currency="RUB",operationType="expense",balanceApplied=True)]
    root=ET.Element("map")
    for key,val in dict(accounts=[dict(name="QACard",balance=10000,currency="RUB",type="Карта")],
                        transactions=tx,budgets=budgets,categories=[dict(id=101,name="QAFood",kind="expense"),dict(id=102,name="QAFuel",kind="expense")]).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    assert_amount("accuracy_budget_start_balance",10000)

def enable_rollover():
    fixture()
    go_budgets()
    # First card is QAFood, edit button is immediately beneath it.
    find_label_frame("Изменить")
    click("Изменить")
    seek("Изменить бюджет")
    label=slow_find("Переносить остаток на следующий месяц")
    _,nodes=dump()
    # Compose exposes the Material3 switch as android.view.View, not a
    # native android.widget.Switch. Locate the real checkable control at the
    # same height and immediately to the right of its visible label.
    label_node=match(nodes,"Переносить остаток на следующий месяц")[0]
    lx0,ly0,lx1,ly1=bounds(label_node)
    switches=[n for n in nodes if n.get("checkable")=="true" and n.get("clickable")=="true"
              and n.get("enabled")=="true" and bounds(n)[0]>=lx1-5
              and ly0<=center(n)[1]<=ly1]
    assert len(switches)==1,(label_node.attrib,[n.attrib for n in switches])
    assert switches[0].get("checked")=="false",switches[0].attrib
    tap(switches[0])
    _,nodes=dump()
    assert any(n.get("checkable")=="true" and n.get("checked")=="true" for n in nodes),values(nodes)
    snap("budget_enable_rollover")
    save()
    a,t,b=data()
    source=next(x for x in b if x["id"]==11)
    assert source["rolloverStartMonth"]>0 and source["rolloverLimits"],source
    assert source["monthlyAllocationChanges"]=="",source
    go_budgets()
    ns=find_label_frame("Накоплено: "+cash_text(0))
    assert "Доступный лимит: "+cash_text(1000) in visible_text(ns),visible_text(ns)
    # Simulate crossing a month boundary by re-seeding the exact saved allocation
    # at the previous month, not by rooting/changing clock on the emulator.
    month=source["rolloverStartMonth"]
    source["rolloverStartMonth"]=month-1
    source["rolloverLimits"]=f"{month-1}:100000"
    target=next(x for x in b if x["id"]==12)
    fixture([source,target])
    go_budgets()
    ns=find_label_frame("Накоплено: "+cash_text(600))
    assert "Доступный лимит: "+cash_text(1600) in visible_text(ns),visible_text(ns)
    snap("budget_previous_month_carry")
    return "Opt-in via actual edit; original month starts with zero carry, simulated next month carries 600."

def transfer_button():
    # The TextView label remains enabled even when its clickable parent is
    # disabled. Assert the real confirmation control (and never its text).
    _,nodes=dump()
    labels=[n for n in nodes if n.get("text")=="Перенести"]
    assert len(labels)==1,values(nodes)
    parents={child:parent for parent in nodes for child in list(parent)}
    button=labels[0]
    while button.get("clickable")!="true" and button in parents: button=parents[button]
    assert button.get("clickable")=="true",button.attrib
    return button

def redistribution():
    before=data()
    go_budgets()
    find_label_frame("Перераспределить")
    click("Перераспределить")
    seek("Перераспределение бюджета")
    assert "Из: QAFood" in visible_text(dump()[1]),visible_text(dump()[1])
    edt("Сумма (RUB)",0,"2000")
    seek("Укажите сумму в пределах свободного остатка.")
    invalid=transfer_button()
    assert invalid.get("enabled")=="false",invalid.attrib
    tap(invalid)
    seek("Перераспределение бюджета")
    assert data()==before,data()
    edt("Сумма (RUB)",0,"250")
    seek("После: QAFood")
    snap("budget_transfer_preview")
    valid=transfer_button()
    assert valid.get("enabled")=="true",valid.attrib
    tap(valid)
    time.sleep(1)
    a,t,b=data()
    assert a==before[0] and t==before[1],(a,t)
    src=next(x for x in b if x["id"]==11)
    dst=next(x for x in b if x["id"]==12)
    assert src["limit"]==1000 and dst["limit"]==1000
    assert src["monthlyAllocationChanges"].endswith(":-25000") and dst["monthlyAllocationChanges"].endswith(":25000"),b
    ns=find_label_frame("Доступный лимит: "+cash_text(1350))
    snap("budget_redistributed_source")
    adb("shell","am","force-stop",PKG);start()
    assert data()==[a,t,b],data()
    go_budgets()
    ns=find_label_frame("Доступный лимит: "+cash_text(1350))
    snap("budget_redistribution_restart")
    home();assert_amount("budget_redistribution_same_balance",10000)
    return "Overspend rejected; 250 allocation moved only; ledger and base unchanged; restart retains new limit."

if __name__=="__main__":
    for name,fn in [("budget_rollover",enable_rollover),("budget_redistribution",redistribution)]:
        if not test(name,fn): raise SystemExit(1)
