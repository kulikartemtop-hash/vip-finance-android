from functional import *
from splash_six import timed, skip, replay

THEMES=[("Graphite Gold","GRAPHITE GOLD"),("Royal Sapphire","ROYAL SAPPHIRE"),("Titanium Carbon","TITANIUM CARBON")]

def open_settings():
    _,nodes=dump()
    if not match(nodes,"ЦВЕТОВОЙ СТИЛЬ"): click("Настройки")
    seek("ЦВЕТОВОЙ СТИЛЬ")
    for title,_ in THEMES: seek(title)
    _,nodes=dump()
    observed=" | ".join(values(nodes))
    for old in ("Чёрное золото","Изумруд","Королевский","Розовое золото","Midnight"):
        assert old not in observed, f"Legacy theme still visible: {old}"
def close_settings():
    click("Закрыть")
    seek("ОБЩИЙ БАЛАНС")
def choose(title,hero):
    open_settings()
    click(title)
    seek("Выбрана: "+title)
    snap("theme_settings_"+title.replace(" ","_"))
    close_settings()
    seek(hero)
    assert_amount("home_"+title.replace(" ","_"),1680)
    return "Three choices available; chosen theme active, capital unchanged"
def fresh():
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,nodes=dump()
    for label in ("Allow","Разрешить"):
        if match(nodes,label):
            click(label)
            break
    seek("ОБЩИЙ БАЛАНС")
    return "App launches"
def seed():
    new_account("QAA",1000)
    new_account("QAB",500)
    new_transaction("Доход",300,"QAIncome")
    new_transaction("Расход",120,"QAExpense")
    assert_amount("seed_balance",1680)
    seek("Движение денег")
    _,nodes=dump()
    observed=" | ".join(values(nodes))
    assert "300,00" in observed and "120,00" in observed,observed
    return "Two accounts, income 300, expense 120; total 1680 with monthly amounts"
def privacy():
    click("Скрыть баланс")
    seek("Суммы скрыты")
    _,nodes=dump()
    assert "1 680,00" not in " ".join(values(nodes))
    snap("private_hidden")
    click("Скрыть баланс")
    assert_amount("private_restored",1680)
    return "Privacy hides amounts and monthly chart; restore works"
def persist():
    fresh()
    seek("TITANIUM CARBON")
    assert_amount("carbon_after_restart",1680)
    click("Операции",bottom=True)
    seek("QAIncome",scroll=True)
    seek("QAExpense",scroll=True)
    snap("operations_carbon")
    click("Главная",bottom=True)
    seek("TITANIUM CARBON")
    return "Selected theme and both transaction records persisted after restart"
def other_pages():
    _,nodes=dump()
    dock=[n for n in nodes if n.get("content-desc")=="Бюджеты" and bounds(n)[2]>bounds(n)[0]]
    assert dock, "Budget navigation icon missing"
    tap(dock[-1])
    seek("+ Бюджет")
    seek("AI-помощник бюджета")
    snap("budgets_carbon")
    click("Меню",bottom=True)
    click("Аналитика",scroll=True)
    seek("ПЕРИОД АНАЛИЗА")
    snap("analytics_carbon")
    click("Главная",bottom=True)
    assert_amount("navigation_return",1680)
    return "Budget dock and analytics in menu still accessible"

try:
    if test("launch",fresh) and test("seed_accounts_income_expense",seed):
        ok=True
        for title,hero in THEMES:
            ok=test(title,lambda t=title,h=hero: choose(t,h)) and ok
        if ok:
            test("hide_balances",privacy)
            test("theme_and_data_persistence",persist)
            test("budget_and_analytics_navigation",other_pages)
    test("scale_zero",lambda:timed(0))
    test("scale_normal",lambda:timed(1))
    test("manual_skip",skip)
    test("menu_replay",replay)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
