"""Where in the clip is each moment of the recording?  dtw.py clip.wav recording.wav"""
import wave,sys,numpy as np
def feat(f):
    w=wave.open(f); x=np.frombuffer(w.readframes(w.getnframes()),'<i2').astype(float)/32768; n,h=512,320
    F=np.array([np.abs(np.fft.rfft(x[i:i+n]*np.hanning(n)))**2 for i in range(0,len(x)-n,h)]); mel=lambda q:700*(10**(q/2595)-1); m=mel(np.linspace(150,2700,27)); k=(m/16000*n)
    B=np.array([np.clip(np.minimum((np.arange(257)-a)/(b-a+1e-6),(c-np.arange(257))/(c-b+1e-6)),0,1) for a,b,c in zip(k,k[1:],k[2:])]); L=np.log(F@B.T+1e-5)
    D=np.cos(np.pi*np.outer(np.arange(13),np.arange(25)+.5)/25); C=L@D.T; C=(C-C.mean(0))/(C.std(0)+1e-6); return C,F[:,6:70].mean(1)
a,ea=feat(sys.argv[1]); b,eb=feat(sys.argv[2]); d=np.sqrt(((a[:,None]-b[None])**2).sum(2)); T=np.full((len(a)+1,len(b)+1),1e9); T[0,:]=0; T[:,0]=0; P=np.zeros(d.shape,int)
for i in range(len(a)):
    for j in range(len(b)):
        c=(T[i,j],T[i,j+1]+1.0,T[i+1,j]+1.0); k=int(np.argmin(c)); T[i+1,j+1]=c[k]+d[i,j]; P[i,j]=k
i,j=len(a)-1,len(b)-1; m={}
while i>=0 and j>=0:
    m.setdefault(j,[]).append(i); k=P[i,j]; i,j=(i-1,j-1) if k==0 else (i-1,j) if k==1 else (i,j-1)
q=20*np.log10(eb+1e-9); on=q>q.max()-38
print(' '.join(f"{j*.02:.2f}>{np.mean(m[j])*.02:.2f}{'' if on[j] else '.'}" for j in sorted(m) if j%8==0))
