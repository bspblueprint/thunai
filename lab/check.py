from ask import *
SMALL="Correct or reword the user's sentence. Reply with the corrected or reworded sentence only."
S1="The user is learning English. Correct only real grammar mistakes in the sentence, and change as little as possible. Casual English and Indian English are fine. If there is no mistake, write the same sentence again. Write only the sentence."
S2="The user is learning English. Correct only real grammar mistakes in the sentence, and change as little as possible. Casual English and Indian English are fine. If there is no mistake, write only OK. Otherwise write only the corrected sentence."
EX=[("He have a car.","He has a car."),("Running late, see you soon.",None),("I am knowing him since five years.","I have known him for five years."),("Where you went yesterday?","Where did you go yesterday?"),("We will prepone the call.",None),("She gave me book.","She gave me a book."),("I asked him when he would be free.",None),("Explain me the plan.","Explain the plan to me."),("My brother has a new bike.",None)]
def shots(ok): return [x for a,b in EX for x in(('user',a),('assistant',b or (ok or a)))]
P={'small':[('system',SMALL)],'same':[('system',S1)],'same+':[('system',S1)]+shots(None),'ok':[('system',S2)],'ok+':[('system',S2)]+shots('OK')}
part=sys.argv[2]
for v in sys.argv[3:]:
    p=P[v]; t0=time.time(); st={}
    print('####',eng,v,part,flush=True)
    for k,q,acc in wrong(part):
        a=ask(p+[('user',q)]).split('\n')[0].strip(); n=norm(a)
        r='MISS' if a.upper().rstrip('.')=='OK' or n==norm(q) else 'good' if n in [norm(x) for x in acc.split('|')] else 'ELSE'
        st[r]=st.get(r,0)+1
        if r!='good': print(r,k,'|',q,'|',a[:200],flush=True)
    t1=time.time(); bad=0; N=right(part)
    for q in N:
        a=ask(p+[('user',q)]).split('\n')[0].strip()
        if not(a.upper().rstrip('.')=='OK' or norm(a)==norm(q)): bad+=1; print('FALSE |',q,'|',a[:200],flush=True)
    print('TOTAL',eng,v,part,st,'of',len(wrong(part)),'; false',bad,'of',len(N),'; s each %.1f wrong %.1f right'%((t1-t0)/len(wrong(part)),(time.time()-t1)/len(N)),flush=True)
