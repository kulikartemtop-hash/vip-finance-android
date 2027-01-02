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
    wait_until(lambda:"timeline-start durationMs=6000" in logs(),40,"No first-drawn timeline start")
    assert top_is("SplashActivity"), "Splash was not the current Activity after start"
    return monotonic()
def finish():
    def elapsed():
        m=re.search(r"timeline-finish elapsedMs=(\d+)",logs())
        return int(m.group(1)) if m else None
    ms=wait_until(elapsed,35,"Timed splash never completed")
    assert 6000<=ms<=8500, f"Timed splash duration {ms} ms out of range"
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
        recording=subprocess.Popen(["adb","shell","screenrecord","--size","720x1600","--bit-rate","5000000","--time-limit","25","/sdcard/splash6.mp4"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        time.sleep(.6)
    try:
        adb("shell","am","start","-W","-n",ACT,timeout=45)
        start=time_start()
        time.sleep(max(0,2-(monotonic()-start)))
        assert top_is("SplashActivity"), "Splash disappeared before midpoint"
        screen(f"scale_{scale}_2s")
        time.sleep(max(0,4-(monotonic()-start)))
        assert top_is("SplashActivity"), "Splash disappeared before 4s"
        screen(f"scale_{scale}_4s")
        ms=finish()
        (OUT/f"scale_{scale}_timeline.txt").write_text(logs(),encoding="utf-8")
        print(f"TIMED scale={scale}: {ms} ms",flush=True)
        return f"Android animator scale {scale}; actual first-draw timeline {ms} ms; visible at 2 and 4 seconds"
    finally:
        if recording:
            try: recording.wait(timeout=35)
            except subprocess.TimeoutExpired: recording.terminate()
            adb("pull","/sdcard/splash6.mp4",OUT/"splash6.mp4",check=False)
def skip():
    adb("shell","am","force-stop",PKG)
    adb("logcat","-c")
    adb("shell","am","start","-W","-n",ACT)
    time_start()
    start=monotonic()
    adb("shell","input","tap","540","1100")
    wait_until(lambda:top_is("MainActivity"),5,"Skip did not open app")
    elapsed=monotonic()-start
    assert elapsed<5,elapsed
    assert "timeline-finish" not in logs(),"Splash completed naturally instead of being skipped"
    return f"Manual tap skipped within {elapsed:.2f}s"
def replay():
    # The replay action is far down the menu. A clipped label can overlap
    # the floating dock, so use the verified current menu viewport.
    adb("logcat","-c")
    for attempt in range(3):
        click_menu_tile("Повторить анимацию запуска")
        try:
            wait_until(lambda:"timeline-start durationMs=6000" in logs(),8,"Replay click did not start splash")
            break
        except AssertionError:
            snap("replay_click_retry_"+str(attempt))
    else:
        raise AssertionError("Replay action never opened the first-drawn timeline")
    time_start()
    screen("replay_initial")
    ms=finish()
    return f"Menu replay actually displayed and returned after {ms} ms"
