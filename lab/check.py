from ask import *
SMALL="Correct or reword the user's sentence. Reply with the corrected or reworded sentence only."
S1="The user is learning English. Correct only real grammar mistakes in the sentence, and change as little as possible. Casual English and Indian English are fine. If there is no mistake, write the same sentence again. Write only the sentence."
S2="The user is learning English. Correct only real grammar mistakes in the sentence, and change as little as possible. Casual English and Indian English are fine. If there is no mistake, write only OK. Otherwise write only the corrected sentence."
EX=[("He have a car.","He has a car."),("Running late, see you soon.",None),("I am knowing him since five years.","I have known him for five years."),("Where you went yesterday?","Where did you go yesterday?"),("We will prepone the call.",None),("She gave me book.","She gave me a book."),("I asked him when he would be free.",None),("Explain me the plan.","Explain the plan to me."),("My brother has a new bike.",None)]
def shots(ok): return [x for a,b in EX for x in(('user',a),('assistant',b or (ok or a)))]
P={'small':[('system',SMALL)],'same':[('system',S1)],'same+':[('system',S1)]+shots(None),'ok':[('system',S2)],'ok+':[('system',S2)]+shots('OK')}
S4=S2.replace(" If there is no"," Typical mistakes are \"I am having two cars\" instead of \"I have two cars\", a missing \"a\" or \"the\", and a verb in the wrong time. If there is no")
S5="Check the English of a learner. Write only OK if the text has no grammar mistake, also when it is casual or Indian English. Otherwise write only the corrected text, changed as little as possible."
S6=S2.replace("sentence","text")
E4=[EX[2],EX[1],EX[5],EX[8]]
P['hint']=[('system',S4)]; P['short']=[('system',S5)]; P['text']=[('system',S6)]; P['ok4']=[('system',S2)]+[x for a,b in E4 for x in(('user',a),('assistant',b or 'OK'))]
P['hint4']=[('system',S4)]+P['ok4'][1:]
part=sys.argv[2]; ALL='-all' in sys.argv; sys.argv=[x for x in sys.argv if x!='-all']
def main():
  for v in sys.argv[3:]:
      p=P[v]; t0=time.time(); st={}
      print('####',eng,v,part,flush=True)
      for k,q,acc in wrong(part):
          a=ask(p+[('user',q)]).split('\n')[0].strip(); n=norm(a)
          r='MISS' if a.upper().rstrip('.')=='OK' or n==norm(q) else 'good' if n in [norm(x) for x in acc.split('|')] else 'ELSE'
          st[r]=st.get(r,0)+1
          if ALL or r!='good': print(r,k,'|',q,'|',a[:200],flush=True)
      t1=time.time(); bad=0; N=right(part)
      for q in N:
          a=ask(p+[('user',q)]).split('\n')[0].strip()
          if not(a.upper().rstrip('.')=='OK' or norm(a)==norm(q)): bad+=1; print('FALSE |',q,'|',a[:200],flush=True)
          elif ALL: print('RIGHT |',q,'|',a[:200])
      print('TOTAL',eng,v,part,st,'of',len(wrong(part)),'; false',bad,'of',len(N),'; s each %.1f wrong %.1f right'%((t1-t0)/len(wrong(part)),(time.time()-t1)/len(N)),flush=True)
      for q in open('lab/long.txt'):
          t0=time.time(); print('LONG',v,'|',q.strip(),'|',ask(p+[('user',q.strip())],mx=200).replace('\n',' / '),'(%.1f s)'%(time.time()-t0),flush=True)

if __name__=='__main__': main()
