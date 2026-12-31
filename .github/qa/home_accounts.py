"""Stage 6: real home account touch and safe management."""
from functional import *
from subscription_stages import seed,visible

def top():
    for _ in range(7): adb("shell","input","swipe",540,600,540,1450,300)
    time.sleep(.5)

def account_card(name):
    # Card accessible semantic name, not the identically named hero text.
    label="Счёт "+name
    for _ in range(15):
        _,nodes=dump()
        found=[n for n in match(nodes,label) if n.get("content-desc")==label]
        if found:
            n=found[0]; b=bounds(n)
            print("ACCOUNT_CARD",label,b,flush=True)
            if 350<center(n)[1]<1450 and b[3]-b[1]>200:
                return n
            if center(n)[1]<350: adb("shell","input","swipe",540,700,540,1050,350)
            else: adb("shell","input","swipe",540,1550,540,980,450)
        else:
            adb("shell","input","swipe",540,1550,540,980,450)
        time.sleep(.6)
    raise RuntimeError(f"Full unobstructed {label} unavailable: {values(nodes)}")

def hold(name):
    x,y=center(account_card(name))
    adb("shell","input","swipe",x,y,x,y,2300,timeout=10)
    seek("Управление счётом")
    return snap("account_context_"+name)

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return json.loads(root.find("string[@name='accounts']").text),json.loads(root.find("string[@name='subscriptions']").text)

def gestures():
    tap(account_card("QACard"))
    top()
    ns=snap("home_account_short_tap")
    assert "QACard" in values(ns) and "ОБЩИЙ БАЛАНС" not in values(ns) and "Управление счётом" not in values(ns),values(ns)
    tap(account_card("QACard"))
    top();seek("ОБЩИЙ БАЛАНС")
    # A linked subscription is a persisted reference, even if there are no transactions.
    ns=hold("QACard")
    obs=" | ".join(values(ns))
    assert "Есть связанные" in obs and "Изменить" in obs and "Удалить" in obs,obs
    remove=seek("Удалить")
    tap(remove)
    seek("Управление счётом")
    _,nodes=dump()
    assert not match(nodes,"Удалить «QACard»?"),values(nodes)
    a,s=prefs(); assert len(a)==2 and len(s)==2,(a,s)
    click("Закрыть",bottom=True)
    top();seek("ОБЩИЙ БАЛАНС")
    return "Short touch selects/deselects; two-second actual hold opens management without selection; linked account delete blocked"

def edit_and_delete():
    hold("QASecond")
    click("Изменить")
    seek("Настроить счёт")
    edt("Название",0,"QARenamed")
    save()
    account_card("QARenamed")
    a,s=prefs()
    assert [x["name"] for x in a]==["QACard","QARenamed"],a
    assert len(s)==2 and all(x["accountName"]=="QACard" for x in s),s
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    account_card("QARenamed")
    hold("QARenamed")
    click("Удалить")
    seek("Удалить «QARenamed»?")
    snap("home_account_delete_confirmation")
    click("Отмена",bottom=True)
    account_card("QARenamed")
    a,s=prefs();assert len(a)==2,a
    hold("QARenamed")
    click("Удалить")
    seek("Удалить «QARenamed»?")
    click("Удалить",bottom=True)
    a,s=prefs()
    assert [x["name"] for x in a]==["QACard"],a
    assert len(s)==2 and all(x["accountName"]=="QACard" for x in s),s
    top();assert_amount("account_final_balance",1000)
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    a,s=prefs();assert [x["name"] for x in a]==["QACard"],a
    assert_amount("account_restart_balance",1000)
    return "Existing account renamed, persisted; deleting empty unlinked account requires confirmation, cancel preserves it; confirmed deletion persists, linked subscriptions and total retained"

if __name__=="__main__":
    try:
        if test("accounts_seed",seed):
            if test("home_account_gestures",gestures): test("home_account_edit_delete",edit_and_delete)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        if len(RESULTS)!=3 or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
