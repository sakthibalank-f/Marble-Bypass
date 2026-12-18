"""Run the app's real shell snippets with a fake filesystem. No root is used."""
from pathlib import Path
import subprocess as sp, tempfile, os
os.chdir(Path(__file__).resolve().parent.parent)
with tempfile.TemporaryDirectory() as folder:
    root=Path(folder)
    sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',folder,'src/in/sakthi/marblebypass/Policy.java','test/Dump.java'],check=True)
    cmds=sp.check_output(['java','-cp',folder,'in.sakthi.marblebypass.Dump'],text=True).splitlines()
    assert len(cmds)==3
    for tool, body in {'id':'if [ "$1" = -u ]; then echo "$UIDTEST"; else echo u:r:ksu:s0; fi',
        'ls':'echo "$LABEL  $2"', 'getenforce':'echo "$ENFORCE"', 'cat':'exec /bin/cat "$@"'}.items():
        file=root/tool
        file.write_text('#!/bin/sh\n'+body+'\n')
        file.chmod(0o700)
    node=root/'smart_chg'
    cable=root/'online'
    def run(n,initial,expect,after,online=1,uid=0,label='vendor_sysfs_battery_supply',enforce='Enforcing'):
        node.unlink(missing_ok=True)
        if initial=='link': node.symlink_to(cable)
        elif initial!=None: node.write_text(str(initial)+'\n')
        cable.write_text(str(online)+'\n')
        cmd=cmds[n].replace('/system/bin',folder).replace('/sys/class/qcom-battery/smart_chg',str(node)).replace('/sys/class/power_supply/usb/online',str(cable))
        assert '/sys/' not in cmd and 'su ' not in cmd
        r=sp.run(['/bin/sh','-c',cmd],env=dict(UIDTEST=str(uid),ENFORCE=enforce,LABEL='u:object_r:'+label+':s0'),capture_output=True,text=True)
        assert r.returncode==expect,(r,expect)
        if initial not in (None,'link'): assert node.read_text().strip()==str(after)
        assert cable.read_text().strip()==str(online)
        if n==0 and expect==0: assert r.stdout.strip()=='MB '+str(initial)+' u:r:ksu:s0'
    run(0,0,0,0)
    run(0,2,0,2)
    run(1,0,0,3)
    run(2,2,0,2,online=0)
    run(2,0,0,2)
    run(1,0,49,0,online=0)
    run(1,2,48,2)
    run(1,0,42,0,enforce='Permissive')
    run(1,0,44,0,label='sysfs')
    run(1,0,41,0,uid=10000)
    run(1,None,43,None)
    run(1,'link',43,None)
    run(1,4,47,4)
    run(2,'unexpected',47,'unexpected')
    print('14 simulated shell checks and supported-device checks passed.')
