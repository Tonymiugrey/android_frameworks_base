from zipfile import ZipFile,ZIP_STORED
import re,sys
from pathlib import Path
d=Path(sys.argv[1])
apk=d/'R1-WMShell-isolated-UNSIGNED-DIAGNOSTIC.apk'
with ZipFile(d/'all-res/shell-all-res.apk') as resources, ZipFile(d/'code-v3.zip') as code, ZipFile(apk,'x') as out:
    assert resources.testzip() is None and code.testzip() is None
    dexes=sorted(n for n in code.namelist() if re.fullmatch(r'classes\d*\.dex',n))
    assert dexes and 'classes.dex' in dexes
    for info in resources.infolist():out.writestr(info,resources.read(info))
    for n in dexes:out.writestr(n,code.read(n),ZIP_STORED)
    print('included',dexes)
