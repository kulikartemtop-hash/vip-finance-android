"""Supply a fresh synthetic account to the actual Android backup scenario."""
from family_ui import register, OUT
import subprocess,os,sys
def main():
    uid,pw,_ = register()
    env=dict(os.environ,FAMILY_QA_ID=uid,FAMILY_QA_PASSWORD=pw)
    return subprocess.run([sys.executable,"-u",".github/qa/family_backup_ui.py"],env=env,check=False).returncode
if __name__=="__main__":raise SystemExit(main())
