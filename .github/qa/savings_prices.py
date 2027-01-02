"""Price history on actual Android: seeded confirmed receipt text, no photos or server."""
from functional import *
from signed_candidate_upgrade import start, device_day, slow_find, set_field
from datetime import timedelta

APK = "app/build/outputs/apk/debug/app-debug.apk"

def prefs():
    root=ET.fromstring(adb("shell","run-as",PKG,"cat","shared_prefs/vip_finance.xml"))
    return {n.get("name"):n.text if n.tag=="string" else n.get("value") for n in root}

def fixture():
    adb("install","-g",APK,timeout=120)
    adb("shell","pm","clear",PKG)
    now=device_day()
    def entry(id,store,ago,amount,quantity,unit,product):
        return dict(id=id,merchant=store,timestamp=int((now-timedelta(days=ago)).timestamp()*1000)+3600000,currency="RUB",total=amount,items=[dict(name=product,quantity=quantity,unitPrice=amount/quantity,lineTotal=amount,category="Продукты",unit=unit)], fiscalKey="")
    receipts=[entry(101,"QAMarketA",3,50,500,"мл","QACoffee"),entry(102,"QAMarketA",2,120,1,"л","QACoffee"),entry(103,"QAMarketB",1,95,1,"л","QACoffee"),entry(104,"QAMarketB",1,1,1,"шт","QATea")]
    root=ET.Element("map")
    for k,data in dict(accounts=[dict(name="QACard",balance=10000,currency="RUB")],transactions=[],smart_receipts=receipts).items():
        ET.SubElement(root,"string",name=k).text=json.dumps(data,ensure_ascii=False)
    for k,v in (("style","graphite_gold"),("theme","dark"),("currency","RUB")): ET.SubElement(root,"string",name=k).text=v
    for k,v in (("v12_unified_gold_migrated","true"),("auto_backup_enabled","false"),("sms_import_enabled","false")): ET.SubElement(root,"boolean",name=k,value=v)
    adb("shell","run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","-T",f"run-as {PKG} sh -c 'cat > shared_prefs/vip_finance.xml'"],input=ET.tostring(root,encoding="utf-8",xml_declaration=True),check=True)
    start()
    assert_amount("price_start_balance",10000)

def compare():
    fixture()
    before=json.loads(prefs()["smart_receipts"])
    click_menu_tile("Чеки и выписки")
    slow_find("История цен товаров",True)
    tap(slow_find("Открыть историю цен",True))
    field=slow_find("Поиск товара")
    _,nodes=dump()
    fields=[n for n in nodes if n.get("class","").endswith("EditText") and bounds(n)[3]>bounds(n)[1]]
    assert fields,values(nodes)
    search=min(fields,key=lambda n:abs(center(n)[1]-center(field)[1]))
    set_field(search,"QACoffee")
    tap(slow_find("QACoffee · л · RUB",True))
    old=(device_day()-timedelta(days=3)).strftime("%d.%m.%Y")
    recent=(device_day()-timedelta(days=2)).strftime("%d.%m.%Y")
    latest=(device_day()-timedelta(days=1)).strftime("%d.%m.%Y")
    slow_find("QAMarketA · "+recent,True)
    slow_find("₽120,00/л",True)
    trend=slow_find("Изменение с "+old)
    assert ("+20,0%" in trend.get("text","") or "+20.0%" in trend.get("text","")),trend.attrib
    slow_find("QAMarketB · "+latest,True)
    slow_find("₽95,00/л",True)
    slow_find("Ниже всего в последних чеках: QAMarketB",True)
    slow_find("Разница с самой высокой сохранённой ценой: ₽25,00/л",True)
    snap("price_store_savings")
    slow_find(old+" · QAMarketA · ₽100,00/л",True)
    snap("price_weighted_quantity")
    assert json.loads(prefs()["smart_receipts"])==before
    home()
    assert_amount("price_unchanged_balance",10000)
    assert json.loads(prefs().get("transactions","[]"))==[]
    return "Three confirmed purchase receipts, 500 ml at 50 becomes 100/l, 120/l then +20%, latest Store B 95/l vs A 120/l, difference 25; ledger and source data unchanged."

if __name__=="__main__":
    if not test("prices_comparison",compare): raise SystemExit(1)
