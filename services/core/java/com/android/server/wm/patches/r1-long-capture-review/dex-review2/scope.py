from pathlib import Path
import re
sets={
'framework':({'IWindowManager','IWindowManager$Default','IWindowManager$Stub','IWindowManager$Stub$Proxy'},{'IR1ScrollCaptureLease','IR1ScrollCaptureLease$Default','IR1ScrollCaptureLease$Stub','IR1ScrollCaptureLease$Stub$Proxy'}),
'services':({'WindowManagerService','WindowState','DisplayContent'},{'R1WindowLeaseFactory','R1WindowLeaseFactory$Lease','R1WindowLeaseFactory$$ExternalSyntheticLambda0','R1WindowLeaseFactory$$ExternalSyntheticLambda1','R1WindowLeaseFactory$Lease$$ExternalSyntheticLambda0'})}
def grab(root):return {p.relative_to(root):p.read_text() for p in root.rglob('*.smali')}
def norm(s):return re.sub(r'(?m)^(\.field [^=\n]+:(?:Z|I)) = (?:false|0x0)$',r'\1',s)
def methods(s):return {m.splitlines()[0].rsplit(' ',1)[-1]:m for m in re.findall(r'(?ms)^\.method .*?^\.end method',s)}
for k,(changed,added) in sets.items():
 x,y=map(grab,map(Path,['original-'+k,'readback-'+k]))
 assert not x.keys()-y.keys() and {p.stem for p in y.keys()-x.keys()}==added
 differences={p for p in x if norm(x[p])!=norm(y[p])}
 assert {p.stem for p in differences}==changed,differences
 print(k,len(x),'original owners;',sum(x[p]!=y[p] for p in x if p not in differences),'non-owners default false/0 encoding only;',len(x)-len(differences),'non-owners semantically identical')
 if k=='services':
  for p in differences:
   a,b=map(methods,(x[p],y[p]))
   expected={'WindowManagerService':'addWindow(','WindowState':'setSecureLocked(','DisplayContent':'updateFocusedWindowLocked('}[p.stem]
   assert not a.keys()-b.keys()
   dif={m for m in a if a[m]!=b[m]};assert len(dif)==1 and next(iter(dif)).startswith(expected),dif
   assert {s.split('(')[0] for s in b.keys()-a.keys()}==({'requestR1ScrollCapture'} if p.stem=='WindowManagerService' else set())
   q=b[next(iter(dif))]
   if p.stem=='DisplayContent':assert q.index('->focusChanged(')<q.index('->mCurrentFocus:') or q.index('->focusChanged(')<q.index('->r1OnFocusChanged()V')
   print(p.stem,'only',next(iter(dif)),'and new',set(b)-set(a))
 else:
  p=next(p for p in differences if p.stem=='IWindowManager$Stub')
  get=lambda s:dict(re.findall(r'TRANSACTION_(\w+):I = 0x([0-9a-f]+)',s))
  a,b=get(x[p]),get(y[p]);assert len(a)==155 and b=={**a,'requestR1ScrollCapture':'9c'}
print('PASS normalization scope, registered owner, retained existing transaction map')
