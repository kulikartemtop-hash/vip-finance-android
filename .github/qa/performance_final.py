"""Compare exact 18.6.0 and the candidate on the same disposable emulator.
All records are synthetic; use no real bank/owner data. UI assertion failures are
never swallowed. Frame timings are descriptive (runner load is uncontrolled)."""
from functional import *
from compact_history import navigate_dock
from splash_six import top_is, wait_until
from datetime import datetime, timedelta
from time import monotonic
from tempfile import TemporaryDirectory
import sqlite3

ROWS = 6000
BASE_BALANCE = 1234567.89
MUTATION_AMOUNT = 37
MUTATION_TITLE = "QAPerfAdd"
BASE = os.getenv("PERF_BASE_APK")
CANDIDATE = os.getenv("PERF_CANDIDATE_APK", "app/build/outputs/apk/debug/app-debug.apk")
ACT = PKG+"/.SplashActivity"

def update_splash_log():
    return adb("logcat","-d","-s","VIP_SPLASH:D","*:S")

def seed(apk,name):
    adb("uninstall",PKG,check=False)
    adb("install","-g",apk,timeout=120)
    at = int((datetime.now()-timedelta(days=1)).timestamp()*1000)
    tx=[dict(id=i+1,title=f"QAPerf{i:05d}",amount=i%20+1.25,income=False,accountName="QAPerfCard",
        category="Продукты",timestamp=at-(ROWS-i)*60000,currency="RUB",balanceApplied=True,
        operationType="expense",note="Synthetic test",tags="perf") for i in range(ROWS)]
    root=ET.Element("map")
    for k,v in dict(accounts=[dict(name="QAPerfCard",balance=BASE_BALANCE,currency="RUB",type="Карта")],
                    transactions=tx).items():
        ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","royal_sapphire"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated",True),("compact_history",True),("auto_backup_enabled",False),("shake_to_hide",False)):
        ET.SubElement(root,"boolean",name=k,value=str(v).lower())
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
                   input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True,timeout=45)

def wait_board(balance=BASE_BALANCE,timeout=60):
    end=monotonic()+timeout
    while monotonic()<end:
        _,ns=dump()
        # Dismiss normal OS notification prompt or an available release prompt.
        for label in ("Позже","Allow"):
            hits=match(ns,label)
            if hits:
                tap(hits[0]); break
        else:
            if match(ns,"ОБЩИЙ БАЛАНС") and cash_text(balance) in " ".join(values(ns)).replace("\u00a0"," ").replace("\u202f"," "):
                return ns
        time.sleep(.25)
    raise AssertionError("home did not become ready with exact synthetic balance: "+str(values(ns)))

def clear_logs():
    adb("logcat","-c")
    adb("logcat","-b","events","-c")

def cold(name,balance=BASE_BALANCE):
    adb("shell","am","force-stop",PKG)
    clear_logs()
    begin=monotonic()
    raw=adb("shell","am","start","-W","-n",ACT,timeout=45)
    wait_until(lambda:top_is("MainActivity"),45,"Cold splash did not reach MainActivity")
    wait_board(balance)
    took=round((monotonic()-begin)*1000)
    logs=update_splash_log()
    m=re.search(r"timeline-finish elapsedMs=(\d+)",logs)
    assert m,logs
    ms=int(m.group(1))
    assert 6000<=ms<=10000, (name,ms)
    data=adb("logcat","-d","-s","VIP_PERF:D","*:S")
    dm=re.search(r"startup-data-ready elapsedMs=(\d+)",data)
    (OUT/f"{name}_cold.txt").write_text(raw+"\n"+logs+"\n"+data,encoding="utf-8")
    print(f"PERF_COLD {name}: home_with_splash={took}ms splash={ms}ms data_load={dm.group(1) if dm else 'not instrumented'}",flush=True)
    process_checks()
    return dict(home_with_splash_ms=took,splash_ms=ms,startup_data_ms=int(dm.group(1)) if dm else None)

def visible_ids(nodes):
    return set(re.findall(r"QAPerf\d{5}", " ".join(values(nodes))))

def warm(name,expect_fast):
    process_checks()
    adb("shell","input","keyevent","KEYCODE_HOME")
    time.sleep(.8)
    clear_logs()
    begin=monotonic()
    adb("shell","am","start","-W","-n",ACT,timeout=45)
    wait_until(lambda:top_is("MainActivity"),25,"Warm launcher did not return to activity")
    ms=round((monotonic()-begin)*1000)
    splash=update_splash_log()
    if expect_fast:
        assert "timeline-start" not in splash, "Warm resume unexpectedly replayed splash"
        assert ms<5500, ms
        _,ns=dump()
        assert match(ns,"ИСТОРИЯ ДВИЖЕНИЯ") and visible_ids(ns), values(ns)
    print(f"PERF_WARM {name}: {ms}ms; splash_replayed={'timeline-start' in splash}",flush=True)
    return dict(ms=ms,splash_replayed="timeline-start" in splash)

def scrolling(name):
    navigate_dock("Операции","ИСТОРИЯ ДВИЖЕНИЯ")
    _,ns=dump()
    assert match(ns,"6000 записей") and match(ns,"Компактный"),values(ns)
    initial=visible_ids(ns)
    assert initial,values(ns)
    adb("shell","dumpsys","gfxinfo",PKG,"reset")
    for _ in range(14):
        adb("shell","input","swipe",540,1500,540,750,250)
        time.sleep(.13)
    time.sleep(.65)
    stats=adb("shell","dumpsys","gfxinfo",PKG)
    (OUT/f"{name}_gfxinfo.txt").write_text(stats,encoding="utf-8")
    _,ns=dump()
    after=visible_ids(ns)
    assert after and after != initial,(initial,after,values(ns))
    frame={}
    for key,pattern in (("frames",r"Total frames rendered:\s*(\d+)"),("janky_percent",r"Janky frames:\s*\d+\s*\(([\d.]+)%\)"),
                        ("p95_ms",r"95th percentile:\s*(\d+)ms"),("p50_ms",r"50th percentile:\s*(\d+)ms")):
        m=re.search(pattern,stats)
        if m:frame[key]=float(m.group(1))
    assert frame.get("frames",0)>0,stats[:1000]
    snap(name+"_history")
    print(f"PERF_SCROLL {name}: "+json.dumps(frame),flush=True)
    return frame

def process_checks():
    crashes=adb("logcat","-d","-b","crash")
    anr=adb("logcat","-d","-b","events","-s","am_anr:I","*:S")
    assert PKG not in crashes,crashes[-4000:]
    assert PKG not in anr,anr[-4000:]

def mirror_ledger():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml",timeout=60))
    return (json.loads(root.find("string[@name='accounts']").text),
            json.loads(root.find("string[@name='transactions']").text))

def assert_balance(accounts,expected):
    assert len(accounts)==1 and accounts[0]["name"]=="QAPerfCard" and accounts[0]["currency"]=="RUB",accounts
    assert abs(accounts[0]["balance"]-expected)<.00001,(expected,accounts)

def wait_mirror(expected_count,expected_balance):
    deadline=monotonic()+25
    while monotonic()<deadline:
        try:
            a,t=mirror_ledger()
            if len(t)==expected_count and len(a)==1 and abs(a[0]["balance"]-expected_balance)<.00001:
                assert_balance(a,expected_balance)
                ids={row["id"] for row in t}
                assert len(ids)==len(t) and set(range(1,ROWS+1))<=ids,(len(ids),len(t))
                return t
        except (ET.ParseError,TypeError,AttributeError,subprocess.SubprocessError,json.JSONDecodeError):
            pass
        time.sleep(.25)
    raise AssertionError(f"Ledger mirror not durable with {expected_count} rows and exact balance {expected_balance}")

def canonical_database_after_stop():
    # Only the disposable synthetic Android DB: take a consistent snapshot
    # after the process is stopped and replay any outstanding SQLite WAL locally.
    process_checks()
    adb("shell","am","force-stop",PKG)
    filename="vip_finance_v13.db"
    names=adb("shell","run-as",PKG,"ls","databases").splitlines()
    assert filename in names,names
    with TemporaryDirectory() as tmp:
        target=Path(tmp)/filename
        for suffix in ("","-wal","-shm"):
            item=filename+suffix
            if item in names:
                (Path(tmp)/item).write_bytes(adb("exec-out","run-as",PKG,"cat","databases/"+item,
                                                binary=True,timeout=90))
        with sqlite3.connect(target) as db:
            rows={row[0]:row for row in db.execute("SELECT * FROM tx_records ORDER BY id")}
            accounts=json.loads(db.execute("SELECT payload FROM entity_store WHERE entity_key='accounts'").fetchone()[0])
    return rows,accounts

def mutations(name):
    start_rows,start_accounts=canonical_database_after_stop()
    assert set(start_rows)==set(range(1,ROWS+1)),len(start_rows)
    assert_balance(start_accounts,BASE_BALANCE)
    cold(name+"_mutation_before")
    sheet("Расход")
    seek("Новый расход")
    edt("Сумма",0,str(MUTATION_AMOUNT))
    # Verify actual field rather than assume that all IME events landed.
    from quick_entry import verified_description
    verified_description(MUTATION_TITLE)
    button=seek("Сохранить",bottom=True)
    assert button.get("enabled")!="false"
    begin=monotonic()
    tap(button)
    wait_board(BASE_BALANCE-MUTATION_AMOUNT)
    add_visible=round((monotonic()-begin)*1000)
    added_mirror=wait_mirror(ROWS+1,BASE_BALANCE-MUTATION_AMOUNT)
    add_mirror=round((monotonic()-begin)*1000)
    new=[row for row in added_mirror if row["title"]==MUTATION_TITLE]
    assert len(new)==1 and new[0]["amount"]==MUTATION_AMOUNT and not new[0]["income"] and new[0]["accountName"]=="QAPerfCard",new
    new_id=new[0]["id"]
    added_rows,added_accounts=canonical_database_after_stop()
    assert_balance(added_accounts,BASE_BALANCE-MUTATION_AMOUNT)
    assert set(added_rows)==set(start_rows)|{new_id},(len(added_rows),new_id)
    assert all(added_rows[id]==row for id,row in start_rows.items()),"A historical SQLite transaction changed after adding one"
    assert added_rows[new_id][1]==MUTATION_TITLE and added_rows[new_id][2]==MUTATION_AMOUNT

    # Restart into persisted state before deleting: this exercises the actual
    # canonical DB, not only in-memory Compose state or the preferences mirror.
    cold(name+"_mutation_saved",BASE_BALANCE-MUTATION_AMOUNT)
    navigate_dock("Операции","ИСТОРИЯ ДВИЖЕНИЯ")
    seek("6001 записей")
    click("Действия: "+MUTATION_TITLE)
    button=seek("Удалить")
    begin=monotonic()
    tap(button)
    seek("6000 записей")
    remove_visible=round((monotonic()-begin)*1000)
    wait_mirror(ROWS,BASE_BALANCE)
    remove_mirror=round((monotonic()-begin)*1000)
    restored_rows,restored_accounts=canonical_database_after_stop()
    assert restored_rows==start_rows,"SQLite ledger differs from all original 6000 rows after reversal"
    assert_balance(restored_accounts,BASE_BALANCE)
    cold(name+"_mutation_reversed")
    navigate_dock("Операции","ИСТОРИЯ ДВИЖЕНИЯ")
    seek("6000 записей")
    assert not match(dump()[1],MUTATION_TITLE),"Deleted probe row reappeared after restart"
    report=dict(add_visible_ms=add_visible,add_mirror_ms=add_mirror,remove_visible_ms=remove_visible,
                remove_mirror_ms=remove_mirror,original_rows=len(start_rows),restored_rows=len(restored_rows),
                restored_balance=BASE_BALANCE)
    print(f"PERF_MUTATION {name}: "+json.dumps(report),flush=True)
    return report

def case(apk,name,expect_fast):
    seed(apk,name)
    first=cold(name+"_migration")
    second=cold(name+"_canonical")
    scroll=scrolling(name)
    resume=warm(name,expect_fast)
    process_checks()
    mutation=mutations(name)
    return dict(migration=first,canonical_start=second,history_frames=scroll,warm_launch=resume,ledger_mutation=mutation)

if __name__=="__main__":
    reports={}
    if BASE:
        try:
            reports["baseline"]=case(BASE,"baseline",False)
        except Exception as exc:
            traceback.print_exc()
            reports["baseline_error"]=str(exc)
            print("Baseline could not complete; no speedup claimed from this run.",flush=True)
    reports["candidate"]=case(CANDIDATE,"candidate",True)
    (OUT/"performance_report.json").write_text(json.dumps(reports,indent=2),encoding="utf-8")
    print("PERF_REPORT "+json.dumps(reports),flush=True)
