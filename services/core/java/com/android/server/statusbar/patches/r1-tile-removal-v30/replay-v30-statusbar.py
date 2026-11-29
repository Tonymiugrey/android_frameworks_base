"""Keep the production R8 StatusBarManagerService, replacing exact hooks only."""
from pathlib import Path
import re,sys
leaf,out=map(Path,sys.argv[1:])
o=leaf/'v29-services-anchors/stock-selected/classes2.dex.d/com/android/server/statusbar'
n=leaf/'v30-statusbar-native-offer-ref/readback/com/android/server/statusbar'
a='StatusBarManagerService'
f=a+'.smali'; old=(o/f).read_text(); new=(n/f).read_text()
desc='Lcom/android/server/statusbar/'+a+';'
d=out/'changed/classes2.dex/com/android/server/statusbar'
d.mkdir(parents=True,exist_ok=True)
def mdict(s):
 return {name:body for name,body in re.findall(r'(?ms)^\.method ([^\n]+)\n(.*?)^\.end method\n',s)}
def method(s, key):
 matches=[k for k in mdict(s) if k.split(' ')[-1].startswith(key+'(')]
 assert len(matches)==1,(key,matches)
 k=matches[0]
 return '.method '+k+'\n'+mdict(s)[k]+'.end method\n'
def one(s,a,b):
 assert s.count(a)==1,(s.count(a),a)
 return s.replace(a,b,1)
original=mdict(old)
fields=re.findall(r'(?m)^\.field .* mR1\S+$',new)
assert len(fields)==4
pos=old.index('# instance fields\n')+len('# instance fields\n')
total=old[:pos]+'\n'.join(fields)+'\n\n'+old[pos:]
innerNeed={'-$$Nest$fgetmR1BarOccurrence','-$$Nest$fgetmR1RegistrationLock','-$$Nest$fgetmR1Tiles',
           '-$$Nest$fputmR1BarOccurrence','-$$Nest$fputmR1BarUid'}
for b in sorted(innerNeed|{'r1OfferNativeTile','r1SetAndWatchExistingBar','registerR1TileRequestHost'}):
 total+='\n'+method(new,b)
style='.method public constructor <init>(Landroid/content/Context;)V'
a0=method(old,'<init>'); b0=method(new,'<init>')
assert a0.startswith(style) and b0.startswith(style)
anchor='    iput-object v0, p0, '+desc+'->mHandler:Landroid/os/Handler;\n'
fresh=re.search('(?ms)'+re.escape(anchor)+r'\n(    \.line 181\n.*?)^    \.line 208\n',b0)[1]
assert all(x in fresh for x in ('->mR1Tiles','->mR1RegistrationLock','->mR1BarUid'))
assert fresh.count('->productOptIn()Z')==1 and 'v3' not in fresh
total=one(total,a0,one(a0,anchor,anchor+'\n'+fresh))
for b in ['registerStatusBar','registerStatusBarForAllDisplays']:
 x=method(old,b)
 # All old receiver+argument registers preserved, and legacy link now executes in the branch helper.
 regex=r'(?m)^    iput-object v1, v0, '+re.escape(desc)+r'->mBar:Lcom/android/internal/statusbar/IStatusBar;\n(?:.*\n){0,4}    invoke-virtual \{v1\}, Lcom/android/server/statusbar/StatusBarManagerService\$DeathRecipient;->linkToDeath\(\)V'
 out0,count=re.subn(regex,'    invoke-direct {v0, v1}, '+desc+'->r1SetAndWatchExistingBar(Lcom/android/internal/statusbar/IStatusBar;)V',x)
 assert count==1,(b,count)
 assert out0.index('->enforceValidCallingUser()V')<out0.index('->r1SetAndWatchExistingBar')
 total=one(total,x,out0)
m=method(old,'requestAddTile')
assert not any(not ('/from16' in l or '.param ' in l) for l in m.splitlines() if re.search(r'\bp[0-5]\b',l))
n1=one(m,'    .registers 22\n','    .registers 26\n')
marker='    :cond_68\n    iget-object v3, v1, '+desc+'->mCurrentRequestAddTilePackages:Landroid/util/ArrayMap;'
r='''    :cond_68
    move-object v12, v1
    move v13, v6
    move v14, v0
    move-object v15, v2
    move-object/from16 v16, v7
    move-object/from16 v17, p2
    move-object/from16 v18, p3
    move-object/from16 v19, v11
    invoke-direct/range {v12 .. v19}, '''+desc+'''->r1OfferNativeTile(IILandroid/content/ComponentName;Landroid/content/pm/ResolveInfo;Ljava/lang/CharSequence;Landroid/graphics/drawable/Icon;Lcom/android/internal/statusbar/IAddTileResultCallback;)Z
    move-result v12
    if-eqz v12, :r1_keep_existing_request
    return-void
    :r1_keep_existing_request
    iget-object v3, v1, '''+desc+'->mCurrentRequestAddTilePackages:Landroid/util/ArrayMap;'
assert m.index('->getUidProcessState(I)I')<m.index(marker)<m.index('monitor-enter')
total=one(total,m,one(n1,marker,r))
def name(s):return s.split(' ')[-1].split('(')[0]
delta={name(k) for k in mdict(total).keys()|original.keys() if original.get(k)!=mdict(total).get(k)}
assert delta==innerNeed|{'<init>','r1OfferNativeTile','r1SetAndWatchExistingBar','registerR1TileRequestHost','registerStatusBar','registerStatusBarForAllDisplays','requestAddTile'},delta
# Keep prior annotation members exact and append only the two actually declared private local helpers.
o0=re.search(r'(?ms)\.annotation system Ldalvik/annotation/MemberClasses;\n(.*?)^\.end annotation',total)
newDecl=[f'        Lcom/android/server/statusbar/{a}${k};' for k in ('R1BarOccurrence','R1OfferPolicy')]
assert o0 and o0[1].count('    }')==1
updated=o0[1].replace('\n    }',',\n'+',\n'.join(newDecl)+'\n    }',1)
total=one(total,o0[1],updated)
for k in ('R1BarOccurrence','R1OfferPolicy'):
 s=(n/(a+'$'+k+'.smali')).read_text()
 assert 'Ldalvik/annotation/EnclosingClass;' in s
 (d/(a+'$'+k+'.smali')).write_text(s)
(d/f).write_text(total)
print('PASS old R8 StatusBarManagerService: 224-like methods checked, exact method changes or additions:',len(delta))
