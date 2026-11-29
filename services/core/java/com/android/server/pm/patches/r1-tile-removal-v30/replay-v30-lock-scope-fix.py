from pathlib import Path
import re,sys
p,q=map(Path,sys.argv[1:])
s=p.read_text()
pat=r'(?ms)^\.method setInitialConfig\(ZIZI\)V\n(.*?)^\.end method\n'
f=re.search(pat,s)[0]
def one(t,a,b):
 assert t.count(a)==1,(t.count(a),a)
 return t.replace(a,b,1)
a=one(f,'    monitor-exit v0\n\n    .line 494',
         '    monitor-exit v0\n    :r1_normal_config_monitor_released\n\n    .line 494')
a=one(a,'    move-exception p1\n\n    monitor-exit v0',
 '    move-exception p1\n\n    :r1_legacy_exception_monitor_exit\n    monitor-exit v0')
a=one(a,'    .catchall {:try_start_3 .. :try_end_12} :catchall_10',
 '    .catchall {:try_start_3 .. :r1_normal_config_monitor_released} :catchall_10\n'
 '    .catchall {:r1_legacy_exception_monitor_exit .. :try_end_12} :catchall_10')
assert a.index(':r1_normal_config_monitor_released')<a.index('->r1PublishStableTileOwner()V')<a.index(':r1_legacy_exception_monitor_exit')
q.write_text(one(s,f,a))
