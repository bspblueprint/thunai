# copies the app's code without what only a phone has
r=${1:-$(cd "$(dirname "$0")/.."; pwd)}; d=${2:-$(cd "$(dirname "$0")"; pwd)}
rm -rf /tmp/syncnew; mkdir -p /tmp/syncnew $d/app; cp -r $r/app/src/main/java/com /tmp/syncnew/
b=/tmp/syncnew/com/bspblueprint/aihelper; rm -rf $b/ui $b/MainActivity.kt $b/AssistActivity.kt $b/llm/Lite.kt $b/llm/Llm.kt
python3 - $d <<'P'
import os,sys,shutil
new='/tmp/syncnew'; old=sys.argv[1]+'/app'
def files(d): return {os.path.relpath(os.path.join(a,f),d) for a,_,fs in os.walk(d) for f in fs}
n,o=files(new),files(old)
for f in o-n: os.remove(f'{old}/{f}')
for f in n:
    x=open(f'{new}/{f}','rb').read()
    if f not in o or open(f'{old}/{f}','rb').read()!=x: os.makedirs(os.path.dirname(f'{old}/{f}'),exist_ok=True); open(f'{old}/{f}','wb').write(x)
P
