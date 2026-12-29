from functional import *

def assert_hero_amount(name):
    n=snap(name)
    amount=cash_text(1008)
    matches=[node for node in n if amount in node.get("text","") and center(node)[1]<850]
    assert matches, "Currency amount missing in hero: "+str(values(n))

def select(title,hero):
    click("Настройки")
    seek("ЦВЕТОВОЙ СТИЛЬ")
    click(title)
    seek("Выбрана: "+title)
    click("Закрыть")
    seek(hero)
    assert_hero_amount("ruble_"+title.replace(" ","_"))
    if title!="Titanium Carbon":
        selected_account(title.replace(" ","_"))
    return "Theme and total amount confirmed"

def start():
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,nodes=dump()
    for label in ("Allow","Разрешить"):
        if match(nodes,label):
            click(label)
            break
    seek("ОБЩИЙ БАЛАНС")
    new_account("RubleQA",1008)
    assert_amount("ruble_seed",1008)
    return "One account with fictional balance"

def selected_account(suffix):
    click("RubleQA")
    n=snap("ruble_selected_"+suffix)
    assert "ОБЩИЙ БАЛАНС" not in values(n), "Account was not selected"
    assert_hero_amount("ruble_selected_account_"+suffix)
    click("RubleQA",bottom=True)
    seek("ОБЩИЙ БАЛАНС")
    return "Account selection and deselection confirmed"

def private():
    click("Скрыть баланс")
    seek("••••••")
    _,nodes=dump()
    assert "1 008,00" not in " ".join(values(nodes))
    snap("ruble_hidden")
    click("Скрыть баланс")
    assert_amount("ruble_unhidden",1008)
    return "Privacy mask and restoration verified"

try:
    if test("launch_and_seed",start):
        for title,hero in [("Graphite Gold","GRAPHITE GOLD"),("Royal Sapphire","ROYAL SAPPHIRE"),("Titanium Carbon","TITANIUM CARBON")]:
            test(title,lambda t=title,h=hero:select(t,h))
        test("privacy",private)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
