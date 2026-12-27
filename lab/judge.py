import json,re,sys
nomodel='-m' not in sys.argv; f=[a for a in sys.argv[1:] if not a.startswith('-')][0]
ok=bad=skip=0; by={}
for l in open(f):
    r=json.loads(l); c=(r['line'].split('\t')+['']*5)[:5]; feat,q,who,must,mustnt=c
    t=r['text']; w=r['by']; why=[]
    model=w.startswith('model') or 'agent' in r['calls']
    want=who.split(',')
    # an offer is made by the app after the model picked the action
    if r['error']: why.append('ERROR')
    elif nomodel:
        if model:
            if want==['app'] or want==['web'] or want==['web','app']: why.append('went to the model')
            else: skip+=1; continue
        elif want!=['any'] and w not in want: why.append(f'by {w}')
    else:
        if 'offer' in want: want+=['app']
        if want!=['any'] and w not in want: why.append(f'by {w}')
    if not why or not nomodel or not model:
        if w!='web':
            if must and not re.search(must,t,re.I): why.append('missing')
        if mustnt and re.search(mustnt,t,re.I): why.append('MUST NOT')
    by.setdefault(feat,[0,0]); by[feat][1]+=1
    if why: bad+=1; print(f"{feat} | {q[:110]} | {'; '.join(why)} | {w} {r['calls']} | {t[:230]!r}")
    else: ok+=1; by[feat][0]+=1
print(f'{ok} ok, {bad} bad, {skip} left to the model'); print(' '.join(f'{k}:{a}/{b}' for k,(a,b) in by.items()))
