"""Replay proven append-only protobuf mapping for actual stock views resource closure."""
from pathlib import Path
import sys
p=Path(sys.argv[1]); sdk=Path(sys.argv[2]); dest=Path(sys.argv[3])
s=p.read_text()
base=s.index('W=Path(__file__)'); loans=s.index('from frameworks.base.tools.aapt2 import Resources_pb2')
s=s[:base]+f"sys.path.insert(0,{str(sdk)!r})\n"+s[loans:]
head=s.index('roots=');end=s.index('def objs(')
s=s[:head]+"""roots=set()
scope=self_dir=Path.home()/'Smartisan-OS-Modern/sources/lineage-22.2/frameworks/base/packages/SystemUI/src/com/android/systemui'
paths=('qs/external/TileRequestDialog.kt','qs/tileimpl/QSTileViewImpl.kt','qs/tileimpl/QSIconViewImpl.java')
for rel in paths:
 for t,k in re.findall(r'(?<![\\w.])R\\.(\\w+)\\.(\\w+)',(scope/rel).read_text()):
  # Android framework uses a fully qualified android.R / com.android.internal.R.
  assert (t,k) in sym,(rel,t,k)
  roots.add(sym[t,k])
for t,k in (('string','qs_tile_request_dialog_add'),('string','qs_tile_request_dialog_not_add'),('array','tile_states_default')):
 roots.add(sym[t,k])
"""+s[end:]
head=s.index("pairs=sorted(");end=s.index("Path('R.java').write_text",head)
s=s[:head]+s[end:]
s=s.replace('r1mag_', 'r1tileprev_').replace('org.smartisan.r1.magnificationres','org.smartisan.r1.stocktilepreviewres')
dest.write_text(s)
