"""Asks every problem of a list in the app's own form for Gemma, and prints the answers. usage: run.py "a.tsv b.tsv" variant seeds shard shards"""
import json,sys,urllib.request
from concurrent.futures import ThreadPoolExecutor
from variants import build
def rows(l): return [x.rstrip("\n").split("\t") for f in l.split() for x in open(f,encoding="utf-8") if x.strip()]
def raw(msgs): return "".join("<|turn>"+("model" if m["role"]=="assistant" else m["role"])+"\n"+m["content"].strip()+"<turn|>\n" for m in msgs)+"<|turn>model\n"
def chat(msgs,n=768,temp=0.3,seed=1,stop=None,**k):
    b={"prompt":raw(msgs),"n_predict":n,"temperature":temp,"top_k":40,"top_p":0.9,"min_p":0,"seed":seed,"repeat_penalty":1.05,"repeat_last_n":64,"cache_prompt":True,"stop":stop or []}
    b.update(k)
    r=urllib.request.Request("http://localhost:8080/completion",json.dumps(b).encode(),{"content-type":"application/json"})
    d=json.load(urllib.request.urlopen(r,timeout=900))
    return d["content"],d["timings"]
if __name__=="__main__":
    _,files,v,seeds,shard,of=sys.argv; seeds=int(seeds)
    todo=[(x,s) for s in range(1,seeds+1) for x in rows(files)][int(shard)::int(of)]
    def one(a):
        (id,ans,q),s=a
        msgs,opt=build(v,q)
        t,tm=chat(msgs,seed=s,**opt)
        return {"v":v,"id":id,"s":s,"in":tm["prompt_n"],"out":tm["predicted_n"],"t":t}
    with ThreadPoolExecutor(4) as ex:
        for r in ex.map(one,todo): print("@@"+json.dumps(r,ensure_ascii=False),flush=True)
