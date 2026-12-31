"""Stage 7: real menu hold/drag/reorder/hide/restore on Android."""
from functional import *
from subscription_stages import seed,visible

def order():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    o=root.find("string[@name='menu_order']")
    assert o is not None, "Menu order not persisted"
    assert root.find("boolean[@name='menu_layout_v18']").get("value")=="true"
    return json.loads(o.text)

def menu_nodes(*labels):
    # Find all requested tile labels at once, safely between pinned controls and dock.
    for _ in range(16):
        _,nodes=dump()
        found=[]
        for label in labels:
            candidates=[n for n in match(nodes,label) if n.get("text")==label and 480<center(n)[1]<1550]
            if candidates: found.append(candidates[0])
        if len(found)==len(labels):return found
        positions=[center(n)[1] for l in labels for n in match(nodes,l) if n.get("text")==l]
        if positions and max(positions)<480:
            adb("shell","input","swipe",540,800,540,1250,350)
        else:
            adb("shell","input","swipe",540,1450,540,970,350)
        time.sleep(.5)
    raise RuntimeError(f"Unobstructed menu labels {labels} not found: {values(nodes)}")

def top():
    for _ in range(7):adb("shell","input","swipe",540,700,540,1550,300)
    time.sleep(.6)

def drag(src,dest):
    x,y=center(src); x2,y2=center(dest)
    print("DRAG",src.get("text"),(x,y),"TO",dest.get("text"),(x2,y2),flush=True)
    # Android's built-in draganddrop command sleeps exactly the platform
    # threshold, which can race Compose's long-press timer. Inject an
    # actual DOWN followed by a human-like 900ms hold, moves and UP.
    steps=12
    commands=[f"input motionevent DOWN {x} {y}","sleep 0.9"]
    for i in range(1,steps+1):
        cx=round(x+(x2-x)*i/steps); cy=round(y+(y2-y)*i/steps)
        commands.extend([f"input motionevent MOVE {cx} {cy}","sleep 0.05"])
    commands.append(f"input motionevent UP {x2} {y2}")
    adb("shell","; ".join(commands),timeout=30)
    time.sleep(.9)

def hold_and_reorder():
    click("Меню",bottom=True)
    seek("Настроить меню")
    analytics=menu_nodes("Аналитика")[0]
    x,y=center(analytics)
    adb("shell","input","swipe",x,y,x,y,1000,timeout=8)
    seek("Готово")
    snap("menu_edit_hold")
    # Both original source and destination on screen, then real long-press drag.
    top()
    source,target=menu_nodes("Аналитика","Счета и карты")
    drag(source,target)
    o=order()
    assert [a for a in o if a not in ("Главная","Операции")][0]=="Аналитика",o
    first,second=menu_nodes("Аналитика","Счета и карты")
    assert center(first)[1]<=center(second)[1] and center(first)[0]<center(second)[0],(bounds(first),bounds(second))
    snap("menu_analytics_first")
    # Scroll to the original finance/planning boundary and drag across it.
    src,dst=menu_nodes("Календарь","Конверты 50/30/20")
    drag(src,dst)
    o=order()
    assert o.index("Календарь")>o.index("Конверты"),o
    snap("menu_cross_group_reorder")
    return "Actual long hold enters edit and drag reorders analytics first and across groups; order persisted"

def hide_restore():
    top()
    src=menu_nodes("Счета и карты")[0]
    dest=seek("Скрыть")
    assert center(dest)[1]<center(src)[1],(bounds(dest),bounds(src))
    drag(src,dest)
    o=order();assert "Счета" not in o,o
    seek("Скрытые (1)")
    snap("menu_hidden_account")
    click("Скрытые (1)")
    seek("Скрытые разделы")
    seek("Вернуть Счета и карты")
    snap("menu_hidden_restore_dialog")
    click("Вернуть Счета и карты")
    seek("Все разделы отображаются.")
    click("Готово",bottom=True)
    o=order();assert o[-1]=="Счета" and len(o)==len(set(o)),o
    click("Готово",bottom=True)
    seek("Настроить меню")
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity");time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    assert order()==o,(order(),o)
    assert_amount("menu_restore_ledger_unchanged",1000)
    click("Меню",bottom=True)
    seek("Скрытые (0)")
    top()
    first=menu_nodes("Аналитика")[0]
    tap(first)
    seek("ПЕРИОД АНАЛИЗА")
    snap("menu_restored_normal_tap")
    return "Drag to pinned Hide hides account icon only; restore directly in menu; persisted order and ledger after restart; normal tap opens analytics"

if __name__=="__main__":
    try:
        if test("menu_seed",seed):
            if test("menu_real_drag",hold_and_reorder):test("menu_hide_restore",hide_restore)
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        if len(RESULTS)!=3 or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
