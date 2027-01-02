"""The manifest must never send private photos, ledger or PINs through Android Auto Backup."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2] / "app/src/main"
NS = "{http://schemas.android.com/apk/res/android}"
DOMAINS = {"root", "file", "database", "sharedpref", "external",
           "device_root", "device_file", "device_database", "device_sharedpref"}

class BackupPrivacyTest(unittest.TestCase):
    def all_domains_excluded(self, node):
        self.assertIsNotNone(node)
        self.assertEqual(DOMAINS, {e.attrib["domain"] for e in node.findall("exclude") if e.attrib["path"] == "."})
        self.assertFalse(node.findall("include"))

    def test_explicit_encrypted_backup_only(self):
        app = ET.parse(ROOT / "AndroidManifest.xml").find("application")
        self.assertEqual(app.attrib[NS + "allowBackup"], "false")
        self.assertEqual(app.attrib[NS + "fullBackupContent"], "@xml/backup_rules")
        self.assertEqual(app.attrib[NS + "dataExtractionRules"], "@xml/data_extraction_rules")
        legacy = ET.parse(ROOT / "res/xml/backup_rules.xml").getroot()
        self.all_domains_excluded(legacy)
        modern = ET.parse(ROOT / "res/xml/data_extraction_rules.xml").getroot()
        self.all_domains_excluded(modern.find("cloud-backup"))
        self.all_domains_excluded(modern.find("device-transfer"))

if __name__ == "__main__":
    unittest.main()
