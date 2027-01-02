"""Validate in-place upgrade of the previous public release on an isolated emulator."""
from signed_candidate_upgrade import *
from financial_pulse import select_theme
from subscription_stages import select_calendar_day
from menu_layout import menu_nodes, drag, top
from compact_history import open_history, navigate_dock

def home():
    navigate_dock("Главная","ОБЩИЙ БАЛАНС")

def seed_existing_subscription():
    click_menu_tile("Радар подписок")
    click("Добавить")
    seek("Новая подписка")
    edt("Название",0,"QAExistingSub")
    edt("Сумма",1,"75")
    edt("Каждые (число)",2,"3")
    click("Дата списания:",scroll=True)
    select_calendar_day(12)
    click("Применить дату",bottom=True)
    due=((device_day().replace(day=28)+timedelta(days=4)).replace(day=12)).strftime("%d.%m.%Y")
    seek("Дата списания: "+due,scroll=True)
    click("Добавить",bottom=True)
    visible("QAExistingSub")
    obs=" | ".join(values(snap("signed_subscription_before")))
    assert "75,00" in obs and "Каждые 3 мес." in obs and due in obs,obs
    home()
    return due

def verify_subscription(due):
    click_menu_tile("Радар подписок")
    visible("QAExistingSub")
    obs=" | ".join(values(snap("signed_subscription_after")))
    assert "75,00" in obs and "Каждые 3 мес." in obs and due in obs and "QA-Upgrade" in obs,obs
    home()

def configure_menu():
    click("Меню",bottom=True)
    a=menu_nodes("Аналитика")[0]
    x,y=center(a)
    adb("shell","input","swipe",x,y,x,y,1000,timeout=8)
    seek("Готово")
    top()
    src,dst=menu_nodes("Аналитика","Счета и карты")
    drag(src,dst)
    top()
    first,second=menu_nodes("Аналитика","Счета и карты")
    assert (center(first)[1],center(first)[0]) < (center(second)[1],center(second)[0]),(bounds(first),bounds(second))
    click("Готово",bottom=True)
    home()

def verify_menu():
    click("Меню",bottom=True)
    top()
    a,b=menu_nodes("Аналитика","Счета и карты")
    assert (center(a)[1],center(a)[0]) < (center(b)[1],center(b)[0]),(bounds(a),bounds(b))
    snap("signed_menu_order_after")
    from analytics_sankey import find_visible
    find_visible("Общие финансы",True)
    snap("signed_new_family_tile")
    home()


def seed_existing_receipt(day):
    # Build the fixture through the signed 18.6.0 UI (not run-as or injected prefs).
    from savings_receipts import field, visible as receipt_visible
    click_menu_tile("Чеки и выписки")
    field("Текст чека или ручной ввод строк","QAUpgradeMilk 2 x 60.00 120.00")
    tap(receipt_visible("Распознать строки"))
    field("Магазин","QAUpgradeStore")
    field("Дата и время (дд.мм.гггг чч:мм)",day.strftime("%d.%m.%Y")+" 12:00")
    field("Итог чека","120")
    tap(receipt_visible("QAExpense"))
    tap(receipt_visible("Связать с операцией"))
    seek("Подтвердите сохранение")
    click("Подтвердить",bottom=True)
    time.sleep(1)
    verify_receipt("before",already_on_receipts=True)

def verify_receipt(stage,already_on_receipts=False):
    from savings_receipts import visible as receipt_visible
    if not already_on_receipts: click_menu_tile("Чеки и выписки")
    tap(receipt_visible("Сохранённые чеки"))
    receipt_visible("QAUpgradeStore")
    receipt_visible("связан с операцией")
    receipt_visible("QAUpgradeMilk")
    snap("signed_receipt_"+stage)
    tap(receipt_visible("Открыть историю цен"))
    slow_find("QAUpgradeMilk",False)
    snap("signed_price_"+stage)
    home()
    assert_amount("signed_receipt_balance_"+stage,1180)

def signed_upgrade():
    os.environ["VIP_PACED_INPUT"] = "1"
    adb("install","-g",os.environ["PREVIOUS_APK"],timeout=120)
    start()
    # Wait out the first configuration change of the emulator before tapping the old APK.
    time.sleep(8)
    seek("ОБЩИЙ БАЛАНС")
    assert "versionName=18.6.0" in adb("shell","dumpsys","package",PKG)
    new_account("QA-Upgrade",1000)
    # Both entries deliberately share a past calendar date, so a New Year
    # rollover during this UI test cannot split their monthly report.
    day=device_day().replace(day=1)-timedelta(days=1)
    dated_transaction("Доход",300,"QAIncome",day)
    dated_transaction("Расход",120,"QAExpense",day)
    assert_amount("signed_before_update",1180)
    open_history()
    click("Компактный")
    seek("Действия: QAExpense")
    snap("signed_compact_before")
    home()
    select_theme("Royal Sapphire")
    assert_amount("signed_before_update_sapphire",1180)
    due=seed_existing_subscription()
    seed_existing_receipt(day)
    configure_menu()
    assert_amount("signed_before_update_settings",1180)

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
    open_history()
    seek("Действия: QAExpense")
    snap("signed_compact_after")
    seek("QAIncome",scroll=True)
    seek("QAExpense",scroll=True)
    home()
    compare_month(day)
    seek("ROYAL SAPPHIRE")
    assert_amount("signed_after_all_migrations",1180)
    verify_subscription(due)
    verify_receipt("after")
    verify_menu()
    assert_amount("signed_final_balance",1180)
    pkg=adb("shell","dumpsys","package",PKG)
    assert "versionName=18.7.0" in pkg and "versionCode=1870" in pkg
    return "Signed 18.6.0 to 18.7.0 in place; Sapphire, permission, missed push, ledger 1180, report 300/120/180, quarterly subscription, compact history, custom menu order and linked receipt/price retained"

if __name__ == "__main__" and not test("signed_upgrade",signed_upgrade):
    raise SystemExit(1)
