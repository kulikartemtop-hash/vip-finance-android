"""Visual checks on a disposable Android emulator using synthetic data only."""
from financial_pulse import *
from home_accounts import account_card
from premium_dialogs import reopen_home

def showcase():
    seed_demo()
    for title,key in THEMES:
        if key != "graphite_gold":
            select_theme(title)
            # The wallet can still be scrolled off the top. Check persisted style on a cold launch.
            reopen_home()
        seek(title.upper())
        assert_amount("home_"+key, 84400)
        account_card("Основная карта")
        snap("wallet_"+key)
        if key == "graphite_gold":
            adb("shell","settings","put","system","accelerometer_rotation",0)
            for x,position in [(-4,"left"),(4,"right"),(0,"level")]:
                print("Emulated tilt",position,adb("emu","sensor","set","acceleration",f"{x}:8.8:1.9",check=False),flush=True)
                time.sleep(2)
                if x:
                    (OUT/("tilt_"+position+".png")).write_bytes(adb("exec-out","screencap","-p",binary=True))
    # Brightness is independent of finish. Verify both visible title and stored value.
    reopen_home()
    click("Тема")
    for title,key in THEMES:
        select_theme(title)
        seek(title.upper())
        assert_amount("light_"+key,84400)
        raw=adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml")
        assert ET.fromstring(raw).find("./string[@name='theme']").text == "light"
    # Readability and privacy with larger system fonts on a 360dp phone.
    adb("shell","wm","density",480)
    adb("shell","settings","put","system","font_scale","1.25")
    time.sleep(3)
    reopen_home()
    seek("ОБЩИЙ БАЛАНС")
    assert_amount("narrow_large_text",84400)
    click("Скрыть или показать баланс")
    seek("Суммы скрыты",scroll=True)
    reopen_home()
    hidden=" | ".join(values(snap("narrow_hidden"))).replace(chr(160)," ").replace(chr(8239)," ")
    assert "••••••" in hidden and "84 400" not in hidden,hidden
    return "All finishes, synthetic card and cash, precise balance, 360dp/125% and privacy"

if __name__ == "__main__" and not test("premium_design",showcase):
    raise SystemExit(1)
