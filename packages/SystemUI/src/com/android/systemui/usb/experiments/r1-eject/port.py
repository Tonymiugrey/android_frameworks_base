from pathlib import Path
import re,sys
def literal(s,old,new):
    n=s.count(old)
    assert n==1,(n,old)
    return s.replace(old,new)
def method(s,name,edit):
    pat=r'^\.method (?:[^\n ]+ )*'+re.escape(name)+r'\([^\n]*\n.*?^\.end method'
    s,n=re.subn(pat,lambda m:edit(m[0]),s,flags=re.S|re.M)
    assert n==1,(n,name)
    return s
root=Path(sys.argv[1])/'com/android/systemui'
storage=root/'usb/StorageNotification.smali'
s=storage.read_text()
def mount(s):
    s=literal(s,'''    const v8, 0x20500a8

    .line 453
    invoke-virtual {v6, v8, v7}, Landroid/content/Context;->getString(I[Ljava/lang/Object;)Ljava/lang/String;''','''    .line 453
    invoke-static {v6, v8}, Lcom/android/systemui/r1/R1UsbEjectNotification;->usbTitle(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/CharSequence;''')
    s=literal(s,'''    new-array v7, v10, [Ljava/lang/Object;

    .line 454''','''    .line 454''')
    s=literal(s,'''    aput-object v8, v7, v9

    .line 453''','''    .line 453''')
    s=literal(s,'''    .line 467
    new-instance v7, Landroid/app/Notification$Action;''','''    invoke-virtual {v1}, Landroid/os/storage/DiskInfo;->isUsb()Z

    move-result v7

    if-nez v7, :usb_no_old_action

    .line 467
    new-instance v7, Landroid/app/Notification$Action;''')
    s=literal(s,'''    invoke-virtual {v6, v2}, Landroid/app/Notification$Builder;->setContentIntent''','''    :usb_no_old_action
    invoke-virtual {v6, v2}, Landroid/app/Notification$Builder;->setContentIntent''')
    s=literal(s,'''    .line 474
    invoke-static {}, Lsmartisanos/api/NotificationSmt;->new_SmartisanButtonStyle()Landroid/app/Notification$Style;

    move-result-object v6

    invoke-virtual {v0, v6}, Landroid/app/Notification$Builder;->setStyle(Landroid/app/Notification$Style;)Landroid/app/Notification$Builder;

    .line 476''','''    .line 474
    iget-object v6, p0, Lcom/android/systemui/usb/StorageNotification;->mContext:Landroid/content/Context;

    invoke-direct {p0, p1}, Lcom/android/systemui/usb/StorageNotification;->buildUnmountPendingIntent(Landroid/os/storage/VolumeInfo;)Landroid/app/PendingIntent;

    move-result-object v7

    invoke-static {v6, v0, v7}, Lcom/android/systemui/r1/R1UsbEjectNotification;->build(Landroid/content/Context;Landroid/app/Notification$Builder;Landroid/app/PendingIntent;)Landroid/app/Notification;

    move-result-object v6

    return-object v6

    .line 476''')
    return s
def unmount(s):
    return literal(s,'    const/high16 v4, 0x10000000','    const/high16 v4, 0x14000000')
s=method(s,'onVolumeMounted',mount)
s=method(s,'buildUnmountPendingIntent',unmount)
storage.write_text(s)
renderer=root/'statusbar/notification/NotificationInflater.smali'
s=renderer.read_text()
s=method(s,'canReapplyRemoteView',lambda one:literal(one,
    '    invoke-virtual {p1}, Landroid/widget/RemoteViews;->isReapplyDisallowed()Z',
    '    const/4 v0, 0x1\n\n    invoke-virtual {p1, v0}, Landroid/widget/RemoteViews;->hasFlags(I)Z'))
renderer.write_text(s)

