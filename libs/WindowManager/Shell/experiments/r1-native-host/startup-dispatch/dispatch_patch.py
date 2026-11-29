from pathlib import Path
import sys,re
root=Path(sys.argv[1]); app=root/'com/android/systemui/SystemUIApplication.smali'; s=app.read_text()
def once(s,a,b):
 assert s.count(a)==1,(a,s.count(a))
 return s.replace(a,b)
old=s
s=once(s,'const/16 v0, 0x10\n\n    new-array','const/16 v0, 0xf\n\n    new-array')
s=once(s,'const-class v1, Lcom/android/systemui/stackdivider/Divider;','const-class v1, Lcom/android/systemui/r1/NativeShellService;')
s=once(s,'    .line 61\n    const-class v1, Lcom/android/systemui/pip/PipUI;\n\n    const/16 v2, 0xb\n\n    aput-object v1, v0, v2\n\n','')
for old_index in range(12,16): s=once(s,f'const/16 v2, 0x{old_index:x}\n\n    aput-object v1',f'const/16 v2, 0x{old_index-1:x}\n\n    aput-object v1')
a=lambda t:re.search(r'(?s)(\.method public constructor.*?\.end method)(.*)',t)
assert a(old)[2]==a(s)[2], 'untargeted app startup change'
cl=lambda t:re.findall(r'const-class v1, (L[^;]+;)',a(t)[1])
assert len(cl(old))==17 and len(cl(s))==16
assert [x for x in cl(old) if '/stackdivider/Divider;' not in x and '/pip/PipUI;' not in x]==[x for x in cl(s) if '/r1/NativeShellService;' not in x]
app.write_text(s)
p=root/'com/android/systemui/r1/NativeShellService.smali'; p.parent.mkdir(exist_ok=True); p.write_text('''.class public final Lcom/android/systemui/r1/NativeShellService;
.super Lcom/android/systemui/SystemUI;

.method public constructor <init>()V
    .locals 0
    invoke-direct {p0}, Lcom/android/systemui/SystemUI;-><init>()V
    return-void
.end method

.method public start()V
    .locals 1
    iget-object v0, p0, Lcom/android/systemui/SystemUI;->mContext:Landroid/content/Context;
    invoke-static {v0}, Lorg/smartisan/r1/shellbootstrap/TrustedShellBootstrap;->start(Landroid/content/Context;)V
    return-void
.end method

.method protected onConfigurationChanged(Landroid/content/res/Configuration;)V
    .locals 0
    invoke-static {p1}, Lorg/smartisan/r1/shellbootstrap/TrustedShellBootstrap;->config(Landroid/content/res/Configuration;)V
    return-void
.end method
''')
print('Exact native-only prototype: 15 primary services, same Recents-only per-user list, all order preserved other than replacing Divider+PipUI.')
