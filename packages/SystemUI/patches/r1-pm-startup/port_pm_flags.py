#!/usr/bin/env python3
"""Apply the R1 SDK27 IPackageManager flag-width migration to a decoded primary DEX."""
from pathlib import Path
import sys
root=Path(sys.argv[1])
pkg="Landroid/content/pm/IPackageManager;->getActivityInfo(Landroid/content/ComponentName;"
before=pkg+"II)Landroid/content/pm/ActivityInfo;"
after=pkg+"JI)Landroid/content/pm/ActivityInfo;"
def apply(rel, method, changes):
    p=root/rel; src=p.read_text()
    assert src.count(method)==1
    start=src.index(method); end=src.index(".end method",start)
    asm=src[start:end]
    for a,b,n in changes:
        assert asm.count(a)==n,(rel,a,asm.count(a),n)
        asm=asm.replace(a,b)
    p.write_text(src[:start]+asm+src[end:])
apply("com/android/systemui/recents/misc/SystemServicesProxy.smali",
    ".method public getActivityInfo(Landroid/content/ComponentName;I)Landroid/content/pm/ActivityInfo;", [
    (".registers 7",".registers 8",1), ("const/4 v3, 0x0","const/4 v4, 0x0",1),
    ("return-object v3","return-object v4",2),("const/16 v2, 0x80","const-wide/16 v2, 0x80",1),
    ("invoke-interface {v1, p1, v2, p2}, "+before, "invoke-interface {v1, p1, v2, v3, p2}, "+after,1)])
apply("com/android/systemui/statusbar/CommandQueue.smali",".method private updateDraggingFlag()V",[
    (".registers 9",".registers 10",1), ("const/4 v6, 0x0","const-wide/16 v6, 0x0",1),
    ("const/4 v7, 0x0","const/4 v8, 0x0",1),
    ("invoke-interface {v4, v5, v6, v7}, "+before, "invoke-interface {v4, v5, v6, v7, v8}, "+after,1)])
