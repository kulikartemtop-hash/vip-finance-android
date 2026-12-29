from functional import *
import sys

def seed_legacy():
    new_account("QAA",1000)
    new_account("QAB",500)
    new_transaction("Доход",345,"QALegacyIncome")
    assert_amount("legacy_initial",1845)
    new_account("QAA",100)  # intentionally allowed only by the old APK
    assert_amount("legacy_duplicate_seeded",1945)
    return "Old schema with 3 accounts including a duplicate and 1 income"

def verify_upgrade():
    assert_amount("migration_capital_preserved",1945)
    click("Операции",bottom=True)
    seek("QALegacyIncome")
    snap("migration_history")
    home()
    click("Меню",bottom=True)
    click("Счета",scroll=True)
    seek("QAA",scroll=True)
    assert_amount("migration_original_account",1345)
    seek("QAA (2)",scroll=True)
    assert_amount("migration_renamed_account",100)
    seek("QAB",scroll=True)
    assert_amount("migration_other_account",500)
    home()
    new_transaction("Расход",45,"QAAfterUpgrade")
    assert_amount("migration_post_upgrade_write",1900)
    return "Legacy duplicate repaired with preserved total and history, schema upgraded, new transaction persisted"

try:
    if test("launch",launch):
        test("seed_legacy" if sys.argv[1]=="seed" else "verify_upgrade",seed_legacy if sys.argv[1]=="seed" else verify_upgrade)
finally:
    (OUT/"results.json").write_text(json.dumps(RESULTS,ensure_ascii=False,indent=2))
    print("FINAL_RESULTS "+json.dumps(RESULTS,ensure_ascii=False),flush=True)
    if not RESULTS or any(r["status"]!="PASS" for r in RESULTS): raise SystemExit(1)
