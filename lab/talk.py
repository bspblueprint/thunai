from ask import *
RULE="Correct only real grammar mistakes, and change as little as possible. Casual English and Indian English are fine."
def sysm(t,v): 
    base=f"You are Thunai, a friendly partner for practising spoken English. We talk about {t}. "
    if v=='a': return base+f"First check my last message: if it has no grammar mistake, write only OK on the first line, otherwise write only the corrected sentence there. {RULE} Then, on the next line, answer me in one or two short, simple sentences, and end with one question."
    if v=='b': return base+f"Your answer always has two lines. Line 1: OK if my message has no grammar mistake, otherwise my message again with its mistakes corrected. {RULE} Line 2: your reply to me, one or two short, simple sentences that end with one question."
    if v=='two': return base+"Answer me in one or two short, simple sentences, and end with one question. Do not correct my English."
OPEN={"a team meeting":"Good morning! What did you work on yesterday?","a job interview":"Welcome, and thank you for coming. Please tell me a little about yourself.","daily life":"Hi! How was your day today?"}
def start(t,v,ok=True):
    h=[('system',sysm(t,v)),('user',f"Let's practise English. The topic is {t}."),('assistant',OPEN[t])]
    if v!='two' and ok: h+=[('user',"It was good. I goes to the shop and I met my friend." ),('assistant',"It was good. I went to the shop and I met my friend.\nThat sounds nice. What did you buy?"),('user',"I bought some fruit."),('assistant',"OK\nFruit is healthy. Which fruit do you like most?")]
    return h
TALKS=[("a team meeting",["Yesterday I am finish the testing of the driver.","It have two problem, one is with the clock and other one is timeout.","I think it will take two days for fix.","No, I don't need any help now.","Can you set an alarm for 6 AM?","My colleague he will check it on Monday.","Yes, that is fine for me."]),
 ("a job interview",["Myself Kumar, I am working as engineer since 2012.","I left because company was closed.","My strength is I am learning new things very fast.","I don't have much experience in that, but I can learn.","What is the salary for this job?","I will join after one month."]),
 ("daily life",["It was good, I go to temple with my family.","There was so many people, we waited for one hour.","We eat lunch in hotel after that.","My wife likes very much the dosa.","What do you do on weekends?","Tomorrow I am having office."])]
if __name__=='__main__':
    for v in sys.argv[2:]:
        if v in('a','b'):
            st={}; bad=0
            for i,(k,q,acc) in enumerate(wrong('dev')):
                a=ask(start(list(OPEN)[i%3],v)+[('user',q)],mx=160).split('\n'); f=a[0].strip(); n=norm(f); two=len([x for x in a if x.strip()])>1
                r='NOTALK' if not two else 'MISS' if f.upper().rstrip('.')=='OK' or n==norm(q) else 'good' if n in [norm(x) for x in acc.split('|')] else 'ELSE'
                st[r]=st.get(r,0)+1
                if r!='good': print(r,k,'|',q,'|',' / '.join(a)[:260],flush=True)
            for i,q in enumerate(right('dev')):
                a=ask(start(list(OPEN)[i%3],v)+[('user',q)],mx=160).split('\n'); f=a[0].strip()
                if not(f.upper().rstrip('.')=='OK' or norm(f)==norm(q)): bad+=1; print('FALSE |',q,'|',' / '.join(a)[:260],flush=True)
            print('TOTAL talk',eng,v,'dev',st,'false',bad,'of 50',flush=True)
        for t,said in TALKS:
            h=start(t,v,ok=False); print('== talk',eng,v,t)
            for q in said:
                h.append(('user',q)); t0=time.time(); a=ask(h,t=0.3,mx=160); h.append(('assistant',a)); print('  U:',q,'\n  T:',a.replace('\n',' / '),'(%.1f s)'%(time.time()-t0),flush=True)
