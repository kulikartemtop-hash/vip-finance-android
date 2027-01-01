"""Install the public signed 17.0.2, create real UI data, upgrade in place to signed 18.0.0."""
from functional import *
from datetime import datetime,timedelta
from subscription_stages import visible

def wait_grant(timeout=18):
    deadline=time.monotonic()+timeout
    while time.monotonic()<deadline:
        if PKG in adb("shell","settings","get","secure","enabled_notification_listeners"): return
        time.sleep(.5)
    raise AssertionError("Android did not retain listener permission")

def start(allow_pending=False):
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,ns=dump()
    for label in ("Allow","Разрешить","Позже"):
        if match(ns,label): click(label)
    if allow_pending:
        for _ in range(10):
            _,ns=dump()
            if match(ns,"Добавить операцию?") or match(ns,"ОБЩИЙ БАЛАНС"): return
            time.sleep(.6)
    seek("ОБЩИЙ БАЛАНС")

def device_day():
    return datetime.strptime(adb("shell","date","+%Y-%m-%d"),"%Y-%m-%d")

def slow_find(label,exact=False):
    for direction in (1,-1):
        for _ in range(24):
            _,ns=dump()
            hits=match(ns,label)
            if exact:hits=[n for n in hits if n.get("text")==label or n.get("content-desc")==label]
            if hits and 230<center(hits[0])[1]<1620:return hits[0]
            if hits and center(hits[0])[1]<=230:
                adb("shell","input","swipe",540,750,540,1100,450)
            else:
                adb("shell","input","swipe",540,1400 if direction==1 else 700,540,930 if direction==1 else 1170,450)
            time.sleep(.5)
    raise AssertionError(f"Missing visible {label}: {values(ns)}")

def set_field(node,value):
    tap(node)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",*[67]*24)
    enter_text(value)
    time.sleep(.45)
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4");time.sleep(.45)

def form_parents(nodes):
    return {child:parent for parent in nodes for child in list(parent)}

def form_click_target(node,parents):
    # Compose exposes label text as a non-clickable child. Tap the actual button,
    # never its surrounding scroll container or an overlapping footer.
    cur=node
    while cur is not None and cur.get("scrollable")!="true":
        if cur.get("clickable")=="true" and cur.get("enabled")!="false":
            return cur
        cur=parents.get(cur)
    return None

def transaction_viewport(nodes,parents):
    # Derive the body's usable area from the real vertical scroll semantics and
    # footer buttons. Old and new forms, display dimensions and fonts differ.
    footer=[]
    for n in nodes:
        if n.get("text") in ("Отмена","Сохранить") or n.get("content-desc") in ("Отмена","Сохранить"):
            hit=form_click_target(n,parents)
            b=bounds(hit if hit is not None else n)
            if b[3]>b[1]: footer.append(b[1])
    footer_y=min(footer) if footer else max([bounds(n)[3] for n in nodes] or [1900])-50
    candidates=[]
    for n in nodes:
        x1,y1,x2,y2=bounds(n)
        if n.get("scrollable")=="true" and y2-y1>=240 and y2-y1>(x2-x1)*.25 and y1<footer_y:
            candidates.append((y2-y1,n))
    if candidates:
        _,container=max(candidates,key=lambda x:x[0])
        x1,y1,x2,y2=bounds(container)
        return x1,y1,x2,min(y2,footer_y)
    # A collapsed quick-entry form may fit entirely and have no scrolling range.
    header=[bounds(n)[3] for n in nodes if n.get("text") in ("Новый доход","Новый расход")]
    y1=max(header) if header else 230
    return 40,y1,1040,footer_y

def safely_visible_form_target(node,viewport,min_height):
    x1,y1,x2,y2=bounds(node)
    vx1,vy1,vx2,vy2=viewport
    visible_h=min(y2,vy2)-max(y1,vy1)
    # Bounds are sometimes already clipped by Compose; require usable height and
    # keep the center away from the sticky preview/footer and header boundaries.
    cx,cy=center(node)
    return x2>x1 and visible_h>=min_height and vx1<cx<vx2 and vy1+15<cy<vy2-15

def scroll_transaction_form(viewport,toward_bottom):
    x1,y1,x2,y2=viewport
    x=(x1+x2)//2
    low=y1+max(20,int((y2-y1)*.16))
    high=y2-max(20,int((y2-y1)*.16))
    if high-low<120:
        low,high=780,1380
    adb("shell","input","swipe",x,high if toward_bottom else low,x,low if toward_bottom else high,450)
    time.sleep(.5)

def locate_transaction_date():
    pattern=re.compile(r"\d{2}\.\d{2}\.\d{4}\s+\d{2}:\d{2}")
    for direction in (True,False):
        for _ in range(18):
            _,nodes=dump()
            parents=form_parents(nodes)
            viewport=transaction_viewport(nodes,parents)
            fields=[n for n in nodes if n.get("class","").endswith("EditText") and
                    any(pattern.fullmatch(n.get(k,"")) for k in ("text","content-desc")) and
                    bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
            if not fields:
                # A mistyped date can be incomplete on a retry. Resolve its labeled
                # field without assuming position among amount/description/tag edits.
                for label in [n for n in nodes if "Дата и время" in (n.get("text"),n.get("content-desc"))]:
                    cur=label
                    while cur is not None and cur.get("scrollable")!="true":
                        edits=[n for n in cur.iter("node") if n.get("class","").endswith("EditText") and
                               bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
                        if len(edits)==1:
                            fields=edits
                            break
                        if len(edits)>1: break
                        cur=parents.get(cur)
                    if fields: break
            if fields and safely_visible_form_target(fields[0],viewport,54):
                print("DATE editable field",bounds(fields[0]),"viewport",viewport,flush=True)
                return fields[0]
            labels=[n for n in nodes if "Дополнительно" in (n.get("text"),n.get("content-desc")) and
                    bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]]
            button=next((target for n in labels if (target:=form_click_target(n,parents)) is not None),None)
            if button is not None and safely_visible_form_target(button,viewport,54):
                print("OPEN actual additional-fields button",bounds(button),"viewport",viewport,flush=True)
                tap(button)
                _,after=dump()
                if any("Скрыть дополнительные поля" in (n.get("text"),n.get("content-desc")) for n in after):
                    print("Additional fields expanded",flush=True)
                    continue
                # A partially clipped disclosure can absorb a tap. Scroll clear
                # before the next attempt; never assert expansion without evidence.
                print("Disclosure not yet expanded; repositioning",flush=True)
                scroll_transaction_form(viewport,True)
                continue
            target=fields[0] if fields else button if button is not None else labels[0] if labels else None
            if target is not None:
                print("SCROLL clipped/edge target",bounds(target),"viewport",viewport,flush=True)
                toward_bottom=center(target)[1] > (viewport[1]+viewport[3])//2
            else:
                toward_bottom=direction
            scroll_transaction_form(viewport,toward_bottom)
    raise AssertionError(f"Missing visible transaction date field: {values(nodes)}")

def verify_transaction_date(date):
    _,nodes=dump()
    assert any(n.get("class","").endswith("EditText") and date in (n.get("text"),n.get("content-desc"))
               for n in nodes),[(n.get("text"),n.get("content-desc"),bounds(n)) for n in nodes if n.get("class","").endswith("EditText")]

def dated_transaction(kind,amount,title,day):
    sheet(kind)
    seek({"Доход":"Новый доход","Расход":"Новый расход"}[kind])
    edt("Сумма",0,str(amount));edt("Описание",1,title)
    # Find the date field itself. On the older signed APK its section is already open
    # (heading is uppercase); on new quick-entry forms reveal it only when needed.
    date_field=locate_transaction_date()
    date=day.strftime("%d.%m.%Y")+" 12:00"
    for _ in range(3):
        set_field(date_field,date)
        try:
            verify_transaction_date(date)
            break
        except AssertionError:
            date_field=locate_transaction_date()
    else:
        verify_transaction_date(date)
    seek(date)
    snap("signed_fixture_"+title)
    save()

def legacy_subscription(due):
    click_menu_tile("Радар подписок")
    click("Добавить")
    seek("Новая подписка")
    edt("Название",0,"QALegacySub")
    edt("Сумма",1,"75")
    date=slow_find("Следующее списание")
    _,nodes=dump()
    fields=[n for n in nodes if n.get("class","").endswith("EditText") and any(re.fullmatch(r"\d{2}\.\d{2}\.\d{4}",n.get(k,"")) for k in ("text","content-desc"))]
    assert fields,values(nodes)
    set_field(fields[0],due.strftime("%d.%m.%Y"))
    seek(due.strftime("%d.%m.%Y"))
    click("Добавить",bottom=True)
    visible("QALegacySub")
    obs=" | ".join(values(snap("signed_legacy_subscription")))
    assert "QALegacySub" in obs and "75,00" in obs and "Месяц" in obs and due.strftime("%d.%m.%Y") in obs,obs
    home()

def settings_row(label):
    row=slow_find(label,exact=True)
    y=center(row)[1]
    _,nodes=dump()
    positions=[n for n in nodes if (n.get("text","").startswith("Позиция ") or n.get("text")=="Скрыт") and abs(center(n)[1]-y)<125]
    switches=[n for n in nodes if (n.get("class","").endswith("Switch") or n.get("checkable")=="true") and abs(center(n)[1]-y)<100]
    assert positions and switches,[(n.get("text"),n.get("class"),bounds(n)) for n in nodes]
    return row,min(positions,key=lambda n:abs(center(n)[1]-y)),min(switches,key=lambda n:abs(center(n)[1]-y))

def long_drag(x,y,x2,y2):
    commands=[f"input motionevent DOWN {x} {y}","sleep 0.9"]
    for i in range(1,13):
        commands.extend([f"input motionevent MOVE {round(x+(x2-x)*i/12)} {round(y+(y2-y)*i/12)}","sleep 0.05"])
    commands.append(f"input motionevent UP {x2} {y2}")
    adb("shell","; ".join(commands),timeout=30)
    time.sleep(.9)

def configure_legacy_menu():
    click("Настройки")
    tap(slow_find("Настроить разделы"))
    seek("Скрыть разделы")
    row,pos,switch=settings_row("Категории")
    assert pos.get("text").startswith("Позиция"),pos.attrib
    tap(switch)
    row,pos,switch=settings_row("Аналитика")
    num=int(pos.get("text").split()[-1])
    # After hiding Categories, move Analytics up before Accounts using the
    # actual old drag handle (34dp just left of the Switch).
    assert num>=4,num
    x=bounds(switch)[0]-42; y=center(switch)[1]
    # Old settings computes moves as dragDistance / 48.dp; density=360.
    delta=-int((num-3+0.25)*108)
    print("LEGACY_MENU_DRAG",x,y,x,y+delta,flush=True)
    long_drag(x,y,x,y+delta)
    _,pos,_=settings_row("Аналитика")
    assert pos.get("text")=="Позиция 3",pos.attrib
    snap("signed_legacy_menu_order")
    _,pos,_=settings_row("Категории")
    assert pos.get("text")=="Скрыт",pos.attrib
    snap("signed_legacy_menu_hidden")
    click("Закрыть")
    home()

def compare_month(day):
    click_menu_tile("Итоги месяца")
    seek("ИТОГИ МЕСЯЦА")
    now=device_day()
    delta=(now.year-day.year)*12+now.month-day.month
    for _ in range(delta):click("Предыдущий месяц")
    ns=snap("signed_monthly_after_update")
    observed=" | ".join(values(ns))
    assert "300,00" in observed and "120,00" in observed and "180,00" in observed,observed
    home()

def verify_legacy_menu():
    click("Меню",bottom=True)
    seek("Настроить меню")
    _,nodes=dump()
    analytics=match(nodes,"Аналитика")
    accounts=match(nodes,"Счета и карты")
    assert analytics and accounts,(values(nodes))
    assert (center(analytics[0])[1],center(analytics[0])[0]) < (center(accounts[0])[1],center(accounts[0])[0]),(bounds(analytics[0]),bounds(accounts[0]))
    assert not match(nodes,"Категории"),values(nodes)
    snap("signed_migrated_menu_order")
    click("Скрытые (")
    seek("Скрытые разделы")
    seek("Вернуть Категории")
    snap("signed_migrated_hidden_menu")
    click("Готово",bottom=True)
    home()

def verify_legacy_subscription(due):
    click_menu_tile("Радар подписок")
    visible("QALegacySub")
    obs=" | ".join(values(snap("signed_migrated_subscription")))
    assert "75,00" in obs and "Месяц" in obs and due.strftime("%d.%m.%Y") in obs and "QA-Upgrade" in obs,obs
    click("Изменить подписку QALegacySub")
    seek("Изменить подписку")
    ns=snap("signed_legacy_interval_default")
    assert any(n.get("class","").endswith("EditText") and n.get("text")=="1" for n in ns),values(ns)
    click("Отмена",bottom=True)
    home()
    click_menu_tile("Календарь")
    now=device_day()
    offset=(due.year-now.year)*12+due.month-now.month
    for _ in range(max(0,offset)):click("Следующий")
    for _ in range(max(0,-offset)):click("Предыдущий")
    click(str(due.day))
    visible("QALegacySub")
    obs=" | ".join(values(snap("signed_legacy_calendar_payment")))
    assert "Подписка • запланировано" in obs and "75,00" in obs,obs
    for _ in range(5):adb("shell","input","swipe",540,600,540,1300,400)
    click("Прогноз")
    visible("Прогнозный остаток")
    obs=" | ".join(values(snap("signed_legacy_forecast")))
    assert "1 105,00" in obs and "1 180,00" in obs,obs
    home()

def signed_upgrade():
    adb("install","-g",os.environ["PREVIOUS_APK"],timeout=120)
    start()
    new_account("QA-Upgrade",1000)
    # Both entries deliberately share a past calendar date, so a New Year
    # rollover during this UI test cannot split their monthly report.
    day=device_day().replace(day=1)-timedelta(days=1)
    dated_transaction("Доход",300,"QAIncome",day)
    dated_transaction("Расход",120,"QAExpense",day)
    assert_amount("signed_before_update",1180)
    due=(device_day().replace(day=28)+timedelta(days=4)).replace(day=12)
    legacy_subscription(due)
    configure_legacy_menu()
    assert_amount("signed_before_update_subscriptions",1180)

    adb("install","-g",os.environ["TBANK_FIXTURE_APK"],timeout=120)
    adb("shell","cmd","notification","allow_listener",PKG+"/.BankNotificationListener")
    wait_grant()
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n","com.idamob.tinkoff.android/ru.vtb24.mobilebanking.android.PostActivity","--es","scenario","merchant")
    time.sleep(2)
    adb("install","-r","-g","VIP-Finance.apk",timeout=120)
    start(allow_pending=True)
    wait_grant()
    for _ in range(9):
        _,ns=dump()
        if match(ns,"Добавить операцию?"): break
        time.sleep(.7)
    if not match(ns,"Добавить операцию?"):
        click_menu_tile("Центр банковской сверки")
        click("Проверить сейчас",scroll=True)
        for _ in range(10):
            _,ns=dump()
            if match(ns,"К подтверждениям"): break
            time.sleep(.7)
        click("К подтверждениям",scroll=True)
    seek("Добавить операцию?")
    seek("700,50",scroll=True)
    snap("signed_recovered_tbank_push")
    click("Не добавлять")
    seek("Сверить баланс?")
    click("Оставить как есть")
    home()
    assert_amount("signed_after_update",1180)
    click("Операции",bottom=True)
    seek("QAIncome",scroll=True)
    seek("QAExpense",scroll=True)
    home()
    compare_month(day)
    verify_legacy_menu()
    verify_legacy_subscription(due)
    assert_amount("signed_after_all_migrations",1180)
    pkg=adb("shell","dumpsys","package",PKG)
    assert "versionName=18.0.0" in pkg and "versionCode=1800" in pkg
    return "Signed 17.0.2 to 18.0.0 in place; permission and missed push, ledger 1180, report 300/120/180, legacy monthly subscription with interval 1/date/forecast 1105, and prior menu order/hidden setting retained"

if __name__ == "__main__" and not test("signed_upgrade",signed_upgrade):
    raise SystemExit(1)
