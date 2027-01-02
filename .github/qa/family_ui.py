"""Actual Android family UI + second independently authenticated client; synthetic data only."""
from functional import *
from signed_candidate_upgrade import start
from analytics_sankey import find_visible
import urllib.request, urllib.error, uuid, secrets
from datetime import date

CONFIG=Path("app/src/main/java/com/example/vipfinance/FamilyClient.kt").read_text()
BASE=re.search(r'const val URL = "([^"]+)"',CONFIG).group(1)
PUBLIC=re.search(r'const val PUBLISHABLE_KEY = "([^"]+)"',CONFIG).group(1)
fixture_ids=[]
def http(path,payload,token=None):
    headers={"apikey":PUBLIC,"Content-Type":"application/json","Accept":"application/json"}
    if token:headers["Authorization"]="Bearer "+token
    req=urllib.request.Request(BASE+path,data=json.dumps(payload).encode(),headers=headers,method="POST")
    try:
        with urllib.request.urlopen(req,timeout=25) as res:return json.loads(res.read() or b"{}")
    except urllib.error.HTTPError as e:
        body=e.read().decode(errors="replace")
        try: reason=json.loads(body).get("message","request_failed")
        except Exception: reason="request_failed"
        if not isinstance(reason,str) or not re.fullmatch(r"[a-z_]{1,80}",reason):reason="request_failed"
        raise RuntimeError(f"Cloud request {path.split('?')[0]} {e.code} {reason}") from None

def register():
    pw="Qa"+secrets.token_hex(18)
    rid=str(uuid.uuid4())
    data=http("/functions/v1/vip-register",{"password":pw,"registrationToken":rid})
    uid=data["accountId"]
    assert re.fullmatch("[0-9a-f]{32}",uid)
    fixture_ids.append(uid)
    (OUT/"synthetic-account-ids.json").write_text(json.dumps(fixture_ids))
    auth=http('/auth/v1/token?grant_type=password',{"email":uid+"@vip-finance.invalid","password":pw})
    return uid,pw,auth["access_token"]

def rpc(token,action,**payload):
    return http("/rest/v1/rpc/vip_family",{"p_action":action,"p_payload":payload},token)


def family_field(label,index):
    # Compose exposes the entered text directly on its EditText node.
    for _ in range(5):
        _,nodes=dump()
        fields=sorted([n for n in nodes if n.get("class","").endswith("EditText")
                       and bounds(n)[2]>bounds(n)[0] and bounds(n)[3]>bounds(n)[1]],key=lambda n:center(n)[1])
        direct=[n for n in fields if label in (n.get("text"),n.get("content-desc"))]
        if direct:return direct[0]
        if len(fields)>index:return fields[index]
        time.sleep(.8)
    raise AssertionError("Required family input field unavailable: "+label)

def close_family_keyboard():
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent",4)
        time.sleep(.6)

def verified_edt(label,index,text):
    # A previous emulator silently lost the last character of a real space
    # name. Do not submit a mutated fixture; verify the actual input text.
    for attempt in range(3):
        target=family_field(label,index)
        tap(target);time.sleep(.6)
        adb("shell","input","keyevent","KEYCODE_MOVE_END")
        adb("shell","input","keyevent",*[67]*max(24,len(text)+6,len(target.get("text",""))+6))
        time.sleep(.5)
        for char in text:
            adb("shell","input","text",char.replace(" ","%s"))
            time.sleep(.20+attempt*.12)
        time.sleep(.7)
        close_family_keyboard()
        if family_field(label,index).get("text")==text:
            print("VERIFIED INPUT "+label,flush=True)
            return
    raise AssertionError("Verified input remains different for field "+label)

def create_private_account():
    sheet("Счёт / карта")
    seek("Новый счёт")
    verified_edt("Название",0,"QAPrivateOnly")
    verified_edt("Начальный баланс",1,"4321")
    save()

def secret_field(label,index,text):
    # Never echo credential values or include them in an exception. Slow paced
    # input avoids dropped keyboard events on software-rendered emulators.
    for attempt in range(3):
        target=family_field(label,index)
        tap(target);time.sleep(.6)
        try:
            adb("shell","input","keyevent","KEYCODE_MOVE_END")
            adb("shell","input","keyevent",*[67]*80)
            time.sleep(.5)
            for char in text:
                adb("shell","input","text",char)
                time.sleep(.20+attempt*.12)
        except Exception:raise RuntimeError("credential entry failed") from None
        time.sleep(.5)
        close_family_keyboard()
        if label=="Ваш ID" and family_field(label,index).get("text")!=text:
            continue
        return
    raise AssertionError("Could not verify synthetic login ID input")

def click_visible(label,exact=True):
    tap(find_visible(label,exact))
def wait_label(label,exact=False,seconds=25):
    deadline=time.time()+seconds
    while time.time()<deadline:
        _,nodes=dump()
        hits=match(nodes,label)
        if exact:hits=[n for n in hits if n.get("text")==label or n.get("content-desc")==label]
        if hits:return hits[0]
        time.sleep(.7)
    raise RuntimeError("Timed out waiting for "+label)

def open_family():
    click_menu_tile("Общие финансы")
    wait_label("VIP • SHARED WEALTH")

def login(uid,pw):
    wait_label("Вход по ID")
    secret_field("Ваш ID",0,uid)
    secret_field("Пароль",1,pw)
    click_visible("Войти")
    wait_label("МОЙ ПРОФИЛЬ",seconds=35)

def signout():
    click_visible("Выйти")
    click("Подтвердить")
    wait_label("Вход по ID",seconds=35)

def top_scroll():
    for _ in range(6):adb("shell","input","swipe",540,760,540,1450,300)

def open_invite_dialog():
    # The 18-second foreground sync can temporarily disable the card after
    # its text is located. Use a fresh clickable ancestor and verify the actual dialog.
    for _ in range(8):
        _,nodes=dump()
        if match(nodes,"Получить код"):return
        find_visible("Создать приглашение",True)
        _,nodes=dump()
        if match(nodes,"Получить код"):return
        matches=[n for n in match(nodes,"Создать приглашение") if n.get("text")=="Создать приглашение"]
        target=next((p for n in matches if (p:=actionable_parent(n,nodes)) is not None and p.get("enabled")!="false"),None)
        if target is not None and 260<bounds(target)[1]<bounds(target)[3]<dock_top(nodes)-8:
            tap(target)
            for _ in range(3):
                _,nodes=dump()
                if match(nodes,"Получить код"):return
                time.sleep(.5)
        else:
            time.sleep(.8)
    raise AssertionError("Invite dialog did not open from the enabled owner control")

def run():
    owner_id,owner_pw,owner=register()
    editor_id,editor_pw,editor=register()
    viewer_id,viewer_pw,viewer=register()
    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    start()
    create_private_account()
    assert_amount("family_personal_before",4321)
    open_family()
    login(owner_id,owner_pw)
    click_visible("Создать")
    wait_label("Новое пространство")
    verified_edt("Ваше имя в пространстве",0,"QAOwner")
    tag="QA-FAMILY-"+str(os.environ.get("GITHUB_RUN_ID","local"))
    verified_edt("Название",1,tag)
    click("Создать",bottom=True,scroll=True)
    secs=time.time()+35
    families=[]
    while time.time()<secs:
        families=rpc(owner,"list")
        if any(f["name"]==tag for f in families):break
        time.sleep(.6)
    # Fresh fixture owner cannot have real spaces. Preserve the exact synthetic
    # ID for cleanup even if a future test discovers a title mismatch, without
    # weakening the expected server name assertion.
    created=[f for f in families if f.get("role")=="owner" and f["name"].startswith("QA-FAMILY-")]
    if len(created)==1:(OUT/"synthetic-space-id.txt").write_text(created[0]["id"])
    exact=[f for f in families if f["name"]==tag]
    assert len(exact)==1,"Exact verified family space name was not persisted"
    space=exact[0]["id"]
    (OUT/"synthetic-space-id.txt").write_text(space)
    find_visible("Совместные счета",True)
    click_visible("Добавить Счёт")
    wait_label("Добавить: Счёт")
    verified_edt("Название",0,"SharedQA")
    verified_edt("Начальный баланс",1,"10000")
    click("Сохранить",bottom=True,scroll=True)
    deadline=time.time()+35
    while True:
        ss=rpc(owner,"snapshot",space_id=space)
        if any(r["name"]=="SharedQA" for r in ss["resources"]):break
        assert time.time()<deadline,"UI account was not synced"
        time.sleep(.7)
    acc=next(r["id"] for r in ss["resources"] if r["name"]=="SharedQA")
    assert next(r["used_minor"] for r in ss["resources"] if r["id"]==acc)==1000000
    # Prepare independent resource types through the real API, then verify them on Android.
    refs={}
    for kind,name,amt in [("budget","SharedGroceries",500000),("goal","SharedTrip",200000),("project","SharedWork",800000)]:
        uid=str(uuid.uuid4());refs[kind]=uid
        rpc(owner,"resource_save",space_id=space,id=uid,kind=kind,name=name,amount_minor=amt,version=0)
    top_scroll()
    click_visible("Участники")
    open_invite_dialog()
    click("Получить код",bottom=True)
    deadline=time.time()+35
    code=None
    while time.time()<deadline:
        _,nodes=dump()
        code=next((v for v in values(nodes) if re.fullmatch("[0-9a-f]{64}",v)),None)
        if code:break
        adb("shell","input","swipe",540,1400,540,1050,350)
    assert code,"Invite code not visible"
    rpc(editor,"join",code=code,nickname="QAEditor")
    viewer_code=rpc(owner,"invite",space_id=space,role="viewer")["code"]
    rpc(viewer,"join",code=viewer_code,nickname="QAViewer")
    # Independent authenticated device adds a real expense and a goal contribution.
    expense=str(uuid.uuid4())
    payload=dict(space_id=space,id=expense,kind="expense",title="SecondDeviceExpense",amount_minor=300000,date=date.today().isoformat(),account_id=acc,budget_id=refs["budget"],project_id=refs["project"])
    rpc(editor,"entry_add",**payload)
    rpc(editor,"entry_add",**payload)
    rpc(editor,"entry_add",space_id=space,id=str(uuid.uuid4()),kind="saving",title="SecondDeviceSaving",amount_minor=100000,date=date.today().isoformat(),account_id=acc,goal_id=refs["goal"])
    try:rpc(viewer,"entry_add",**payload);raise AssertionError("Viewer write allowed")
    except RuntimeError as exc:assert "403" in str(exc) or "42501" in str(exc)
    top_scroll()
    click_visible("Синхронизировать сейчас")
    click_visible("Обзор")
    find_visible("6000 ₽",True)
    find_visible("3000 ₽",True)
    find_visible("SharedGroceries",True)
    find_visible("3000 ₽ / 5000 ₽",True)
    find_visible("SharedTrip",True)
    find_visible("1000 ₽ / 2000 ₽",True)
    snap("family_shared_synchronized")
    top_scroll()
    click_visible("Операции")
    find_visible("SecondDeviceExpense",True)
    find_visible("SecondDeviceSaving",True)
    snap("family_history")
    # Disconnect the emulator only, not the independent API client. A failed manual
    # refresh must hide stale shared totals and show a useful way to retry.
    top_scroll()
    refresh_button=find_visible("Синхронизировать сейчас",True)
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        tap(refresh_button)
        wait_label("Не удалось связаться с сервером.",seconds=55)
        find_visible("Повторить синхронизацию",True)
        _,offline_nodes=dump()
        assert not match(offline_nodes,"SecondDeviceExpense"),"Stale shared operation visible while offline"
        assert not match(offline_nodes,"Совместные счета"),"Stale shared totals visible while offline"
    finally:
        adb("shell","svc","wifi","enable")
        adb("shell","svc","data","enable")
    # Periodic foreground refresh can race manual retry; both use the same session vault.
    deadline=time.time()+70
    while time.time()<deadline:
        _,nodes=dump()
        retry=match(nodes,"Повторить синхронизацию")
        if retry and retry[0].get("enabled")!="false":
            tap(retry[0]);time.sleep(2)
        else:
            if match(nodes,"Синхронизировать сейчас"):break
            time.sleep(2)
    find_visible("Синхронизировать сейчас",True)
    find_visible("SecondDeviceExpense",True)
    # A separate business workspace is isolated by membership and type.
    b=str(uuid.uuid4())
    rpc(editor,"create",space_id=b,name=tag+"-Business",nickname="QAEditor",currency="RUB",space_type="business")
    try:rpc(owner,"snapshot",space_id=b);raise AssertionError("Cross workspace read allowed")
    except RuntimeError as exc:assert "403" in str(exc) or "42501" in str(exc)
    (OUT/"synthetic-business-id.txt").write_text(b)
    # Private ledger is untouched by cloud writes.
    home()
    assert_amount("family_personal_after",4321)
    open_family()
    wait_label("МОЙ ПРОФИЛЬ",seconds=35)
    top_scroll()
    signout()
    login(editor_id,editor_pw)
    find_visible(tag,True)
    # Login with same ID after process restart proves keystore session retention.
    adb("shell","am","force-stop",PKG)
    start()
    open_family()
    wait_label("МОЙ ПРОФИЛЬ",seconds=35)
    find_visible(tag,True)
    find_visible(tag+"-Business",True)
    snap("family_two_workspaces")
    # Owner revocation is immediate on backend; client refresh removes membership.
    rpc(owner,"remove_member",space_id=space,user_id=next(m["id"] for m in rpc(owner,"snapshot",space_id=space)["members"] if m["nickname"]=="QAEditor"))
    try:rpc(editor,"snapshot",space_id=space);raise AssertionError("Revoked editor read allowed")
    except RuntimeError as exc:assert "403" in str(exc) or "42501" in str(exc)
    top_scroll()
    click_visible("Синхронизировать сейчас")
    find_visible(tag+"-Business",True)
    home()
    assert_amount("family_private_unchanged",4321)
    return "Android unique ID login, shared space/account, second client expense/saving, exact account/budget/goal, business isolation, role revocation, offline stale-data protection and reconnection, session persistence, unchanged private ledger"

if __name__=="__main__":
    if not test("family_online_two_accounts",run):raise SystemExit(1)
