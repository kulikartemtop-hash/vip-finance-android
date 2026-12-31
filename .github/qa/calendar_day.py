"""Calendar day card stage 5: real Android checks in three premium themes."""
from functional import *
from subscription_stages import seed,visible

def theme(title,hero):
    home()
    click("Настройки")
    seek("ЦВЕТОВОЙ СТИЛЬ")
    click(title)
    seek("Выбрана: "+title)
    click("Закрыть")
    seek(hero)

def card(theme_title,hero):
    theme(theme_title,hero)
    click_menu_tile("Календарь")
    click("Следующий")
    click("5")
    visible("ВЫБРАННЫЙ ДЕНЬ")
    visible("QAPlus")
    ns=snap("calendar_day_"+hero.lower().replace(" ","_"))
    obs=" | ".join(values(ns))
    assert "QAPlus" in obs and "125,00" in obs and "Подписка • запланировано" in obs,obs
    # All actions must be visible and work without the bottom dock intercepting.
    for action,dialog in (("Добавить расход","Новый расход"),("Добавить доход","Новый доход"),("Добавить напоминание","Новое напоминание")):
        # A partial button at y=1748 is covered by the floating dock on 1920px screens.
        n=visible(action, max_y=1550)
        assert bounds(n)[3]<1700
        tap(n)
        seek(dialog)
        snap("calendar_action_"+hero.lower().replace(" ","_")+"_"+{"Добавить расход":"expense","Добавить доход":"income","Добавить напоминание":"reminder"}[action])
        click("Отмена",bottom=True)
        visible("ВЫБРАННЫЙ ДЕНЬ")
        # Selected day remains after dismissing the modal.
        visible("QAPlus")
    # Select a different day and validate empty state.
    for _ in range(5): adb("shell","input","swipe",540,600,540,1300,400)
    click("7")
    visible("ВЫБРАННЫЙ ДЕНЬ")
    visible("На этот день ничего не запланировано.")
    visible("Добавить напоминание")
    snap("calendar_day_empty_"+hero.lower().replace(" ","_"))
    home()
    assert_amount("calendar_day_actual_balance_"+hero.lower().replace(" ","_"),1000)
    return "Themed day card rendered, subscription remains, all three actions open and cancel, date selection and actual balance unchanged"

if __name__=="__main__":
    try:
        if test("calendar_seed",seed):
            for t,h in (("Graphite Gold","GRAPHITE GOLD"),("Royal Sapphire","ROYAL SAPPHIRE"),("Titanium Carbon","TITANIUM CARBON")):
                test("calendar_day_"+h.replace(" ","_"),lambda t=t,h=h:card(t,h))
    finally:
        (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
        if len(RESULTS)!=4 or any(r["status"]!="PASS" for r in RESULTS):raise SystemExit(1)
