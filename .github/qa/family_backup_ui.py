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
from signed_candidate_upgrade import start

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


def seed_latest_metadata():
    # Genuine app entry point imports migrating debug prefs on an isolated device.
    now=int(time.time()*1000)-60_000
    month=time.localtime().tm_year*12+time.localtime().tm_mon-1
    data={
        "accounts":[dict(name="BackupQA",balance=1234.56,currency="RUB")],
        "transactions":[dict(id=101,title="QASplit",amount=30,income=False,accountName="BackupQA",
            currency="RUB",category="Покупки",timestamp=now,splitTotal=90,balanceApplied=True,
            note="QANote\nЧек: content://qa.fixture/legacy",receiptUri="content://qa.fixture/photo"),
            dict(id=102,title="QAReimbursement",amount=20,income=True,accountName="BackupQA",currency="RUB",
            category="Возврат долга",timestamp=now+1,operationType="transfer",balanceApplied=True,reimbursementDebtId=110)],
        "debts":[dict(id=110,person="QA Friend",amount=60,mine=False,interest=False,interestRate=0,
            paid=20,currency="RUB",splitTransactionId=101)],
        "budgets":[dict(id=201,name="QABudget",category="",accountName="BackupQA",limit=500,currency="RUB",
            period="Месяц",rolloverStartMonth=month-1,rolloverLimits=f"{month-1}:50000",monthlyAllocationChanges=f"{month}:1200")],
        "subscriptions":[dict(id=301,name="QASub",amount=150,currency="RUB",category="Подписки",accountName="BackupQA",
            period="Месяц",intervalCount=3,anchorDay=15,nextDate="15.01.2030",active=True,
            priceHistory=f"{now}|100.0|150.0|RUB|RUB|111",priceReviewed="111",priceNotified="222",priceObservedAfter=now)],
        "cashback_rules":[dict(id=401,accountName="BackupQA",category="Продукты",percent=10,monthlyCap=75,
            validFrom=now-86400000,validUntil=now+86400000)],
        "smart_receipts":[dict(id=501,merchant="QAStore",timestamp=now,currency="RUB",total=90,transactionId=101,
            fiscalKey="111:222:333",items=[dict(name="QAMilk",quantity=2,unitPrice=45,lineTotal=90,category="Продукты",unit="л")])]
    }
    root=ET.Element("map")
    for k,v in data.items():ET.SubElement(root,"string",name=k).text=json.dumps(v,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")):ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")):
        ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],
        input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    return data

def check_latest_metadata(expected,local_attachment):
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    fields={
        "transactions":[("splitTotal",101),("reimbursementDebtId",102)],
        "debts":[("splitTransactionId",110),("paid",110),("currency",110)],
        "budgets":[("rolloverStartMonth",201),("rolloverLimits",201),("monthlyAllocationChanges",201)],
        "subscriptions":[("intervalCount",301),("priceHistory",301),("priceReviewed",301),("priceNotified",301),("priceObservedAfter",301)],
        "cashback_rules":[("monthlyCap",401),("validFrom",401),("validUntil",401)],
        "smart_receipts":[("merchant",501),("fiscalKey",501),("transactionId",501),("items",501)]
    }
    for key,checks in fields.items():
        rec=root.find("./string[@name='"+key+"']")
        if rec is None:raise AssertionError("Missing portable financial section "+key)
        actual={row["id"]:row for row in json.loads(rec.text)}
        wanted={row["id"]:row for row in expected[key]}
        for field,rowid in checks:
            if actual[rowid].get(field)!=wanted[rowid][field]:
                raise AssertionError("Lost restored financial field "+key+"."+field)
        if key=="transactions":
            row=actual[101]
            if local_attachment:
                assert row.get("note")==wanted[101]["note"] and row.get("receiptUri")==wanted[101]["receiptUri"]
            else:
                assert row.get("note")=="QANote" and not row.get("receiptUri"),"Cloud restore exposed device receipt reference"

def main():
    account_id=os.environ.get("FAMILY_QA_ID","")
    password=os.environ.get("FAMILY_QA_PASSWORD","")
    if not re.fullmatch(r"[a-fA-F0-9]{32}",account_id.replace("-","")) or not password:
        raise AssertionError("Disposable backup QA credentials are not configured")
    passphrase=secrets.token_hex(16)
    wrong=secrets.token_hex(16)
    if wrong==passphrase: raise AssertionError("Synthetic passwords unexpectedly identical")

    adb("install","-g","app/build/outputs/apk/debug/app-debug.apk",timeout=120)
    adb("shell","pm","clear",PKG)
    metadata=seed_latest_metadata()
    start()
    find("ОБЩИЙ БАЛАНС",timeout=35,scrolling=False)
    go_home_and_check(["BackupQA"],1234.56,"backup_seed")
    check_latest_metadata(metadata,True)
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
    check_latest_metadata(metadata,True)
    print("PASS: Wrong passphrase leaves every account and balance unchanged",flush=True)

    open_backup()
    restore(passphrase)
    go_home_and_check(["BackupQA"],1234.56,"backup_restored")
    check_latest_metadata(metadata,False)
    print("PASS: Correct passphrase restored full current financial metadata, never photo references",flush=True)
    open_backup()
    restore(passphrase,local=True)
    go_home_and_check(["BackupQA","BackupAfterQA"],2000.0,"backup_local_safety_restored")
    check_latest_metadata(metadata,True)
    print("PASS: Actual local encrypted safety copy returned full previous ledger and local attachments",flush=True)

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
        result={"name":"family_backup_ui","status":"PASS","detail":"Explicit encrypted upload, wrong password safety, current ledger metadata (split, debts, rollover, cashback limits, subscription/receipt history), local-only attachments, restore/revert, delete, no automatic upload."}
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
