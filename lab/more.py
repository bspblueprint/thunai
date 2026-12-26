import sys
sys.argv=[sys.argv[0],sys.argv[1],'dev']
from check import *
from talk import sysm,OPEN
BAD=["The bored loading colonel of light.","They knew bird it is not booting.","What time they shop?","The was wrong.","My sister live in Mother Eye.","I went to their last week.","You like the","He gave me money many.","We about the budget.","They build failing since morning.","Can we be meeting to Tuesday?","I probe the I2C bus but it give no ack.","Dish wire is not good for the sun day.","My son is five ears old.","I live in a flat with my wife, she loves fish and ships.","kernel_init() fail with -22","i2cdetect -l","Which Linux command lists the I2C buses?","How do I see the kernel log?","ok","Open YouTube","Set an alarm for 6 AM","vanakkam eppadi irukinga"]
for q in BAD: print('OUT check',eng,'|',q,'|',ask(P['hint']+[('user',q)]).replace('\n',' / '),flush=True)
TA="\n\n(I said that in Tamil. Tell me how to say it in English, and ask me to say it.)"
for about in("daily life","my favourite food","a job interview; you ask the questions of the interviewer"):
    h=[('system',sysm(about,'two')),('user',"Let's practise English."),('assistant',OPEN.get(about,"Good topic! What would you like to tell me about "+about+"?") if about in OPEN or 'food' in about else "Please tell me a little about yourself.")]
    print('== talk',eng,about)
    for q in ["I am liking biryani and also I like parotta.","நேற்று நான் கோவிலுக்கு போனேன்"+TA,"Yesterday I went to the temple.","What is the meaning of ambience?","I don't know what to say.","How to say I am hungry in a polite way?","Ok.","I have many experience in embedded side, mainly in kernel and drivers."]:
        h.append(('user',q)); t0=time.time(); a=ask(h,t=0.3,mx=160); h.append(('assistant',a)); print('  U:',q.replace('\n',' / '),'\n  T:',a.replace('\n',' / '),'(%.1f s)'%(time.time()-t0),flush=True)
