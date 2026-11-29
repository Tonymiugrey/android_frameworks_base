"""Verify exact candidate paired DEXes with the known loader context and just the new framework implementation."""
from pathlib import Path
from collections import Counter
import csv,hashlib,os,re,shlex,subprocess,sys
q=Path(__file__).resolve().parent
root=Path(sys.argv[1]).resolve()
w=root/'tmp/r1-shipped-journey-rollup.mQOKitc7/paired-long'
app=Path(sys.argv[2]).resolve()
assert app.is_file()
out=Path(sys.argv[3]).resolve(); assert out.parent.is_dir()
fw=Path(sys.argv[5]).resolve()
sv=Path(sys.argv[6]).resolve()
ref=root/'tmp/r1-shipped-threefix.AHqnQFLv/joint-final/art.log'
argv=shlex.split(ref.open().readline().split('dex2oat.cc:3167 ')[1])
plan=root/'tmp/r1-independent-qa-20261123/joint-v3-5e4a/loader-plan.tsv'
sha=lambda p:hashlib.file_digest(p.open('rb'),'sha256').hexdigest()
assert sha(plan)=='72c5c516bd3507d2822e3c464bc2e36e141222e588bc815de5e1ee2022cf2dba'
rows=list(csv.DictReader(plan.open(),delimiter='\t'));assert len(rows)==48
cause=[s for s in argv if s.startswith('-Xbootclasspath:')]
assert len(cause)==1
bc=list(map(Path,cause[0].split(':')[1:]))
cl=next(s for s in argv if s.startswith('--class-loader-context='))
sc=list(map(Path,re.findall(r'PCL\[([^\]]+\.jar)\]',cl)))
assert len(bc)==44 and len(sc)==4
assert all(sha(p)==r['sha256'] for p,r in zip(bc+sc,rows))
old_fw=[p for p in bc if p.name=='framework.jar'];assert len(old_fw)==1
assert sha(old_fw[0])=='33ff4ec4aad2701709c6638705ab92d7fdc1fc964ec3456edeee3abd4b0a3ca7'
assert fw.is_file() and sv.is_file() and '--abort-on-hard-verifier-error' in argv
assert sha(app)==sys.argv[4] and re.fullmatch(r'[0-9a-f]{64}',sys.argv[4])
boot='-Xbootclasspath:'+':'.join(map(str,[fw if p==old_fw[0] else p for p in bc]))
product=root/'sources/lineage-22.2/out/target/product/trident/obj/PACKAGING/target_files_intermediates/lineage_trident-target_files/SYSTEM'
provider=product/'framework/com.android.location.provider.jar'
c=product/'etc/classpaths/systemserverclasspath.pb'
assert provider.is_file() and c.read_bytes().index(b'com.android.location.provider.jar') < c.read_bytes().index(b'/framework/services.jar')
rt=Path(next(x.split('=',1)[1] for x in argv if x.startswith('--android-root=')))
base_logs=(w.parent/'paired-source/module-art/baseline/art.log',Path('/tmp/r1-native-overlimit.CryL08Nr/proof/art.log'))
assert all(x.is_file() for x in base_logs)
def soft(p):
 s='Soft verification failures in '
 return Counter(x.split(s,1)[1].strip() for x in p.read_text().splitlines() if s in x)
print('paired native framework',sha(fw),'services',sha(sv),'app',sha(app),flush=True)
code=0
for artifact,label,base_log in zip((sv,app),('system_server','SystemUI'),base_logs):
 d=out/('strict-'+label);d.mkdir(exist_ok=False)
 # Preserve the runtime's logical filenames in Xbootclasspath-locations; only switch actual bytes.
 args=['taskset','-c','4','nice','-n','10']+[boot if x==cause[0] else ('--dex-file='+str(artifact)) if x.startswith('--dex-file=') else ('--oat-file='+str(d/'review.odex')) if x.startswith('--oat-file=') else ('--class-loader-context=PCL['+str(provider)+']') if x==cl and label=='system_server' else x for x in argv]
 env=dict(os.environ,ANDROID_ROOT=str(rt),ANDROID_DATA=str(d),TMPDIR=str(d),ANDROID_TZDATA_ROOT=str(rt/'com.android.tzdata'),ANDROID_I18N_ROOT=str(rt/'com.android.i18n'),LD_LIBRARY_PATH=str(rt/'lib64'))
 log=d/'art.log'
 with log.open('x') as f:
  rc=subprocess.run(args,env=env,stdout=f,stderr=subprocess.STDOUT).returncode
 a,b=soft(base_log),soft(log);new=b-a
 print(label,'exit',rc,'soft',sum(a.values()),'→',sum(b.values()),'new',dict(new),'removed',dict(a-b),flush=True)
 if rc or new:code=1
sys.exit(code)
