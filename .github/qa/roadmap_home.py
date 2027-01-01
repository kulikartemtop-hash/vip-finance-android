"""Convenience roadmap: verify the actual consolidated Home in all finishes.

All amounts and preferences are synthetic, on a fresh isolated emulator.
"""
from financial_pulse import *
from home_accounts import account_card, top
from premium_dialogs import reopen_home

# Seed: 84,400 visible capital - 13,990 reserved; 780 already spent;
# next confirmed future income is in 12 days (13 inclusive).
AVAILABLE = (84400 - 13990 + 780) / 13 - 780

def readable_amount(ns, amount):
    observed=" | ".join(values(ns)).replace(chr(160)," ").replace(chr(8239)," ")
    assert cash_text(amount) in observed, (amount, observed)

def hero_check(name, selected=False, expect_quick=True):
    label="Основная карта" if selected else "ОБЩИЙ БАЛАНС"
    seek(label)
    ns=snap(name)
    headline=match(ns,label)[0]
    daily=match(ns,"Доступно сегодня")
    assert len(daily)==1 and center(headline)[1]<center(daily[0])[1], values(ns)
    readable_amount(ns, 68400 if selected else 84400)
    readable_amount(ns, AVAILABLE)
    if expect_quick:
        quick=match(ns,"Расход")
        assert quick and center(daily[0])[1]<center(quick[0])[1],values(ns)
    assert not match(ns,"₽50 000,00"),values(ns)
    if selected: assert match(ns,"Ориентир по всем видимым счетам"),values(ns)
    return ns

def finishes():
    seed_demo()
    hero_check("home_graphite")
    for title,key in THEMES[1:]:
        select_theme(title); reopen_home()
        hero_check("home_"+key)
        seek(title.upper())
    click("Тема")
    for title,key in THEMES:
        select_theme(title); reopen_home()
        hero_check("home_light_"+key)
        seek(title.upper())
        raw=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
        assert raw.find("./string[@name='theme']").text=="light"
    return "Three premium finishes in light and dark; 84,400 visible, exact daily estimate, quick actions just below"

def account_scope():
    tap(account_card("Основная карта"))
    top()
    hero_check("home_selected",selected=True)
    tap(account_card("Основная карта"))
    top(); hero_check("home_all_accounts")
    return "Account tap selects its balance; global estimate still uses all visible accounts and excludes hidden reserve"

def narrow_and_private():
    adb("shell","wm","density",480)
    adb("shell","settings","put","system","font_scale","1.25")
    time.sleep(2); reopen_home()
    hero_check("home_narrow_125",expect_quick=False)
    click("Скрыть или показать баланс")
    ns=snap("home_private")
    observed=" | ".join(values(ns)).replace(chr(160)," ").replace(chr(8239)," ")
    assert "Доступно сегодня" in observed and "Суммы скрыты" in observed and "••••••" in observed,observed
    assert cash_text(84400) not in observed and cash_text(AVAILABLE) not in observed,observed
    click("Скрыть или показать баланс")
    hero_check("home_restored",expect_quick=False)
    adb("shell","wm","density",360)
    adb("shell","settings","put","system","font_scale","1.0")
    time.sleep(2); reopen_home()
    return "360dp, 125% system text scaling, both balances hidden and restored immediately"

def set_layout(keys):
    # Simulate a saved custom order from an existing user's settings on this
    # disposable emulator; no mutation to ledger or real-user state.
    adb("shell","am","force-stop",PKG)
    p=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    old=p.find("./string[@name='home_blocks_v13']")
    if old is not None:p.remove(old)
    ET.SubElement(p,"string",name="home_blocks_v13").text=json.dumps(keys)
    file=OUT/"custom_layout_fixture.xml"
    ET.ElementTree(p).write(file,encoding="utf-8",xml_declaration=True)
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=file.read_bytes(),check=True)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity"); time.sleep(8)

def customized_layout():
    set_layout(["quick_actions","hero","accounts"])
    seek("ОБЩИЙ БАЛАНС")
    ns=snap("custom_order")
    assert center(match(ns,"Расход")[0])[1]<center(match(ns,"ОБЩИЙ БАЛАНС")[0])[1],values(ns)
    readable_amount(ns,AVAILABLE)
    assert not match(ns,"ФИНАНСОВЫЙ ПУЛЬС"),values(ns)
    # Backward-compatible fallback for old/imported layouts without the hero.
    set_layout(["pulse"])
    seek("Доступно сегодня")
    ns=snap("custom_pulse_without_hero")
    assert match(ns,"ФИНАНСОВЫЙ ПУЛЬС") and not match(ns,"ОБЩИЙ БАЛАНС"),values(ns)
    readable_amount(ns,AVAILABLE)
    set_layout(["safe_to_spend"])
    seek("ЛИМИТ НА СЕГОДНЯ")
    ns=snap("custom_legacy_daily")
    readable_amount(ns,AVAILABLE)
    return "Custom order/visibility honored; pulse-only and legacy daily-only layouts keep the estimate"

if __name__=="__main__":
    if test("finishes",finishes):
        test("account_scope",account_scope)
        test("narrow_and_private",narrow_and_private)
        test("customized_layout",customized_layout)
    if len(RESULTS)!=4 or any(x["status"]!="PASS" for x in RESULTS):raise SystemExit(1)
