"""Quick entry and daily budget, real Android UI on synthetic data only."""
from functional import *
from signed_candidate_upgrade import start, slow_find, device_day, set_field
from datetime import datetime, timedelta

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return {n.get("name"):n.text if n.tag=="string" else n.get("value") for n in root}

def ledger():
    p=prefs()
    return json.loads(p["accounts"]),json.loads(p["transactions"])

def seed():
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    day=device_day()
    ts=lambda d:int((day+timedelta(days=d,hours=9)).timestamp()*1000)
    data={
        "accounts":[dict(name="QAA",balance=10000,currency="RUB"),dict(name="QAB",balance=3000,currency="RUB"),
                    dict(name="QAHidden",balance=5000,currency="RUB",hidden=True)],
        "transactions":[dict(id=i, title=cat, amount=50,income=inc,accountName="QAA",currency="RUB",category=cat,
                           operationType="income" if inc else "expense",timestamp=ts(offset),balanceApplied=applied)
                        for i,cat,inc,offset,applied in [
                            (1,"Продукты",False,-1,True),(2,"Продукты",False,-2,True),
                            (3,"Транспорт",False,-1,True),(4,"Зарплата",True,-3,True),
                            (5,"Зарплата",True,4,False)]]
    }
    root=ET.Element("map")
    for k,v in data.items(): ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    ET.SubElement(root,"boolean",name="auto_backup_enabled",value="false")
    file=OUT/"quick_fixture.xml";ET.ElementTree(root).write(file,encoding="utf-8",xml_declaration=True)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=file.read_bytes(),check=True)
    start()
    assert_amount("quick_initial_total",13000)
    assert prefs().get("quick_entry_account_expense") is None
    return "Fresh synthetic balances; a future salary sets a five-day horizon"

def verified_description(text):
    # Emulator software rendering can coalesce the last input events while its IME
    # is opening. Verify the actual editable value before ever pressing Save.
    edt("Описание",1,text)
    def edit_nodes():
        _,nodes=dump()
        fields=[n for n in nodes if n.get("class","").endswith("EditText") and
                bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
        fields.sort(key=lambda n:center(n)[1])
        return fields
    for attempt in range(3):
        fields=edit_nodes()
        if any(n.get("text")==text for n in fields):
            print("VERIFIED description:",text,flush=True)
            return
        assert len(fields)>=2,[(n.get("text"),bounds(n)) for n in fields]
        target=(match(fields,"Описание") or [fields[1]])[0]
        print("Retry description; actual:",target.get("text"),flush=True)
        before=os.environ.get("VIP_PACED_INPUT")
        os.environ["VIP_PACED_INPUT"]="1"
        try:
            # set_field clears up to 24 characters and paces every new character.
            set_field(target,text)
        finally:
            if before is None: os.environ.pop("VIP_PACED_INPUT",None)
            else: os.environ["VIP_PACED_INPUT"]=before
    fields=edit_nodes()
    assert any(n.get("text")==text for n in fields),[(n.get("text"),bounds(n)) for n in fields]

def open_expense():
    sheet("Расход")
    seek("Новый расход")

def preview(expected,before,name):
    labels=" | ".join(values(snap(name))).replace("\u00a0"," ").replace("\u202f"," ")
    assert "Доступно сегодня после расхода" in labels,labels
    assert cash_text(expected) in labels and "До: "+cash_text(before) in labels,labels

def cancel_no_changes():
    base=ledger()
    open_expense()
    edt("Сумма",0,"500")
    tap(slow_find("QAB",exact=True))
    preview(2100,2600,"quick_preview_cancel")
    tap(slow_find("Дополнительно",exact=True))
    slow_find("Дата и время")
    snap("quick_advanced_fields")
    click("Отмена",bottom=True)
    assert ledger()==base
    assert prefs().get("quick_entry_account_expense") is None
    return "Expense preview 2100 after 500, optional details accessible, cancel leaves data/defaults unchanged"

def save_optional_description():
    base=ledger()
    open_expense()
    edt("Сумма",0,"500")
    tap(slow_find("QAB",exact=True))
    slow_find("Частые категории")
    seek("Продукты")
    preview(2100,2600,"quick_category_choices")
    save()
    a,t=ledger()
    assert len(t)==len(base[1])+1
    assert t[-1]["title"]=="Продукты" and t[-1]["category"]=="Продукты" and t[-1]["accountName"]=="QAB",t[-1]
    assert [x["balance"] for x in a if x["name"]=="QAB"]==[2500.0],a
    assert prefs()["quick_entry_account_expense"]=="QAB"
    assert_amount("quick_saved_total",12500)
    return "Amount-only expense recorded once using frequent category and selected account"

def repeat_and_independent_income():
    adb("shell","am","force-stop",PKG);start()
    open_expense()
    edt("Сумма",0,"100")
    verified_description("QARepeat")
    # No account selection. Choose the other frequent category directly.
    slow_find("Частые категории")
    tap(slow_find("Транспорт",exact=True))
    preview(2000,2100,"quick_repeat_preview")
    save()
    a,t=ledger()
    assert t[-1]["title"]=="QARepeat" and t[-1]["accountName"]=="QAB" and t[-1]["category"]=="Транспорт",t[-1]
    assert [x["balance"] for x in a if x["name"]=="QAB"]==[2400.0],a
    sheet("Доход");seek("Новый доход")
    edt("Сумма",0,"300")
    # An expense default must not leak into income.
    snap("quick_income_defaults")
    save()
    a,t=ledger()
    assert t[-1]["income"] and t[-1]["category"]=="Зарплата" and t[-1]["accountName"]=="QAA",t[-1]
    assert prefs()["quick_entry_account_income"]=="QAA" and prefs()["quick_entry_account_expense"]=="QAB"
    assert_amount("quick_separate_defaults",12700)
    return "Expense account retained after restart, frequent alternate picked, income account and category independent"

def privacy_and_hidden_fallback():
    # Simulate previously chosen hidden/deleted account by editing only isolated debug prefs after stopping.
    adb("shell","am","force-stop",PKG)
    raw=adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml")
    root=ET.fromstring(raw)
    root.find("./string[@name='quick_entry_account_expense']").text="QAHidden"
    hidden=root.find("./boolean[@name='hide_balances']")
    if hidden is None: hidden=ET.SubElement(root,"boolean",name="hide_balances")
    hidden.set("value","true")
    file=OUT/"quick_hidden_fixture.xml";ET.ElementTree(root).write(file,encoding="utf-8",xml_declaration=True)
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=file.read_bytes(),check=True)
    start()
    open_expense();edt("Сумма",0,"50");verified_description("QAHiddenDefault")
    labels=" | ".join(values(snap("quick_hidden_preview")))
    assert "Дневной остаток • суммы скрыты" in labels and "Доступно сегодня после расхода" not in labels,labels
    save()
    a,t=ledger()
    assert t[-1]["accountName"]=="QAA" and t[-1]["title"]=="QAHiddenDefault",t[-1]
    assert [x["balance"] for x in a if x["name"]=="QAHidden"]==[5000.0],a
    return "Hidden account never silently preselected; privacy hides projected balance"

if __name__=="__main__":
    for name,fn in [("fixture",seed),("cancel_preview",cancel_no_changes),("optional_description",save_optional_description),
                    ("defaults_and_frequencies",repeat_and_independent_income),("hidden_fallback",privacy_and_hidden_fallback)]:
        if not test(name,fn): raise SystemExit(1)
