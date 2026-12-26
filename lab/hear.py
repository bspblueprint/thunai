"""What Parakeet makes of sentences with mistakes, said by three voices (two with an Indian accent)."""
import sys,numpy as np,sherpa_onnx as so
sys.argv=['x','none']+sys.argv[1:]
from ask import norm,wrong,right
from concurrent.futures import ThreadPoolExecutor as T
K='kokoro-multi-lang-v1_0'
tts=so.OfflineTts(so.OfflineTtsConfig(model=so.OfflineTtsModelConfig(kokoro=so.OfflineTtsKokoroModelConfig(model=K+'/model.onnx',voices=K+'/voices.bin',tokens=K+'/tokens.txt',data_dir=K+'/espeak-ng-data',lexicon=K+'/lexicon-us-en.txt,'+K+'/lexicon-zh.txt'),num_threads=4)))
r=so.OfflineRecognizer.from_transducer('p/encoder.int8.onnx','p/decoder.int8.onnx','p/joiner.int8.onnx','p/tokens.txt',num_threads=2,model_type='nemo_transducer',feature_dim=80)
sid=int(sys.argv[2]); n=st=ot=0; kept={}
def hear(t):
    a=tts.generate(t,sid=sid,speed=1.0); s=r.create_stream(); s.accept_waveform(a.sample_rate,np.array(a.samples,dtype='float32')); r.decode_stream(s); return s.result.text.strip()
for part in('dev','test'):
    for k,q,acc in wrong(part):
        h=hear(q); n+=1
        if norm(h)==norm(q): st+=1; continue
        sm=norm(h) in [norm(x) for x in acc.split('|')]; ot+=sm
        print('SMOOTHED' if sm else 'OTHER',k,'|',q,'|',h,flush=True)
print('HEARD voice',sid,'wrong sentences',n,'as said',st,'smoothed',ot,'other',n-st-ot)
g=m=0
for part in('dev','test'):
    for q in right(part):
        h=hear(q); g+=norm(h)==norm(q); m+=1
        if norm(h)!=norm(q): print('RIGHT |',q,'|',h,flush=True)
print('HEARD voice',sid,'right sentences',m,'as said',g)
