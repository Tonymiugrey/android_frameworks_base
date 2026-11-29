import sys, re, struct as S, zipfile as Z
from pathlib import Path
from collections import defaultdict, deque
base = Path.home()/'Smartisan-OS-Modern'
live = base/'sources/build-state/trident/runs/20261122-r1-stock-ui-pins/restart-headroom/verify'
F = base/'sources/lineage-22.2/out/target/product/trident/obj/PACKAGING/target_files_intermediates/lineage_trident-target_files'
U=['?']*256
for n in [0x00,0x01,0x04,0x07,*range(0x0a,0x13),0x1d,0x1e,0x21,0x27,0x28,*range(0x7b,0x90),*range(0xb0,0xd0)]: U[n]=1
for n in [0x02,0x05,0x08,0x13,0x15,0x16,0x19,0x1a,0x1c,0x1f,0x20,0x22,0x23,0x29,*range(0x2d,0x3e),*range(0x44,0x6e),*range(0x90,0xb0),*range(0xd0,0xe3),0xfe,0xff]: U[n]=2
for n in [0x03,0x06,0x09,0x14,0x17,0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c,*range(0x6e,0x73),*range(0x74,0x79),0xfc,0xfd]: U[n]=3
U[0xfa]=U[0xfb]=4; U[0x18]=5
class D:
 def __init__(self,data):
  self.d=data; assert data.startswith(b'dex\n'), data[:8]
  u=self.u; h=[u(off) for off in range(56,104,4)]
  ns,so,nt,to,np,po,nf,fo,nm,mo,nc,co=h
  self.strings=[self.readstr(u(so+4*i)) for i in range(ns)]
  self.t=[self.strings[u(to+4*i)] for i in range(nt)]
  self.proto=[]
  for i in range(np):
   _,ret,par=S.unpack_from('<III',data,po+12*i)
   types='' if not par else ''.join(self.t[S.unpack_from('<H',data,par+4+2*k)[0]] for k in range(u(par)))
   self.proto.append('('+types+')'+self.t[ret])
  self.f=[]
  for i in range(nf):
   cl,typ,name=S.unpack_from('<HHI',data,fo+8*i)
   self.f.append((self.t[cl],self.strings[name],self.t[typ]))
  self.m=[]
  for i in range(nm):
   cl,prot,name=S.unpack_from('<HHI',data,mo+8*i)
   self.m.append((self.t[cl],self.strings[name],self.proto[prot]))
  self.cl={}
  for i in range(nc):
   c,flags,parent,ifs,source,annot,off,_=S.unpack_from('<8I',data,co+32*i)
   up=[] if parent==0xffffffff else [self.t[parent]]
   if ifs: up.extend(self.t[S.unpack_from('<H',data,ifs+4+2*k)[0]] for k in range(u(ifs)))
   fields={}; methods={}
   if off:
    info=[]
    for j in range(4):
     n,off=self.b(off); info.append(n)
    for j,n in enumerate(info):
     m=0
     for k in range(n):
      diff,off=self.b(off); flag,off=self.b(off); m+=diff
      if j<2: fields[self.f[m][1:]]=flag
      else:
       code,off=self.b(off); methods[self.m[m][1:]]=(flag,code)
   self.cl[self.t[c]]=(tuple(up),fields,methods)
 def u(self,off): return S.unpack_from('<I',self.d,off)[0]
 def b(self,off):
  n=0;s=0
  while True:
   k=self.d[off];off+=1;n+=(k&127)<<s;s+=7
   if not k&128:return n,off
 def readstr(self,off):
  _,o=self.b(off)
  return self.d[o:self.d.index(0,o)].decode('utf-8','replace')
 def refs(self,c,code):
  if not code:return
  n=self.u(code+12); a=S.unpack_from('<'+str(n)+'H',self.d,code+16); i=0
  while i<n:
   op=a[i]&255
   if not op and a[i]:
    ident=a[i]
    if ident==0x100: w=4+2*a[i+1]
    elif ident==0x200:w=2+4*a[i+1]
    elif ident==0x300:w=4+(a[i+1]*(a[i+2]+(a[i+3]<<16))+1)//2
    else:raise ValueError((c,code,i,hex(ident)))
   else:w=U[op]
   if not isinstance(w,int) or i+w>n:raise ValueError((c,code,i,hex(op),w,n))
   ix=a[i+1] if w>1 else 0
   if 0x52<=op<=0x6d:yield 'F',self.f[ix]
   if op in [*range(0x6e,0x73),*range(0x74,0x79),0xfa,0xfb]:yield 'M',self.m[ix]
   if op in [0x1c,0x1f,0x20,0x22,0x23,0x24,0x25]:yield ('N' if op==0x22 else 'T'), self.t[ix]
   i+=w
def read(p):
 with Z.ZipFile(p) as z:
  return [D(z.read(n)) for n in z.namelist() if re.fullmatch(r'classes(?:\d+)?\.dex',n)]

base=Path(sys.argv[1])
o=Path(sys.argv[2])
oldp=base/'tmp/r1-systemui-first-window-astra/step-power-location/single-a'
prefix='Lcom/android/systemui/'
storage=prefix+'usb/StorageNotification;'
infl=prefix+'statusbar/notification/NotificationInflater;'
button=prefix+'r1/R1UsbEjectNotification;'
changed={storage:{'buildUnmountPendingIntent','onVolumeMounted'},infl:{'canReapplyRemoteView'}}
def refs(d,c,m):
 return list(d.refs(c,d.cl[c][2][m][1]))
p=D((oldp/'systemui-first-window-step2.dex').read_bytes())
cur=D((o/'systemui-first-window-usb-seams.dex').read_bytes())
assert set(cur.cl)==set(p.cl)|set(changed)|{button}
for c in p.cl.keys():
 a=oldp/'decoded'/f'{c[1:-1]}.smali'
 b=o/'decoded'/f'{c[1:-1]}.smali'
 assert a.read_bytes()==b.read_bytes(),c
pkg=base/'sources/build-state/trident/runs/20261122-r1-stock-ui-pins/restart-headroom/verify/SystemUI.apk'
ds=read(pkg)
assert len(ds)==5
by_class={c:d for d in ds for c in d.cl}
for c,methods in changed.items():
 d=by_class[c]
 assert set(d.cl[c][2])==set(cur.cl[c][2])
 for m in d.cl[c][2]:
  if m[0] not in methods:
   assert refs(d,c,m)==refs(cur,c,m),(c,m)
by_class.update({c:cur for c in cur.cl})
banned={'new_SmartisanButtonStyle', 'createSmartisanButtonStyle', 'isAutoExitPowerSaveMode','isReapplyDisallowed'}
for c,d in by_class.items():
 for m in d.cl[c][2]:
  for k,r in refs(d,c,m):
   assert k!='M' or r[1] not in banned,(c,m,r)
def txt(c,n):
 view=(o/'decoded'/f'{c[1:-1]}.smali').read_text()
 p=r'^\.method (?:[^\n ]+ )*'+re.escape(n)+r'\([^\n]*\n.*?^\.end method'
 return re.search(p,view,re.M|re.S)[0]
m=txt(storage,'onVolumeMounted')
for needle in ('R1UsbEjectNotification;->build','R1UsbEjectNotification;->usbTitle',
               '->buildBrowsePendingIntent(', '->setContentIntent', '->isUsb()Z'):
 assert needle in m,needle
for needle in ('StorageUnmountReceiver','0x14000000','UserHandle;->CURRENT', 'android.os.storage.extra.VOLUME_ID'):
 assert needle in txt(storage,'buildUnmountPendingIntent'),needle
assert 'com.smartisanos.filemanager' in txt(storage,'buildBrowsePendingIntent')
assert 'RemoteViews;->hasFlags(I)Z' in txt(infl,'canReapplyRemoteView')
assert '->setVisibility(' in txt(storage,'buildNotificationBuilder')
prod=base/'sources/lineage-22.2/out/target/product/trident/obj/PACKAGING/target_files_intermediates/lineage_trident-target_files/SYSTEM/framework/framework.jar'
f={c:i for d in read(prod) for c,i in d.cl.items()}
for c,member in [('Landroid/widget/RemoteViews;',('hasFlags','(I)Z')),
                 ('Landroid/widget/RemoteViews;',('addFlags','(I)V')),
                 ('Landroid/app/PendingIntent;',('isImmutable','()Z'))]:
 assert member in f[c][2]
print('PASS effective 5 DEX: no old notification factory, obsolete reapply or OEM automatic battery-exit call.')
print('PASS scoped kind branches + exact Settings receiver/current user/immutable + unchanged browser packet/stable prior overlay.')

