"""Compare exact 18.6.0 and the candidate on the same disposable emulator.
All records are synthetic; use no real bank/owner data. UI assertion failures are
never swallowed. Frame timings are descriptive (runner load is uncontrolled)."""
from functional import *
from compact_history import navigate_dock
from splash_six import top_is, wait_until
from datetime import datetime, timedelta
from time import monotonic

ROWS = 6000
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
    for k,v in dict(accounts=[dict(name="QAPerfCard",balance=1234567.89,currency="RUB",type="Карта")],
                    transactions=tx).items():
        ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","royal_sapphire"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated",True),("compact_history",True),("auto_backup_enabled",False),("shake_to_hide",False)):
        ET.SubElement(root,"boolean",name=k,value=str(v).lower())
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
                   input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True,timeout=45)

def wait_board(timeout=90,allow_baseline_anr=False):
    end=monotonic()+timeout
    while monotonic()<end:
        _,ns=dump()
        if match(ns,"VIP Finance isn't responding"):
            if not allow_baseline_anr: raise AssertionError("Candidate app ANR: "+str(values(ns)))
            print("Baseline legacy migration ANR observed; wait only to collect independent canonical metrics.",flush=True)
            tap(match(ns,"Wait")[0])
            continue
        # Dismiss normal OS notification prompt or an available release prompt.
        for label in ("Позже","Allow"):
            hits=match(ns,label)
            if hits:
                tap(hits[0]); break
        else:
            if match(ns,"ОБЩИЙ БАЛАНС") and "1 234 567,89" in " ".join(values(ns)).replace("\u00a0"," ").replace("\u202f"," "):
                return ns
        time.sleep(.25)
    raise AssertionError("home did not become ready with exact synthetic balance: "+str(values(ns)))

def clear_logs():
    adb("logcat","-c")
    adb("logcat","-b","events","-c")

def cold(name,allow_baseline_anr=False):
    adb("shell","am","force-stop",PKG)
    clear_logs()
    begin=monotonic()
    raw=adb("shell","am","start","-W","-n",ACT,timeout=45)
    wait_until(lambda:top_is("MainActivity"),45,"Cold splash did not reach MainActivity")
    wait_board(allow_baseline_anr=allow_baseline_anr)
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
    observed_anr=process_checks(allow_baseline_anr)
    return dict(home_with_splash_ms=took,splash_ms=ms,startup_data_ms=int(dm.group(1)) if dm else None,legacy_anr=observed_anr)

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
    else:
        wait_board()
    ready_ms=round((monotonic()-begin)*1000)
    print(f"PERF_WARM {name}: activity={ms}ms ready_UI={ready_ms}ms; splash_replayed={'timeline-start' in splash}",flush=True)
    return dict(ms=ms,ready_ui_ms=ready_ms,splash_replayed="timeline-start" in splash)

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

def process_checks(allow_baseline_anr=False):
    crashes=adb("logcat","-d","-b","crash")
    anr=adb("logcat","-d","-b","events","-s","am_anr:I","*:S")
    assert PKG not in crashes,crashes[-4000:]
    if PKG in anr:
        if not allow_baseline_anr: raise AssertionError(anr[-4000:])
        print("BASELINE only migration ANR (not a passing startup): "+anr[-4000:],flush=True)
        return True
    return False

def case(apk,name,expect_fast):
    seed(apk,name)
    if expect_fast:
        first=cold(name+"_migration")
    else:
        try:
            first=cold(name+"_migration",allow_baseline_anr=True)
        except Exception as exc:
            traceback.print_exc()
            first={"error":str(exc)}
            print("Baseline migration incomplete; still attempt independent canonical start.",flush=True)
    second=cold(name+"_canonical")
    scroll=scrolling(name)
    resume=warm(name,expect_fast)
    process_checks()
    return dict(migration=first,canonical_start=second,history_frames=scroll,warm_launch=resume)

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
