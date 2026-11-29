from pathlib import Path
from zipfile import ZipFile
import copy,hashlib,re,subprocess
root=Path.home()/'Smartisan-OS-Modern'
base=root/'sources/lineage-22.2/prebuilts/extract-tools/common/smali'
old=root/'tmp/r1-shipped-journey-rollup.mQOKitc7/paired-long/long-pair-resume'
canon=Path('/tmp/r1-next-power-rotation.titW8Usg')
hashes={'framework':('b34dceb66b7793f4153c6d76e38d23e675c5f6c961e7818f2e544f483fcdc6fb','19b217f9b02fbff0c92fc75386a3e34fea708598209b0b5abfa1127fe9c78a17'),'services':('52afb60a87a5fe9933aafde771a8666cc8d55db66fd2f6016dbd3b7a375491fd','eee8da53d54021cc5879ce7aacd39ce7c32ae982021f7707a542eb4e8c50ae95')}
def run(jar,*args):subprocess.run(['java','-XX:ActiveProcessorCount=2','-Xmx1300m','-jar',str(base/(jar+'.jar')),*map(str,args)],check=True)
def only(s,needle,rep):assert s.count(needle)==1,needle;return s.replace(needle,rep)
def methods(s):return {m.splitlines()[0].rsplit(' ',1)[-1]:m for m in re.findall(r'(?ms)^\.method .*?^\.end method',s)}
def norm(s):return re.sub(r'^\s*(?:\.line \d+|#.*)\n','',s,flags=re.M)
def abi(s):return dict(re.findall(r'TRANSACTION_(\w+):I = 0x([0-9a-f]+)',s))
w=Path.cwd()
for k,dex,prefix in [('framework','classes4.dex','android/view'),('services','classes3.dex','com/android/server/wm')]:
 a=canon/(k+'-DEX-POWER-ROTATION-REVIEW-ONLY.jar'); b=old/(k+'-DEX-intermediate.jar')
 for f,h in zip((a,b),hashes[k]):assert hashlib.sha256(f.read_bytes()).hexdigest()==h
 za,zb=ZipFile(a),ZipFile(b)
 src=w/('full-'+k);stage=w/('donor-full-'+k);src.mkdir();stage.mkdir()
 inp=w/('input-'+dex);inp.write_bytes(za.read(dex)); include='IR1ScrollCaptureLease' if k=='framework' else 'R1WindowLeaseFactory'
 run('baksmali','disassemble','-j',2,'-a',35,inp,'-o',src)
 don=w/('donor-'+dex);don.write_bytes(zb.read(dex))
 native=stage/prefix
 if k=='framework':
  classes=['IWindowManager','IWindowManager$Default','IWindowManager$Stub','IWindowManager$Stub$Proxy','IR1ScrollCaptureLease','IR1ScrollCaptureLease$Default','IR1ScrollCaptureLease$Stub','IR1ScrollCaptureLease$Stub$Proxy']
 else:
  classes=['WindowManagerService','R1WindowLeaseFactory','R1WindowLeaseFactory$Lease','R1WindowLeaseFactory$$ExternalSyntheticLambda0','R1WindowLeaseFactory$$ExternalSyntheticLambda1','R1WindowLeaseFactory$Lease$$ExternalSyntheticLambda0']
 run('baksmali','disassemble','-j',2,'-a',35,'--classes',','.join('L'+prefix+'/'+c+';' for c in classes),don,'-o',stage)
 target=src/prefix; scoped=[]
 if k=='framework':
  for c in classes:
   fn=target/(c+'.smali'); text=(native/fn.name).read_text()
   if fn.exists():
    oldt=fn.read_text()
    a1,b1=methods(oldt),methods(text)
    assert not(set(a1)-set(b1))
    changed={m for m in a1 if norm(a1[m])!=norm(b1[m])}
    assert changed==({'getDefaultTransactionName(I)Ljava/lang/String;','getMaxTransactionId()I','onTransact(ILandroid/os/Parcel;Landroid/os/Parcel;I)Z'} if c.endswith('$Stub') else set()),(c,changed)
    if c.endswith('$Stub'):
     af,bf=abi(oldt),abi(text)
     assert len(af)==155 and bf=={**af,'requestR1ScrollCapture':'9c'}
   fn.write_text(text);scoped.append(c)
 else:
  f='Lcom/android/server/wm/R1WindowLeaseFactory;'
  t=prefix.split('/')[-1]
  wm='Lcom/android/server/wm/'
  signature='('+wm+'DisplayContent;'+wm+'WindowState;)V'
  for c in classes[1:]:
   fn=target/(c+'.smali');assert not fn.exists()
   fn.write_bytes((native/fn.name).read_bytes());scoped.append(c)
  for c in ['WindowManagerService','WindowState','DisplayContent']:
   fn=target/(c+'.smali'); content=fn.read_text(); orig=methods(content)
   sig=next(m for m in orig if m.startswith({'WindowManagerService':'addWindow(','WindowState':'setSecureLocked(','DisplayContent':'updateFocusedWindowLocked('}[c]))
   m=orig[sig]
   if c=='WindowManagerService':
    line='    invoke-virtual {v6}, '+wm+'WindowState;->initAppOpsState()V'
    ins='    invoke-virtual {v6}, '+wm+'WindowState;->isSecureLocked()Z\n    move-result v3\n    if-eqz v3, :r1_secure_skip\n    invoke-static {v15, v6}, '+f+'->secureTransition'+signature+'\n    :r1_secure_skip\n'
   elif c=='WindowState':
    line='    .registers 7\n'
    ins='\n    if-eqz p1, :r1_secure_skip\n    invoke-virtual {p0}, '+wm+'WindowContainer;->getDisplayContent()'+wm+'DisplayContent;\n    move-result-object v0\n    invoke-static {v0, p0}, '+f+'->secureTransition'+signature+'\n    :r1_secure_skip\n'
    m=only(m,line,line+ins);line=None
   else:
    line='    iput-object v0, p0, '+wm+'DisplayContent;->mCurrentFocus:'+wm+'WindowState;'
    ins='    invoke-static {p0, v0}, '+f+'->focusChanged'+signature+'\n'
   if line:m=only(m,line,ins+line)
   content=only(content,orig[sig],m)
   if c=='WindowManagerService':
    extra=[v for key,v in methods((native/fn.name).read_text()).items() if key.startswith('requestR1ScrollCapture(')]
    assert len(extra)==1
    content+='\n'+extra[0]+'\n'
   fn.write_text(content);scoped.append(c)
 print(k,'scope',scoped,flush=True)
 out=w/('review-'+k+'.dex');run('smali','assemble','-j',2,'-a',35,src,'-o',out)
 with ZipFile(w/('isolated-'+k+'.jar'),'x') as z:
  for i in za.infolist():z.writestr(copy.copy(i),out.read_bytes() if i.filename==dex else za.read(i))
 with ZipFile(w/('isolated-'+k+'.jar')) as z:assert z.testzip() is None and [n for n in z.namelist() if z.read(n)!=za.read(n)]==[dex]
