from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
from collections import deque,defaultdict
import hashlib,re,sys
sys.path.insert(0,'/home/miugrey/Smartisan-OS-Modern/tmp/r1-recording-lifecycle.jbGDQy6H/res-bridge/proto')
from frameworks.base.tools.aapt2 import Resources_pb2 as P
root=Path.home()/'Smartisan-OS-Modern/sources/lineage-22.2/frameworks/base/packages/SystemUI/src/com/android/systemui'
a=ZipFile('a15-proto.apk');o=ZipFile('oem-proto.apk')
don=P.ResourceTable.FromString(a.read('resources.pb'));out=P.ResourceTable.FromString(o.read('resources.pb'))
assert len(don.package)==len(out.package)==1 and don.package[0].package_name==out.package[0].package_name=='com.android.systemui' and not don.dynamic_ref_table and not out.dynamic_ref_table
A=don.package[0];O=out.package[0]; q={}; sym={};typ={};names={}
for t in A.type:
 for e in t.entry:
  i=(127<<24)|(t.type_id.id<<16)|e.entry_id.id;q[i]=(t,e);sym[t.name,e.name.replace('.','_')]=i
roots=set()
scope=self_dir=Path.home()/'Smartisan-OS-Modern/sources/lineage-22.2/frameworks/base/packages/SystemUI/src/com/android/systemui'
paths=('qs/external/TileRequestDialog.kt','qs/tileimpl/QSTileViewImpl.kt','qs/tileimpl/QSIconViewImpl.java')
for rel in paths:
 for t,k in re.findall(r'(?<![\w.])R\.(\w+)\.(\w+)',(scope/rel).read_text()):
  # Android framework uses a fully qualified android.R / com.android.internal.R.
  assert (t,k) in sym,(rel,t,k)
  roots.add(sym[t,k])
for t,k in (('string','qs_tile_request_dialog_add'),('string','qs_tile_request_dialog_not_add'),('array','tile_states_default')):
 roots.add(sym[t,k])
def objs(m):
 yield m
 for f,v in m.ListFields():
  if f.type==f.TYPE_MESSAGE:
   for c in v if f.label==f.LABEL_REPEATED else [v]: yield from objs(c)
def deps(m):
 for x in objs(m):
  if x.DESCRIPTOR.full_name=='aapt.pb.Reference' and x.id>>24==127:yield x.id
  if x.DESCRIPTOR.full_name=='aapt.pb.XmlAttribute' and x.resource_id>>24==127:yield x.resource_id
xml={};files={};todo=deque(roots);seen=set()
while todo:
 i=todo.popleft()
 if i in seen:continue
 seen.add(i);assert i in q,hex(i);t,e=q[i];todo.extend(deps(e))
 for x in objs(e):
  if x.DESCRIPTOR.full_name!='aapt.pb.FileReference':continue
  f=x.path
  if f in files:continue
  head,sep,tail=f.rpartition('/');files[f]=head+'/r1tileprev_'+tail
  if x.type==P.FileReference.PROTO_XML:
   node=P.XmlNode.FromString(a.read(f));xml[f]=node;todo.extend(deps(node))
ot={t.name:t for t in O.type}
nexttype=max(t.type_id.id for t in O.type)+1
offset={}
for i in sorted(seen):
 t,e=q[i]
 if t.name not in ot:
  tt=O.type.add();tt.type_id.id=nexttype;nexttype+=1;tt.name=t.name;ot[t.name]=tt
 if t.name not in offset:offset[t.name]=max((v.entry_id.id for v in ot[t.name].entry),default=-1)+1
 n=offset[t.name];offset[t.name]+=1;assert n<65536
 typ[i]=(127<<24)|(ot[t.name].type_id.id<<16)|n;names[i]='r1tileprev_'+e.name
def fix(m):
 for x in objs(m):
  name=x.DESCRIPTOR.full_name
  if name=='aapt.pb.Reference' and x.id>>24==127:
   old=x.id;x.id=typ[old]
   if x.name:x.name='com.android.systemui:'+q[old][0].name+'/'+names[old]
  if name=='aapt.pb.XmlAttribute' and x.resource_id>>24==127:
   old=x.resource_id;x.resource_id=typ[old];x.name=names[old]
  if name=='aapt.pb.FileReference':x.path=files[x.path]
for i in sorted(seen):
 t,e=q[i];ne=ot[t.name].entry.add();ne.CopyFrom(e);ne.name=names[i];ne.entry_id.id=typ[i]&65535;fix(ne)
for x in xml.values():fix(x)
original_paths=set(o.namelist());assert not original_paths.intersection(files.values())
with ZipFile('merged-proto-review.apk','w',compression=ZIP_DEFLATED,compresslevel=1) as z:
 for f in o.infolist():
  if f.filename=='resources.pb':z.writestr(f,out.SerializeToString());continue
  if f.filename.endswith('.dex') or f.filename.startswith('META-INF/'):continue
  z.writestr(f,o.read(f))
 for orig,renamed in files.items():z.writestr(renamed,xml[orig].SerializeToString() if orig in xml else a.read(orig))
lines=['donor_id\tresident_id\tdonor_name\tadded_name']
for i in sorted(seen):lines.append(f'{i:#010x}\t{typ[i]:#010x}\t{q[i][0].name}/{q[i][1].name}\t{names[i]}')
Path('map.tsv').write_text('\n'.join(lines)+'\n')
by=defaultdict(list)
for i in sorted(seen):
 t,e=q[i]; k=e.name.replace('.','_');assert re.fullmatch(r'[A-Za-z_][A-Za-z_0-9]*',k),k
 by[t.name].append(f'    public static final int {k} = {typ[i]:#010x};')
Path('R.java').write_text('package org.smartisan.r1.stocktilepreviewres;\npublic final class R {\n'+''.join(' public static final class '+t+' {\n'+'\n'.join(v)+'\n }\n' for t,v in by.items())+'}\n')
print(f'{len(roots)} roots, {len(seen)} total resources, {len(files)} appended files, {len(xml)} linked XMLs; OEM namespace preserved. Code must consume relocated R.')
