from functional import *
def dismiss_update():
    _,nodes=dump()
    if match(nodes,"Позже"):click("Позже")
def start_app():
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.SplashActivity")
    time.sleep(6)
    dismiss_update()
    seek("ОБЩИЙ БАЛАНС")
def version():
    s=adb("shell","dumpsys","package",PKG)
    return re.search(r"versionName=([^\s]+)",s).group(1)
def prepare():
    assert version()=="14.0.0",version()
    start_app()
    new_account("QAUpgrade",1000)
    dismiss_update()
    new_transaction("Доход",300,"QAIncome")
    new_transaction("Расход",120,"QAExpense")
    assert_amount("before_upgrade_balance",1180)
    return "Signed 14.0.0 installed with synthetic account, two operations and balance 1180"

def download_new():
    for i in range(90):
        p=subprocess.run(["gh","release","download","v15.0.0","--pattern","VIP-Finance.apk","--output","new.apk","--clobber"],capture_output=True,text=True,timeout=90)
        if p.returncode==0:
            print("Public release 15.0.0 asset downloaded",flush=True)
            return
        print("Waiting for release",i,p.stderr[:200],flush=True)
        time.sleep(7)
    raise RuntimeError("Public release did not become available")

def update_offer():
    dismiss_update()
    click("Меню",bottom=True)
    click("Обновление приложения",scroll=True)
    for i in range(15):
        _,nodes=dump()
        if match(nodes,"Доступна новая версия 15.0.0"):
            snap("in_app_update_available")
            click("Позже")
            return "Old app detected 15.0.0 using its own GitHub release updater"
        if match(nodes,"Не удалось обновить") or match(nodes,"Установлена актуальная версия"):
            snap("in_app_update_unavailable")
            raise RuntimeError("Updater did not show new version: "+" ".join(values(nodes))[:1000])
        time.sleep(1)
    raise RuntimeError("No update offer appeared")

def upgrade():
    # This is Android's actual update-in-place install, using the public signed APK.
    # Do not uninstall or clear app data.
    install=adb("install","-r","new.apk",timeout=150)
    print("INSTALL RESULT",install,flush=True)
    assert "Success" in install,install
    assert version()=="15.0.0",version()
    start_app()
    assert_amount("after_update_balance",1180)
    click("Операции",bottom=True)
    seek("QAIncome",scroll=True)
    nodes=snap("preserved_operations_after_update")
    ui=" | ".join(values(nodes))
    assert "QAIncome" in ui and "QAExpense" in ui,ui
    home()
    click("Меню",bottom=True)
    seek("Установлена версия 15.0.0",scroll=True)
    snap("installed_version_15")
    return "Android accepted public signed 15.0.0 over 14.0.0; both entries and 1180 balance preserved"
try:
    if test("old_version_and_data",prepare):
        download_new()
        test("updater_sees_new_version",update_offer)
        # Even if GitHub is unavailable within the emulator, independently verify actual signed upgrade.
        try:
            dismiss_update()
            adb("shell","input","keyevent",4)
        except Exception: pass
        test("real_signed_upgrade",upgrade)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
