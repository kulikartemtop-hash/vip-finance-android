"""UI-only cloud personal backup regression on an isolated debug emulator.

FAMILY_QA_ID and FAMILY_QA_PASSWORD must identify a disposable test account,
not a real profile. All finances are synthetic. Credentials are never logged,
included in screenshots, or exposed in test result messages.
"""
import json
import os
import re
import secrets
import shlex
import subprocess
import time
import xml.etree.ElementTree as ET
from functional import adb, bounds, center, dump, match, tap, PKG, OUT, new_account, click_menu_tile, home, assert_amount

def display():
    sizes=re.findall(r"(\d+)x(\d+)",adb("shell","wm","size"))
    return tuple(map(int,sizes[-1])) if sizes else (1080,1920)

def scroll(up=False):
    w,h=display()
    x=w//2; low=int(h*.41); hi=int(h*.77)
    adb("shell","input","swipe",x,low if up else hi,x,hi if up else low,450)
    time.sleep(.5)

def candidates(nodes,label,exact):
    hits=match(nodes,label)
    if exact:
        hits=[n for n in hits if label in (n.get("text"),n.get("content-desc"))]
    _,h=display()
    return [n for n in hits if 110<center(n)[1]<h-160]

def find(label,timeout=35,scrolling=True,exact=True):
    end=time.monotonic()+timeout
    loops=0
    while time.monotonic()<end:
        _,nodes=dump()
        hits=candidates(nodes,label,exact)
        if hits:return hits[0]
        if scrolling:
            # Search both directions; no account or credential content is logged.
            scroll(up=(loops//5)%2==1)
        loops+=1
        time.sleep(.6)
    raise AssertionError("Missing intended UI element: "+label)

def click_private(label,timeout=35,scrolling=True,exact=True):
    node=find(label,timeout,scrolling,exact)
    if node.get("enabled")=="false":
        raise AssertionError("Disabled intended UI element: "+label)
    tap(node)

def logless_secret_input(value):
    # A failed adb command must never expose the value via CalledProcessError.
    command="input text "+shlex.quote(value.replace(" ","%s"))
    try:
        p=subprocess.run(["adb","shell",command],stdout=subprocess.DEVNULL,
                         stderr=subprocess.DEVNULL,timeout=30,check=False)
        if p.returncode!=0: raise RuntimeError("secure input failed")
    except (subprocess.SubprocessError,OSError) as exc:
        raise RuntimeError("secure input failed") from None

def secure_fill(index,value,field_label):
    for attempt in range(12):
        _,nodes=dump()
        _,h=display()
        fields=[n for n in nodes if n.get("class","").endswith("EditText")
                and bounds(n)[2]>bounds(n)[0] and 110<center(n)[1]<h-120]
        fields.sort(key=lambda n:center(n)[1])
        direct=match(fields,field_label)
        direct=[n for n in direct if field_label in (n.get("text"),n.get("content-desc"))]
        if direct:
            target=direct[0];break
        if len(fields)>index:
            target=fields[index];break
        scroll(up=(attempt//3)%2==1)
    else:
        raise AssertionError("Required secure field not found")
    tap(target)
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent",*[67]*48)
    logless_secret_input(value)
    time.sleep(.5)
    ime=adb("shell","dumpsys","input_method")
    if re.search(r"mInputShown=true|mIsInputViewShown=true|mShowRequested=true",ime):
        adb("shell","input","keyevent","4")
        time.sleep(.5)
    # Remove the transient UI hierarchy, which may contain the account ID.
    adb("shell","rm","-f","/sdcard/vipqa.xml",check=False)

def login_and_backup(account_id,password):
    click_menu_tile("Общие финансы")
    find("Вход по ID")
    secure_fill(0,account_id,"Ваш ID")
    secure_fill(1,password,"Пароль")
    click_private("Войти")
    find("МОЙ ПРОФИЛЬ",timeout=60)
    click_private("Личная облачная копия")
    find("Личная резервная копия")

def open_backup():
    click_menu_tile("Общие финансы")
    find("МОЙ ПРОФИЛЬ",timeout=60)
    click_private("Личная облачная копия")
    find("Личная резервная копия")

def check_ledger(expected_names):
    # This is isolated debug emulator data, not a real user's file. No prefs are printed.
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    stored=root.find("./string[@name='accounts']")
    if stored is None: raise AssertionError("Synthetic account records missing")
    names={row["name"] for row in json.loads(stored.text)}
    if names != set(expected_names): raise AssertionError("Unexpected synthetic account list")

def go_home_and_check(expected_names,amount,label):
    # The successful restore explicitly recreates the Activity; unlock/reopen
    # home if needed, not any stale family-screen value.
    try:
        find("ОБЩИЙ БАЛАНС",timeout=15,scrolling=False)
    except AssertionError:
        home()
    check_ledger(expected_names)
    # Home screenshots contain only synthetic finance data, never cloud credentials.
    assert_amount(label,amount)

def upload(passphrase):
    click_private("Создать облачную копию")
    find("Повторите пароль")
    secure_fill(0,passphrase,"Пароль копии")
    secure_fill(1,passphrase,"Повторите пароль")
    click_private("Зашифровать и сохранить")
    find("Зашифрованная копия сохранена.",timeout=75)
    find("Копия в облаке:",exact=False)

def restore(passphrase,local=False,wrong=False):
    click_private("Предыдущие данные на телефоне" if local else "Восстановить")
    find("Вернуть предыдущие данные?" if local else "Восстановить личные данные?")
    secure_fill(0,passphrase,"Пароль копии")
    click_private("Заменить личные данные")
    if wrong:
        find("Не удалось расшифровать копию.",exact=False,timeout=75)
    else:
        # A restore can recreate the Activity while crypto and import complete.
        find("ОБЩИЙ БАЛАНС",timeout=90,scrolling=False)

def delete():
    click_private("Удалить")
    find("Удалить облачную копию?")
    click_private("Удалить копию")
    find("Облачная копия удалена.",exact=False,timeout=60)
    find("В облаке пока нет копии")

def main():
    account_id=os.environ.get("FAMILY_QA_ID","")
    password=os.environ.get("FAMILY_QA_PASSWORD","")
    if not re.fullmatch(r"[a-fA-F0-9]{32}",account_id.replace("-","")) or not password:
        raise AssertionError("Disposable backup QA credentials are not configured")
    passphrase=secrets.token_hex(16)
    wrong=secrets.token_hex(16)
    if wrong==passphrase: raise AssertionError("Synthetic passwords unexpectedly identical")

    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(8)
    _,nodes=dump()
    for label in ("Allow","Разрешить","Позже"):
        if match(nodes,label):
            tap(match(nodes,label)[0]);break
    find("ОБЩИЙ БАЛАНС",timeout=35,scrolling=False)
    new_account("BackupQA",1234.56)
    go_home_and_check(["BackupQA"],1234.56,"backup_seed")
    login_and_backup(account_id,password)
    find("В облаке пока нет копии",timeout=60)
    print("PASS: Sign-in did not upload the existing personal ledger",flush=True)

    upload(passphrase)
    print("PASS: Explicit encrypted upload acknowledged",flush=True)
    home()
    new_account("BackupAfterQA",765.44)
    go_home_and_check(["BackupQA","BackupAfterQA"],2000.0,"backup_local_after_upload")
    open_backup()
    restore(wrong,wrong=True)
    home()
    go_home_and_check(["BackupQA","BackupAfterQA"],2000.0,"backup_wrong_password_unchanged")
    print("PASS: Wrong passphrase leaves every account and balance unchanged",flush=True)

    open_backup()
    restore(passphrase)
    go_home_and_check(["BackupQA"],1234.56,"backup_restored")
    print("PASS: Correct passphrase restored the real local ledger",flush=True)
    open_backup()
    restore(passphrase,local=True)
    go_home_and_check(["BackupQA","BackupAfterQA"],2000.0,"backup_local_safety_restored")
    print("PASS: Actual local encrypted safety copy returned the previous ledger",flush=True)

    open_backup()
    delete()
    home()
    go_home_and_check(["BackupQA","BackupAfterQA"],2000.0,"backup_deleted_local_unchanged")
    open_backup()
    find("В облаке пока нет копии",timeout=60)
    print("PASS: Delete persisted, local data unchanged and no automatic re-upload",flush=True)

if __name__=="__main__":
    try:
        main()
        result={"name":"family_backup_ui","status":"PASS","detail":"Explicit encrypted upload, wrong password safety, real restore/revert, delete and no automatic upload."}
    except Exception as exc:
        # Never dump auth/backup screen, adb command arguments, or full exception
        # on failure: password/account-ID fields may be present.
        result={"name":"family_backup_ui","status":"FAIL_OR_BLOCKED",
                "detail":str(exc) if isinstance(exc,AssertionError) else type(exc).__name__}
    finally:
        try: adb("shell","rm","-f","/sdcard/vipqa.xml",check=False)
        except Exception: pass
    (OUT/"family_backup_results.json").write_text(json.dumps([result],ensure_ascii=False,indent=2))
    print("RESULT "+json.dumps(result,ensure_ascii=False),flush=True)
    if result["status"]!="PASS": raise SystemExit(1)
