import json,os,re,sys,time,urllib.request
os.makedirs('cache',exist_ok=True)
eng=sys.argv[1]
if eng=='lite':
    import litert_lm as L
    e=L.Engine('m.litertlm',backend=L.Backend.CPU(),max_num_tokens=4096,cache_dir=os.path.abspath('cache')); e.__enter__()
    def ask(turns,t=0,mx=120):
        sc=L.SamplerConfig(top_k=1,top_p=1.0,temperature=1.0) if t<=0 else L.SamplerConfig(top_k=40,top_p=0.9,temperature=t,seed=1)
        with e.create_conversation(system_message=turns[0][1],messages=[{'role':r,'content':c} for r,c in turns[1:-1]],sampler_config=sc,max_output_tokens=mx,thinking_config=L.ThinkingConfig(enable_thinking=False)) as c:
            m=c.send_message(turns[-1][1])
        co=m['content'] if isinstance(m,dict) else m.content
        return str(co if isinstance(co,str) else ''.join((p.get('text','') if isinstance(p,dict) else getattr(p,'text','')) for p in (co if isinstance(co,(list,tuple)) else getattr(co,'contents',co)))).strip()
else:
    def ask(turns,t=0,mx=120):
        b=json.dumps({'messages':[{'role':r,'content':c} for r,c in turns],'temperature':t,'max_tokens':mx,'seed':1,'top_k':40,'top_p':0.9,'min_p':0,'repeat_penalty':1.05,'repeat_last_n':64,'cache_prompt':True,'chat_template_kwargs':{'enable_thinking':False}}).encode()
        r=json.load(urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:8099/v1/chat/completions',b,{'Content-Type':'application/json'}),timeout=600))
        return r['choices'][0]['message']['content'].strip()
C={"i'm":"i am","can't":"can not","cannot":"can not","won't":"will not","let's":"let us","gonna":"going to","wanna":"want to","yeah":"yes","email":"mail","e-mail":"mail"}
def norm(s):
    s=s.lower().replace('’',"'").replace('“','').replace('”','')
    w=re.findall(r"[a-z0-9']+(?:-[a-z0-9]+)*",s); o=[]
    for x in w:
        x=x.strip("'")
        if x in('um','uh','oh','so','well',''): continue
        x=C.get(x,x); x=re.sub(r"n't$"," not",x); x=re.sub(r"'re$"," are",x); x=re.sub(r"'ve$"," have",x); x=re.sub(r"'ll$"," will",x); x=re.sub(r"'d$"," would",x)
        o+=x.split()
    s=' '.join(o); s=re.sub(r"\b(he|she|it|that|what|where|who|there|how)'s\b",r"\1 is",s)
    return s
def wrong(n): return [l.rstrip('\n').split('\t') for l in open(f'lab/wrong.{n}.tsv')]
def right(n): return [l.rstrip('\n') for l in open(f'lab/right.{n}.txt')]
