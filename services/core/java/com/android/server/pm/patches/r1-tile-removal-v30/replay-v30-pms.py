from pathlib import Path
import re,sys
leaf,out=map(Path,sys.argv[1:])
owner='Lcom/android/server/pm/DeletePackageHelper;'
base='Lcom/android/server/pm/R1TileFinalPackageRemovalInternal'
target,orig=base+'$Target;',base+'$Original;'
rel=Path('com/android/server/pm/DeletePackageHelper.smali')
r='v30-pms-native-scoped-ref-v2'
before=(leaf/'v29-services-anchors/stock-selected/classes2.dex.d'/rel).read_text()
donor=(leaf/r/'readback'/rel).read_text()
def mdict(s):return {n:b for n,b in re.findall(r'(?ms)^\.method ([^\n]+)\n(.*?)^\.end method\n',s)}
def m(s,key):
 a=[(n,b) for n,b in mdict(s).items() if n.split(' ')[-1].startswith(key+'(')]
 assert len(a)==1
 n,b=a[0]
 return '.method '+n+'\n'+b+'.end method\n'
def one(s,a,b):
 assert s.count(a)==1,(s.count(a),a)
 return s.replace(a,b,1)
raw=m(before,'deletePackageX')
b=one(raw,'    .registers 29\n','    .registers 37\n')
assert not re.search(r'\bv(2[2-9]|3[0-6])\b',raw)
assert all('/from16' in l or bool(re.match(r'\s*(and-int/lit8|or-int) v[0-9]+, p5,',l))
 for l in raw.splitlines() if re.search(r'\bp[0-6]\b',l))
# This is below the validated package and original identity snapshot,
# inside native PM/package-install ordering but outside any active lock.
site='    .line 244\n    iget-object v5, v0, '+owner+'->mPm:Lcom/android/server/pm/PackageManagerService;'
b=one(b,site,f'''    invoke-static {{}}, {owner}->r1RemovalTarget(){target}
    move-result-object v22

'''+site)
# Native original Settings PackageSetting v6, source package v2 and removal result info v7.
assert re.search(r'getPackageLPr\(Ljava/lang/String;\)Lcom/android/server/pm/PackageSetting;\s+move-result-object v6',raw)
assert 'iput-object v11, v7, Lcom/android/server/pm/PackageRemovedInfo;->mOrigUsers:[I' in raw
site='    :try_start_21c\n    iget-object v5, v0, '+owner+'->mPm:Lcom/android/server/pm/PackageManagerService;'
b=one(b,site,f'''    :try_start_21c
    move-object/from16 v24, v0
    move-object/from16 v25, v22
    move-object/from16 v26, v2
    move-object/from16 v27, v6
    move-object/from16 v28, v7
    invoke-direct/range {{v24 .. v28}}, {owner}->r1RemovalOriginal({target}Ljava/lang/String;Lcom/android/server/pm/PackageSetting;Lcom/android/server/pm/PackageRemovedInfo;){orig}
    move-result-object v23
    iget-object v5, v0, {owner}->mPm:Lcom/android/server/pm/PackageManagerService;''')
site='    invoke-static {v1, v15, v9}, Lcom/android/server/pm/PackageMetrics;->onUninstallSucceeded(Lcom/android/server/pm/PackageRemovedInfo;II)V\n'
b=one(b,site,site+f'''
    move-object/from16 v24, v22
    move-object/from16 v25, v23
    move-object/from16 v26, v1
    move/from16 v27, v5
    invoke-static/range {{v24 .. v27}}, {owner}->r1AfterVerifiedRemoval({target}{orig}Lcom/android/server/pm/PackageRemovedInfo;Z)V
''')
assert b.index('->r1RemovalTarget') < b.index('->acquireLock()') < b.index('->r1RemovalOriginal') < b.index('->freezePackageForDelete') < b.index('->onUninstallSucceeded') < b.index('->r1AfterVerifiedRemoval')
new=one(before,raw,b)
names=('r1RemovalTarget','r1RemovalOriginal','r1AfterVerifiedRemoval')
for h in names:
 body=m(donor,h)
 if h=='r1RemovalOriginal':
  assert body.count('monitor-enter')==body.count('boostPriorityForPackageManagerTracedLockedSection')==1
  assert body.count('monitor-exit')==body.count('resetPriorityAfterPackageManagerTracedLockedSection')
 new+='\n'+body
oldmap,newmap=map(mdict,(before,new))
delta={x.split(' ')[-1].split('(')[0] for x in oldmap.keys()|newmap.keys() if oldmap.get(x)!=newmap.get(x)}
assert delta==set(names)|{'deletePackageX'}
w=out/'changed/classes2.dex'/rel
assert not w.exists(); w.parent.mkdir(parents=True,exist_ok=True);w.write_text(new)
print('PMS exact input',len(oldmap),'old methods; selected one old method + three new helpers; final only after successful delete and closed locks')
