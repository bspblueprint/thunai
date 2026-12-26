"""Asks every problem of a list, as the app would, and prints the answers. usage: run.py list.tsv variant seeds"""
import json,sys,urllib.request,time
from concurrent.futures import ThreadPoolExecutor
from variants import build
rows=[l.rstrip("\n").split("\t") for l in open(sys.argv[1],encoding="utf-8") if l.strip()]
def chat(msgs,n=768,temp=0.3,seed=1,prefill=None):
    b={"messages":msgs,"max_tokens":n,"temperature":temp,"top_k":40,"top_p":0.9,"min_p":0,"seed":seed,"repeat_penalty":1.05,"repeat_last_n":64,"cache_prompt":True}
    r=urllib.request.Request("http://localhost:8080/v1/chat/completions",json.dumps(b).encode(),{"content-type":"application/json"})
    d=json.load(urllib.request.urlopen(r,timeout=900))
    return d["choices"][0]["message"]["content"],d["usage"],d.get("timings",{})
if __name__=="__main__":
    v=sys.argv[2]; seeds=int(sys.argv[3])
    def one(a):
        (id,ans,q),s=a
        msgs,opt=build(v,q)
        t,u,tm=chat(msgs,seed=s,**opt)
        return {"v":v,"id":id,"s":s,"in":u["prompt_tokens"],"out":u["completion_tokens"],"t":t}
    with ThreadPoolExecutor(4) as ex:
        for r in ex.map(one,[(x,s) for s in range(1,seeds+1) for x in rows]): print("@@"+json.dumps(r,ensure_ascii=False),flush=True)
