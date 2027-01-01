"""Actual Android budget-status threshold checks with disposable synthetic data only."""
from financial_pulse import *
from premium_dialogs import reopen_home
from home_accounts import account_card,top
import struct
from datetime import datetime

APK="app/build/outputs/apk/debug/app-debug.apk"
CASES=[
    ("QANormal","QACatNormal",749, "74,9%","В норме","NORMAL"),
    ("QACaution","QACatCaution",750, "75%","Приближается к лимиту","CAUTION"),
    ("QAUrgent","QACatUrgent",900, "90%","Почти исчерпан","URGENT"),
    ("QAExhausted","QACatExhausted",1000, "100%","Лимит исчерпан","EXHAUSTED"),
    ("QAExceeded","QACatExceeded",1250, "125%","Лимит превышен","EXCEEDED")
]
COLORS={
    "dark":{"NORMAL":(0x70,0xdd,0xc2),"CAUTION":(0xff,0xd2,0x7b),"URGENT":(0xff,0xab,0x73),"EXHAUSTED":(0xff,0x9d,0xa9),"EXCEEDED":(0xff,0x9d,0xa9)},
    "light":{"NORMAL":(0x08,0x74,0x5a),"CAUTION":(0x85,0x50,0x00),"URGENT":(0xa3,0x3f,0x0a),"EXHAUSTED":(0xa5,0x27,0x3d),"EXCEEDED":(0xa5,0x27,0x3d)}
}

def fixture(invalid=False):
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    now=int(time.time()*1000)
    accounts=[dict(name="QACard",balance=10000,currency="RUB",type="Карта"),dict(name="QAReserve",balance=500,currency="RUB",hidden=True)]
    tx=[dict(id=i+1,title=name+" purchase",amount=amt,income=False,accountName="QACard",category=cat,timestamp=now-1000,currency="RUB",operationType="expense",balanceApplied=True)
        for i,(name,cat,amt,_,_,_) in enumerate(CASES)]
    tx.extend([
       dict(tx[0],id=90,operationType="transfer",amount=999),
       dict(tx[0],id=91,amount=888,timestamp=now+86400000,balanceApplied=False),
       dict(tx[0],id=92,amount=777,income=True,operationType="income"),
       dict(tx[0],id=93,amount=666,accountName="QAReserve")])
    budgets=[dict(id=i+10,name=name,category=cat,accountName="QACard",limit=1000,currency="RUB",period="Месяц",matchingMode="category")
        for i,(name,cat,_,_,_,_) in enumerate(CASES)]
    budgets.append(dict(budgets[0],id=30,name="QAOverlap"))
    if invalid: budgets.append(dict(budgets[0],id=31,name="QAInvalid",category="QACatUnused",limit=0))
    root=ET.Element("map")
    for key,val in dict(accounts=accounts,transactions=tx,budgets=budgets).items():
        ET.SubElement(root,"string",name=key).text=json.dumps(val,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):
        ET.SubElement(root,"string",name=k).text=v
    ET.SubElement(root,"boolean",name="v12_unified_gold_migrated",value="true")
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    for _ in range(5):
        _,ns=dump()
        if match(ns,"Allow"): click("Allow");continue
        if match(ns,"Позже"): click("Позже");continue
        if match(ns,"ОБЩИЙ БАЛАНС"):break
    seek("ОБЩИЙ БАЛАНС")
    assert_amount("budget_fixture_balance",10000)

def exact_nodes(ns,label):
    return [n for n in match(ns,label) if label in (n.get("text"),n.get("content-desc"))]

def dock_top(ns):
    h=max(bounds(n)[3] for n in ns)
    candidates=[]
    for n in ns:
        if bounds(n)[1]<h/2:continue
        labels={x.get("text") for x in n.iter("node")}
        if {"Главная","Меню"} <= labels:candidates.append(bounds(n)[1])
    assert candidates,"Floating dock not found"
    return min(candidates)

def safe(n,ns):
    b=bounds(n)
    return b[1]>220 and b[3]<dock_top(ns)-5 and b[3]>b[1]

def scroll(direction,margin=False):
    if not margin:
        adb("shell","input","swipe",540,1430 if direction>0 else 700,540,1100 if direction>0 else 1030,420)
        time.sleep(.45)
        return True
    # Home has a horizontally interactive wallet and graphs. A central
    # swipe can be consumed by those children. Use the actual vertical
    # LazyColumn's padded edge, outside the chart/canvas, and verify movement.
    _,before=dump()
    columns=[n for n in before if n.get("scrollable")=="true" and
             bounds(n)[3]-bounds(n)[1] > .8*(bounds(n)[2]-bounds(n)[0]) and
             bounds(n)[2]>bounds(n)[0]]
    assert columns,("Home vertical scroll container missing",values(before))
    node=max(columns,key=lambda n:(bounds(n)[2]-bounds(n)[0])*(bounds(n)[3]-bounds(n)[1]))
    x0,y0,x1,y1=bounds(node)
    limit=min(y1,dock_top(before))
    inset=min(26,max(12,(x1-x0)//40))
    ylow=int(y0+.38*(limit-y0))
    yhigh=int(y0+.68*(limit-y0))
    def signature(nodes):
        return sorted(((n.get("text") or n.get("content-desc"),tuple(bounds(n))) for n in nodes
            if (n.get("text") or n.get("content-desc")) and
            y0<bounds(n)[1] and bounds(n)[3]<limit and bounds(n)[2]>x0 and bounds(n)[0]<x1))
    original=signature(before)
    for x in (x1-inset,x0+inset):
        adb("shell","input","swipe",x,yhigh if direction>0 else ylow,x,ylow if direction>0 else yhigh,480)
        time.sleep(.55)
        _,after=dump()
        moved=signature(after)!=original
        print("HOME_SCROLL",direction,"x",x,"viewport_moved",moved,flush=True)
        if moved:return True
    # At the actual end/start the view does not move; allow caller to reverse.
    return False

def home_top_margin():
    for _ in range(18):
        _,ns=dump()
        heading=exact_nodes(ns,"ОБЩИЙ БАЛАНС")
        if heading and safe(heading[0],ns):return
        if not scroll(-1,margin=True):break
    _,ns=dump()
    assert any(safe(n,ns) for n in exact_nodes(ns,"ОБЩИЙ БАЛАНС")),("Could not return to Home total via list edge",values(ns))

def frame_card(name, desc, status, percent=None, spent=None, remaining=None, home_card=False):
    """Locate title, badge, accessibility progress and amounts in the same fully visible card."""
    for direction in (1,-1):
        for _ in range(24):
            _,ns=dump()
            names=exact_nodes(ns,name)
            if names:
                title=names[0]; y=center(title)[1]
                period=480
                bars=[n for n in ns if (n.get("content-desc") or "").startswith(desc)
                      and y<center(n)[1]<y+period]
                if bars:
                    bar=bars[0]; by=center(bar)[1]
                    badges=[n for n in exact_nodes(ns,status) if y<=center(n)[1]<by]
                    labels=[n for n in exact_nodes(ns,percent) if y-70<=center(n)[1]<=by] if percent is not None else [title]
                    def amount_nodes(value):
                        if value is None:return [title]
                        choices=match(ns,value) if home_card else exact_nodes(ns,value)
                        return [n for n in choices if by<center(n)[1]<by+250]
                    spend_nodes=amount_nodes(spent); remaining_nodes=amount_nodes(remaining)
                    row=[title,bar]+badges[:1]+labels[:1]+spend_nodes[:1]+remaining_nodes[:1]
                    if badges and labels and spend_nodes and remaining_nodes and all(safe(n,ns) for n in row):
                        time.sleep(.8)
                        return bar
                moved=scroll(-1 if bounds(title)[1]<=220 else 1,margin=home_card)
            else:
                moved=scroll(direction,margin=home_card)
            if home_card and not moved:break
    raise AssertionError(f"Budget card not fully visible ({name}, {desc}, {status}, {percent}, {spent}, {remaining}): {values(ns)}")

def bar_color(node, rgb):
    # Raw Android screenshot avoids JPEG compression and external image packages.
    raw=adb("exec-out","screencap",binary=True,timeout=20)
    width,height,fmt=struct.unpack_from("<III",raw)
    assert fmt in (1,2,5),(width,height,fmt)
    header=len(raw)-width*height*4
    assert header in (12,16,20),(width,height,fmt,header)
    x0,y0,x1,y1=bounds(node)
    assert 0<=x0<x1<=width and 0<=y0<y1<=height,(bounds(node),width,height)
    pts=[]
    # These states fill >=74.9%; sample well before the threshold markers.
    for fx in (.18,.22,.26,.30):
        x=int(x0+(x1-x0)*fx)
        for fy in (.4,.5,.6):
            y=int(y0+(y1-y0)*fy)
            i=header+(y*width+x)*4
            px=tuple(raw[i:i+3])
            if fmt==5: px=(px[2],px[1],px[0])
            pts.append(px)
    close=sum(1 for px in pts if max(abs(x-y) for x,y in zip(px,rgb))<=8)
    assert close>=8,(rgb,pts,bounds(node),fmt)
    print("BUDGET_BAR_COLOR",rgb,"samples",pts,flush=True)

def go_budgets():
    home()
    click("Бюджеты",bottom=True)
    seek("КОНТРОЛЬ ЛИМИТОВ")

def visible_text(ns):
    return " | ".join(values(ns)).replace(chr(160)," ").replace(chr(8239)," ")

def summary_check(theme,key):
    ns=snap("budget_summary_"+theme+"_"+key)
    observed=visible_text(ns)
    for token in ("₽6 000,00","₽5 398,00","₽602,00","89,9% использовано","Приближается к лимиту",
                  "превышено 1","исчерпано 1","почти исчерпано 1","внимание 1","Расходы без повторов: ₽4 649,00"):
        assert token in observed,(token,observed)
    bars=[n for n in match(ns,"Прогресс бюджета: 89,9%, Приближается к лимиту") if safe(n,ns)]
    assert bars,observed
    bar_color(bars[0],COLORS[theme]["CAUTION"])

def check_styles(mode):
    fixture()
    if mode=="light":
        click("Тема")
    for title,key in THEMES:
        select_theme(title); reopen_home()
        raw=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
        assert raw.find("./string[@name='theme']").text==mode
        assert raw.find("./string[@name='style']").text==key
        go_budgets()
        summary_check(mode,key)
        for name,_,amt,percent,status,level in CASES:
            bar=frame_card(name,"Прогресс бюджета: "+percent+", "+status,status,percent,cash_text(amt),cash_text(abs(1000-amt)))
            bar_color(bar,COLORS[mode][level])
            snap("budget_"+mode+"_"+key+"_"+level.lower())
        home();assert_amount("budget_balance_"+mode+"_"+key,10000)
    return "Five exact consumption states and aggregate overlap totals; matching pixel colors in all three "+mode+" finishes"

def find_label_frame(label,margin=False):
    for direction in (1,-1):
        for _ in range(24):
            _,ns=dump(); n=match(ns,label)
            if n and safe(n[0],ns):return ns
            if margin:
                step=(-1 if bounds(n[0])[1]<220 else 1) if n else direction
                if not scroll(step,margin=True):break
            elif n and bounds(n[0])[1]<220:scroll(-1)
            else:scroll(direction)
    raise AssertionError(f"Missing visible {label}: {values(ns)}")

def privacy_invalid():
    fixture(invalid=True)
    go_budgets()
    ns=snap("budget_invalid_summary")
    obs=visible_text(ns)
    assert "Есть некорректные лимиты" in obs and "Общий процент и остаток недоступны" in obs and "89,9% использовано" not in obs,obs
    bar=frame_card("QAInvalid","Лимит не задан или некорректен","Лимит не задан или некорректен","—",cash_text(0),"—")
    bar_color(bar,(0x1c,0x1b,0x27))
    ns=snap("budget_invalid_card")
    assert "Лимит не задан или некорректен" in visible_text(ns)
    # Privacy must hide amounts, status, percentage, and even the bar fill.
    home();go_budgets()
    click("Скрыть баланс")
    ns=snap("budget_private_summary")
    obs=visible_text(ns)
    assert "Прогресс скрыт" in obs and "••••••" in obs,obs
    assert "₽" not in obs and "89,9%" not in obs and "превышено" not in obs and "Некорректные лимиты" not in obs,obs
    bar=frame_card("QANormal","Прогресс бюджета скрыт","Прогресс скрыт","••••••")
    bar_color(bar,(0x1c,0x1b,0x27))
    ns=snap("budget_private_card")
    obs=visible_text(ns)
    assert "74,9%" not in obs and "₽" not in obs and "В норме" not in obs and "Учтено операций" not in obs,obs
    ns=find_label_frame("Суммы и прогноз скрыты")
    assert "₽" not in visible_text(ns) and "Суммы и прогноз скрыты" in visible_text(ns),visible_text(ns)
    snap("budget_private_ai")
    click("Скрыть баланс")
    # Repeat actual hide/reveal on a live scrolled budget card; no restart can
    # conceal a composition failure, and both rendered color and semantics must restore.
    home();go_budgets()
    bar=frame_card("QANormal","Прогресс бюджета: 74,9%, В норме","В норме","74,9%",cash_text(749),cash_text(251))
    bar_color(bar,COLORS["dark"]["NORMAL"])
    click("Скрыть баланс")
    _,kept=dump()
    assert exact_nodes(kept,"QANormal"),("Budget scroll position lost",values(kept))
    bar=frame_card("QANormal","Прогресс бюджета скрыт","Прогресс скрыт","••••••")
    bar_color(bar,(0x1c,0x1b,0x27))
    click("Скрыть баланс")
    _,kept=dump()
    assert exact_nodes(kept,"QANormal"),("Budget scroll position lost",values(kept))
    bar=frame_card("QANormal","Прогресс бюджета: 74,9%, В норме","В норме","74,9%",cash_text(749),cash_text(251))
    bar_color(bar,COLORS["dark"]["NORMAL"])
    home();assert_amount("budget_privacy_restored",10000)
    return "Zero imported limit explicit, no percentage; private summary/cards/forecast hide amounts, states and progress immediately; balance unchanged"

def home_pulse():
    fixture()
    # Privacy must preserve the selected account and visible viewport, not reset Home.
    tap(account_card("QACard")); top()
    ns=snap("home_budget_selected_before")
    assert not match(ns,"ОБЩИЙ БАЛАНС") and match(ns,"QACard"),values(ns)
    click("Скрыть баланс")
    ns=snap("home_budget_selected_private")
    obs=visible_text(ns)
    assert "ОБЩИЙ БАЛАНС" not in obs and "QACard" in obs and "₽10 000,00" not in obs and "••••••" in obs,obs
    click("Скрыть баланс")
    ns=snap("home_budget_selected_restored")
    obs=visible_text(ns)
    assert "ОБЩИЙ БАЛАНС" not in obs and "QACard" in obs and "₽10 000,00" in obs,obs
    tap(account_card("QACard")); top();seek("ОБЩИЙ БАЛАНС")
    for name,_,amt,percent,status,level in CASES[:3]:
        bar=frame_card(name,"Прогресс бюджета: "+percent+", "+status,status,percent,
                       "Потрачено "+cash_text(amt),"Остаток "+cash_text(1000-amt),home_card=True)
        bar_color(bar,COLORS["dark"][level])
        snap("home_budget_"+level.lower())
    # Risk card selects the strongest actual and predicted risk from the same existing budgets.
    reopen_home()
    ns=find_label_frame("QAExceeded · использовано 125%",margin=True)
    obs=visible_text(ns)
    assert "Лимит превышен" in obs and "QAExceeded · использовано 125%" in obs,obs
    snap("budget_pulse_exceeded")
    click("Скрыть баланс")
    _,kept=dump()
    assert match(kept,"ФИНАНСОВЫЙ ПУЛЬС"),("Pulse scroll position lost",values(kept))
    ns=find_label_frame("Сведения скрыты",margin=True)
    obs=visible_text(ns)
    assert "125%" not in obs and "QAExceeded" not in obs,obs
    snap("budget_pulse_private")
    click("Скрыть баланс")
    _,kept=dump()
    assert match(kept,"ФИНАНСОВЫЙ ПУЛЬС"),("Pulse scroll position lost on reveal",values(kept))
    ns=find_label_frame("QAExceeded · использовано 125%",margin=True)
    obs=visible_text(ns)
    assert "Лимит превышен" in obs and "QAExceeded · использовано 125%" in obs,obs
    snap("budget_pulse_restored")
    # Already on Home: the same tab deliberately retains scroll position, so
    # perform a real upward navigation to the total instead of assuming a reset.
    home_top_margin();assert_amount("budget_home_balance",10000)
    return "Home thresholds, selected-account and viewport preserved across live hide/reveal; pulse actual 125% restores; ledger unchanged"

if __name__=="__main__":
    suite=os.environ.get("VIP_BUDGET_QA","dark")
    task={"dark":lambda:check_styles("dark"),"light":lambda:check_styles("light"),
          "privacy":privacy_invalid,"home":home_pulse}[suite]
    if not test("budget_indicators_"+suite,task):raise SystemExit(1)
