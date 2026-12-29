from functional import *
from time import monotonic
ACT=PKG+"/.SplashActivity"

def logs():
    return adb("logcat","-d","-s","VIP_SPLASH:D","*:S")
def top_is(name):
    output=adb("shell","dumpsys","activity","activities")
    return any(PKG+"/."+name in line for line in output.splitlines() if "topResumedActivity" in line or "mResumedActivity" in line)
def wait_until(fn,seconds,description):
    end=monotonic()+seconds
    while monotonic()<end:
        result=fn()
        if result:return result
        time.sleep(.3)
    raise AssertionError(description)
def time_start():
    wait_until(lambda:"timeline-start durationMs=15000" in logs(),40,"No first-drawn timeline start")
    assert top_is("SplashActivity"), "Splash was not the current Activity after start"
    return monotonic()
def finish():
    def elapsed():
        m=re.search(r"timeline-finish elapsedMs=(\d+)",logs())
        return int(m.group(1)) if m else None
    ms=wait_until(elapsed,35,"Timed splash never completed")
    assert 15000<=ms<=18000, f"Timed splash duration {ms} ms out of range"
    wait_until(lambda:top_is("MainActivity"),15,"Did not return to app")
    return ms
def screen(name):
    (OUT/f"{name}.png").write_bytes(adb("exec-out","screencap","-p",binary=True))
def timed(scale, capture=False):
    adb("shell","settings","put","global","animator_duration_scale",str(scale))
    adb("shell","am","force-stop",PKG)
    adb("logcat","-c")
    recording=None
    if capture:
        recording=subprocess.Popen(["adb","shell","screenrecord","--size","720x1600","--bit-rate","5000000","--time-limit","25","/sdcard/splash15.mp4"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        time.sleep(.6)
    try:
        adb("shell","am","start","-W","-n",ACT,timeout=45)
        start=time_start()
        time.sleep(max(0,5-(monotonic()-start)))
        assert top_is("SplashActivity"), "Splash disappeared before midpoint"
        screen(f"scale_{scale}_5s")
        time.sleep(max(0,10-(monotonic()-start)))
        assert top_is("SplashActivity"), "Splash disappeared before 10s"
        screen(f"scale_{scale}_10s")
        ms=finish()
        (OUT/f"scale_{scale}_timeline.txt").write_text(logs(),encoding="utf-8")
        print(f"TIMED scale={scale}: {ms} ms",flush=True)
        return f"Android animator scale {scale}; actual first-draw timeline {ms} ms; visible at 5 and 10 seconds"
    finally:
        if recording:
            try: recording.wait(timeout=35)
            except subprocess.TimeoutExpired: recording.terminate()
            adb("pull","/sdcard/splash15.mp4",OUT/"splash15.mp4",check=False)
def skip():
    adb("shell","am","force-stop",PKG)
    adb("logcat","-c")
    adb("shell","am","start","-W","-n",ACT)
    time_start()
    start=monotonic()
    adb("shell","input","tap","540","1100")
    wait_until(lambda:top_is("MainActivity"),9,"Skip did not open app")
    elapsed=monotonic()-start
    assert elapsed<9,elapsed
    assert "timeline-finish" not in logs(),"Splash completed naturally instead of being skipped"
    return f"Manual tap skipped within {elapsed:.2f}s"
def replay():
    adb("logcat","-c")
    click("Меню",bottom=True)
    for _ in range(13):
        _,nodes=dump()
        found=match(nodes,"Повторить анимацию запуска")
        if found:
            tap(found[0]);break
        adb("shell","input","swipe",540,1400,540,650,450)
        time.sleep(.5)
    else:
        raise AssertionError("Replay menu card not found")
    time_start()
    screen("replay_initial")
    ms=finish()
    return f"Menu replay actually displayed and returned after {ms} ms"
try:
    test("scale_zero",lambda:timed(0,True))
    test("scale_half",lambda:timed(.5))
    test("scale_normal",lambda:timed(1))
    test("manual_skip",skip)
    test("menu_replay",replay)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
