from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys,re
inventory,javac,host,r,out=map(Path,sys.argv[1:])
with ZipFile(inventory) as inv, ZipFile(javac) as impl, ZipFile(out,'x',compression=ZIP_DEFLATED) as dest:
    wanted={n for n in inv.namelist() if n.endswith('.class')}
    allimpl=set(impl.namelist())
    roots={n.split("$",1)[0].removesuffix(".class") for n in wanted}
    wanted.update(n for n in allimpl if "$" in n and n.endswith(".class") and n.split("$",1)[0] in roots)
    missing=sorted(wanted-allimpl)
    assert all(x.endswith('/package-info.class') for x in missing),missing
    staged=set()
    for n in sorted(wanted&allimpl):
        if re.search(r"/R(?:\$.+)?\.class$",n):continue
        dest.writestr(n,impl.read(n));staged.add(n)
    for path in (host,r):
        for f in sorted(path.rglob('*.class')):
            n=f.relative_to(path).as_posix()
            assert n not in staged,n
            dest.write(f,n);staged.add(n)
    print('Implementation-only classes',len(staged),'missing package-info only',missing)
