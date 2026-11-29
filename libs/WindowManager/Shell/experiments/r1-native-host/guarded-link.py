import os, sys, subprocess, signal, time, shutil
from pathlib import Path
a,p=map(Path,sys.argv[1:])
temp=p/'disk-tmp';temp.mkdir(exist_ok=True)
env=os.environ.copy();env.update(TMPDIR=str(temp),R1_STOCK_SYSTEMUI='true',GOMAXPROCS='4',GOMEMLIMIT='18GiB')
cmd=['flock','-n','.repo/baseline-build.lock','taskset','-c','0-1,4-15','bash','-c','source build/envsetup.sh && breakfast trident && m -j2 R1WmShellLinkSpike']
started=time.monotonic()
with (p/'soong-link-guarded.log').open('xb') as output:
 b=subprocess.Popen(cmd,cwd=a,env=env,stdout=output,stderr=subprocess.STDOUT,start_new_session=True)
 while b.poll() is None:
  vals=dict((x.split()[0][:-1], int(x.split()[1])) for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith(('MemAvailable:','SwapFree:')))
  mem,swap=(vals[x]/1048576 for x in ('MemAvailable','SwapFree'))
  disk=shutil.disk_usage(a).free/2**30
  psi=float(Path('/proc/pressure/memory').read_text().splitlines()[1].split()[1].split('=')[1])
  print(f'mem={mem:.2f}GiB swap_free={swap:.2f}GiB disk={disk:.2f}GiB psi_full10={psi:.2f}',flush=True)
  if swap<8 or disk<11 or mem<2.5 or (mem<5 and psi>=4) or time.monotonic()-started>1200:
   print('GUARD STOP',flush=True);os.killpg(b.pid,signal.SIGTERM)
   try:b.wait(20)
   except subprocess.TimeoutExpired:os.killpg(b.pid,signal.SIGKILL);b.wait()
   (p/'soong-link-guarded.exit').write_text('75\n')
   sys.exit(75)
  time.sleep(4)
 (p/'soong-link-guarded.exit').write_text(f'{b.returncode}\n')
 sys.exit(b.returncode)
