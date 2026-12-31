"""Exercise the actual non-bank dialogs on a fresh isolated Android emulator."""
from financial_pulse import *

def slow_find(label):
    for direction in (1,-1):
        for _ in range(18):
            _,ns=dump()
            hits=match(ns,label)
            if hits and 180 < center(hits[0])[1] < 1680:
                return hits[0]
            adb("shell","input","swipe",540,1350 if direction==1 else 760,540,1050 if direction==1 else 1060,500)
            time.sleep(.35)
    raise AssertionError(f"Missing {label}: {values(ns)}")

def setup():
    return seed_demo()

def reopen_home():
    # Isolate each scenario even after a prior failed modal assertion.
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,ns=dump()
    for label in ("Allow","Позже"):
        if match(ns,label): click(label)
    seek("ОБЩИЙ БАЛАНС")

def date_picker():
    reopen_home()
    sheet("Цель")
    seek("Новая цель")
    tap(slow_find("Выбрать точную дату"))
    seek("КАЛЕНДАРЬ")
    ns=snap("premium_date_picker")
    assert match(ns,"Выбрать") and match(ns,"Отмена"), values(ns)
    # Select a day in the displayed month and confirm. Text nodes may merge into content descriptions.
    day=[n for n in ns if n.get("text")=="15" and bounds(n)[3]>bounds(n)[1]]
    if not day:
        day=[n for n in ns if re.search(r"(^|\D)15(\D|$)", " ".join((n.get("text",""),n.get("content-desc","")))) and bounds(n)[3]>bounds(n)[1] and bounds(n)[2]>bounds(n)[0]]
    assert day,values(ns)
    tap(day[0])
    click("Выбрать",bottom=True)
    seek("Дата:",scroll=True)
    snap("premium_date_confirmed")
    click("Отмена",bottom=True)
    home()
    assert_amount("premium_date_unchanged",84400)
    return "Date picker uses selected finish; selection confirmed then goal dismissed without ledger change"

def settings_choice():
    reopen_home()
    click("Настройки")
    tap(slow_find("RUB (Россия)"))
    seek("ДОСТУПНЫЕ ВАРИАНТЫ")
    seek("Валюта учёта")
    snap("premium_currency_picker")
    click("Отмена",bottom=True)
    seek("VIP STUDIO")
    click("Закрыть")
    home()
    assert_amount("premium_choice_unchanged",84400)
    return "Currency picker is themed, cancels without changing account currency or capital"

def update_dialog():
    reopen_home()
    click_menu_tile("Обновление приложения")
    seek("VIP UPDATE")
    for _ in range(12):
        _,ns=dump()
        if any(match(ns,s) for s in ("Установлена актуальная версия","Не удалось обновить","Доступна новая версия")):
            break
        time.sleep(2)
    snap("premium_update_dialog")
    assert match(ns,"VIP UPDATE"),values(ns)
    if match(ns,"Отлично"): click("Отлично")
    elif match(ns,"Закрыть"): click("Закрыть")
    elif match(ns,"Позже"): click("Позже")
    else: raise AssertionError(values(ns))
    home()
    return "Updater modal uses premium shell and dismisses; no download initiated"

if __name__=="__main__":
    if test("seed",setup):
        test("calendar",date_picker)
        test("settings_choice",settings_choice)
        test("update_dialog",update_dialog)
    (OUT/"dialog_results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("DIALOG_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if len(RESULTS)!=4 or any(x["status"]!="PASS" for x in RESULTS):
        raise SystemExit(1)
