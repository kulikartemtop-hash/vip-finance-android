"""Real-app chart picker QA; isolated synthetic emulator data only."""
from financial_pulse import *

CHARTS = [
    ("Линия", "График чистого денежного потока", "line"),
    ("Полосы", "Полосовой график доходов и расходов", "bars"),
    ("Круг", "Круговой индикатор доходов и расходов", "ring"),
]

def seed_chart_demo():
    # This script must run on an isolated QA emulator, never on a person's phone.
    adb("shell", "pm", "clear", PKG, check=False)
    return seed_demo()

def chart_frame(label, description=None):
    for _ in range(12):
        _, ns = dump()
        targets = match(ns, label)
        header = match(ns, "Движение денег")
        chart = match(ns, description) if description else []
        if targets and header and (not description or chart):
            # Entire chart should be visible (above the bottom navigation).
            if not description or (
                match(ns, "Итого:") and
                bounds(header[0])[1] > 100 and bounds(match(ns, "Итого:")[0])[3] < 1700
            ):
                return ns
        if header and bounds(header[0])[1] < 100:
            adb("shell", "input", "swipe", 540, 450, 540, 700, 300)
        elif targets and center(targets[0])[1] < 170 and not chart:
            adb("shell", "input", "swipe", 540, 450, 540, 700, 300)
        else:
            adb("shell", "input", "swipe", 540, 1450, 540, 1130, 300)
        time.sleep(.6)
    raise AssertionError(f"Chart {label} unavailable: {values(ns)}")

def switch(label, desc, key):
    ns = chart_frame(label)
    tap(match(ns, label)[0])
    time.sleep(.8)
    ns = chart_frame(label, desc)
    # Actual rendered chart semantics plus the stored setting, not just a selected button.
    raw = adb("shell", "run-as", PKG, "cat", "shared_prefs/vip_finance.xml")
    selected = ET.fromstring(raw).find("./string[@name='home_chart_mode']")
    assert selected is not None and selected.text == key, raw
    assert match(ns, desc), values(ns)
    for other, other_desc, _ in CHARTS:
        if other != label:
            assert not match(ns, other_desc), values(ns)
    snap("chart_" + key)
    return f"{label}: actual chart displayed and independently stored"

def theme_and_restart():
    # Last chosen chart is ring. It must remain ring on either theme and after process restart.
    click("Настройки")
    seek("ЦВЕТОВОЙ СТИЛЬ", scroll=True)
    click("Royal Sapphire", scroll=True)
    seek("Выбрана: Royal Sapphire")
    click("Закрыть")
    ns = chart_frame("Круг", CHARTS[-1][1])
    assert match(ns, CHARTS[-1][1]), values(ns)
    snap("chart_ring_sapphire")
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-W", "-n", PKG + "/.SplashActivity")
    time.sleep(8)
    ns = chart_frame("Круг", CHARTS[-1][1])
    assert match(ns, CHARTS[-1][1]), values(ns)
    snap("chart_ring_restarted")
    return "Ring persisted through independent Royal Sapphire theme change and restart"

def privacy_chart():
    click("Скрыть баланс")
    ns = chart_frame("Круг")
    # The graph may be absent, but the selector still exists.
    assert match(ns, "Суммы скрыты"), values(ns)
    assert all(not match(ns, desc) for _, desc, _ in CHARTS), values(ns)
    snap("chart_private")
    click("Скрыть баланс")
    chart_frame("Круг", CHARTS[-1][1])
    return "Privacy hides all money charts immediately; selected mode restored"

if __name__ == "__main__":
    try:
        if test("chart_seed", seed_chart_demo):
            for label, desc, key in CHARTS:
                test("chart_" + key, lambda l=label, d=desc, k=key: switch(l,d,k))
            test("chart_theme_restart", theme_and_restart)
            test("chart_privacy", privacy_chart)
    finally:
        (OUT / "chart_results.json").write_text(json.dumps(RESULTS, ensure_ascii=False, indent=2))
        print("CHART_RESULTS " + json.dumps(RESULTS, ensure_ascii=False), flush=True)
        if len(RESULTS) != 6 or any(x["status"] != "PASS" for x in RESULTS):
            raise SystemExit(1)
