"""Rebase only authored WM check/foreground-epoch operations onto exact c224 owners."""
from pathlib import Path
import sys,re
leaf,out=map(Path,sys.argv[1:])
old=leaf/'v29-services-anchors/stock-selected'
compiled=leaf/'v29-services-anchors/javac-modified/readback'
wm='com/android/server/wm/'
user='com/android/server/am/UserController.smali'
def mdict(text):
 return {n:body for n,body in re.findall(r'(?ms)^\.method ([^\n]+)\n(.*?)^\.end method\n',text)}
def fragment(t,n):
 matches=[(m,b) for m,b in mdict(t).items() if m.split(' ')[-1].split('(')[0]==n]
 assert len(matches)==1,(n,len(matches))
 m,b=matches[0]
 return '.method '+m+'\n'+b+'.end method\n'
def one(s,a,b):
 assert s.count(a)==1,a
 return s.replace(a,b,1)
def dst(shard,k):
 p=out/'changed'/shard/k
 assert not p.exists()
 p.parent.mkdir(parents=True,exist_ok=True)
 return p
for t in ('WindowManagerInternal','WindowManagerService$LocalService'):
 rel=wm+t+'.smali'; exact=(old/'classes3.dex.d'/rel).read_text()
 methodNames=['isR1TileConsentWindowFocused','isR1TileEditorShadeFocused']
 if t.endswith('$LocalService'):
  new=(out/'priority-readback'/rel).read_text()
  field='.field private static final R1_TILE_DIALOG:Landroid/content/ComponentName;'
  assert field in new and field not in exact
  exact=one(exact,'# instance fields\n','# static fields\n'+field+'\n\n\n# instance fields\n')
  methodNames+=['<clinit>']
  for m in methodNames[:2]:
   b=fragment(new,m)
   assert b.count('boostPriorityForLockedSection()V')==b.count('monitor-enter')==1
   assert b.count('resetPriorityAfterLockedSection()V')==b.count('monitor-exit')
 else:
  new=(compiled/rel).read_text()
 mda=mdict(exact)
 final=exact+'\n'+'\n'.join(fragment(new,m) for m in methodNames)
 assert all(mdict(final)[m]==v for m,v in mda.items())
 assert len(mdict(final))==len(mda)+len(methodNames)
 dst('classes3.dex',rel).write_text(final)
cs='Lcom/android/server/am/UserController;'
epoch='Lcom/android/server/am/R1TileForegroundEpoch;'
src=(old/'classes.dex.d'/user).read_text()
helper=fragment((compiled/user).read_text(),'r1PublishStableTileOwner')
expected='''setInitialConfig continueStartUserInternal switchUser endUserSwitch'''.split()
mnt=mdict(src)
for m in expected:
 a=fragment(src,m)
 if m=='setInitialConfig':
  b=one(a,'    .line 494\n    return-void','    .line 494\n    invoke-direct {p0}, '+cs+'->r1PublishStableTileOwner()V\n\n    return-void')
 elif m=='continueStartUserInternal':
  line='    iput v11, v0, '+cs+'->mCurrentUserId:I'
  b=one(a,line,'    invoke-static {}, '+cs+'->r1InvalidateTileEpoch()V\n\n'+line)
  assert a.index('monitor-enter v4')<a.index(line)
 elif m=='switchUser':
  line='    :cond_f6\n    iput p1, p0, '+cs+'->mTargetUserId:I'
  b=one(a,line,'    :cond_f6\n    invoke-static {}, '+cs+'->r1InvalidateTileEpoch()V\n\n    iput p1, p0, '+cs+'->mTargetUserId:I')
  assert a.index('monitor-enter v4')<a.index(line) if 'monitor-enter v4' in a else a.index('monitor-enter')<a.index(line)
 else:
  b=one(a,'    if-eq v1, v2, :cond_2d','    if-eq v1, v2, :r1_settled_owner')
  b=one(b,'    .line 2381\n    :cond_2d','    goto :cond_2d\n\n    :r1_settled_owner\n    invoke-direct {p0}, '+cs+'->r1PublishStableTileOwner()V\n\n    .line 2381\n    :cond_2d')
 src=one(src,a,b)
src+='\n'+helper+f'''
.method private static r1InvalidateTileEpoch()V
    .registers 1
    invoke-static {{}}, {epoch}->productOptIn()Z
    move-result v0
    if-eqz v0, :closed
    invoke-static {{}}, {epoch}->system(){epoch}
    move-result-object v0
    invoke-virtual {{v0}}, {epoch}->switching()V
    :closed
    return-void
.end method
'''
new=mdict(src)
expected=set(expected)|{'r1PublishStableTileOwner','r1InvalidateTileEpoch'}
delta={m.split(' ')[-1].split('(')[0] for m in new.keys()|mnt.keys() if new.get(m)!=mnt.get(m)}
assert delta==expected,delta
dst('classes.dex',user).write_text(src)
print('PASS exact original WM base+local append and tracked real UserController method owners; no broader changes')
