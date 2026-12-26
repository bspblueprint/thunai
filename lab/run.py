"""usage: run.py list.tsv model variants..."""
import json,sys,re,time,urllib.request
from concurrent.futures import ThreadPoolExecutor
from variants import build,back
rows=[(l.rstrip("\n").split("\t")+["",""])[:3] for l in open(sys.argv[1],encoding="utf-8") if l.strip()]
def chat(m):
    b={"messages":m,"max_tokens":40,"temperature":0,"seed":1,"cache_prompt":True}
    r=urllib.request.Request("http://localhost:8080/v1/chat/completions",json.dumps(b).encode(),{"content-type":"application/json"})
    d=json.load(urllib.request.urlopen(r,timeout=600)); return d["choices"][0]["message"]["content"].strip(),d["usage"],d.get("timings",{})
def good(want,must,got):
    lines=[l.strip().lower() for l in re.split(r"\n",got) if l.strip()][:2]
    acts="+".join(sorted(l.split(":")[0].split("(")[0].strip() for l in lines)); 
    if acts!="+".join(sorted(want.split("+"))): return False
    return all(x.lower() in got.lower() for x in must.split("|") if x)
for v in sys.argv[3:]:
    t=time.time()
    with ThreadPoolExecutor(4) as ex: res=list(ex.map(lambda r:(r,chat(build(v,r[0]))),rows))
    if v.startswith('nat'): res=[(r,(back(c[0]),)+c[1:]) for r,c in res]
    act=[x for x in res if x[0][1]!="none"]; non=[x for x in res if x[0][1]=="none"]
    ok=lambda x:good(x[0][1],x[0][2],x[1][0])
    print(f"@@ {sys.argv[2]} {v}: actions {sum(map(ok,act))}/{len(act)}, none {sum(map(ok,non))}/{len(non)}, prompt {max(x[1][1]['prompt_tokens'] for x in res)} tokens, {time.time()-t:.0f} s",flush=True)
    print("@= "+json.dumps([[x[0][0],x[1][0]] for x in res],ensure_ascii=False),flush=True)
    for x in res:
        if not ok(x): print(f"@- {x[0][0]} | want {x[0][1]} {x[0][2]} | got {x[1][0][:90]!r}",flush=True)
