# 방송을 기다리는 동안의 연주곡: python3 make_wait.py  (필요한 것은 make_signal.py와 같음)
# 작가: 「듣기 좋은 연주곡, 5분 안팎, 팻 메시니의 If I Could 같은 느낌」. 나일론 기타 발라드의 결만 따르고 선율과 화성은 새로 썼다.
# 시작하고 300초가 되는 때가 방송 시작. 마지막 화음의 여운 위로 시그널이 들어온다.
# 둘째 판(작가: 「땡땡거린다, 부드러운 클래식 기타면」): 기타는 실제 나일론 기타 녹음으로 바꾸고 선율을 한 옥타브 낮춤.
# 기타 녹음: npm tonejs-instrument-guitar-nylon-wav 1.1.0 (nbrosowsky/tonejs-instruments, CC BY 3.0). 푼 폴더를 환경 변수 GUITAR로 준다. numpy, scipy 필요.
import os, re, subprocess, sys, wave
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve, resample_poly
from make_signal import Song, n
C={ # 이름: (베이스, 벌린 화음 네 음, 현 두세 음)
 'D':('D2',['A3','C#4','E4','F#4'],['F#3','A3','C#4']), 'D/C#':('C#2',['A3','C#4','E4','F#4'],['F#3','A3','E4']),
 'Bm':('B1',['F#3','A3','D4','F#4'],['F#3','A3','D4']), 'Bm/A':('A1',['F#3','B3','D4','F#4'],['F#3','B3','D4']),
 'G':('G1',['D3','B3','D4','F#4'],['D3','B3','F#4']), 'A/G':('G1',['E3','A3','C#4','E4'],['E3','A3','C#4']),
 'F#m':('F#2',['C#3','A3','C#4','E4'],['C#3','A3','E4']), 'Em':('E2',['B2','G3','D4','F#4'],['D3','G3','B3']),
 'Asus':('A1',['E3','G3','B3','D4'],['E3','G3','D4']), 'A':('A1',['E3','G3','B3','C#4'],['E3','G3','C#4']),
 'F#7/A#':('Bb1',['F#3','C#4','E4','F#4'],['F#3','C#4','E4']), 'E7/G#':('G#1',['E3','B3','D4','E4'],['E3','B3','D4']),
 'Gm':('G1',['D3','Bb3','D4','E4'],['D3','Bb3','E4']), 'D/F#':('F#1',['D3','A3','D4','E4'],['D3','A3','D4']),
 'D7s':('D2',['A3','C4','D4','G4'],['G3','A3','C4']), 'D7':('D2',['A3','C4','E4','F#4'],['F#3','A3','C4']), 'B7':('B1',['F#3','A3','C#4','Eb4'],['F#3','A3','Eb4'])}
INTRO='G|A/G|F#m|Bm|Em|Asus|D|D'
A='D|D/C#|Bm|Bm/A|G|F#m|Em|Asus|D|F#7/A#|Bm|E7/G#|G|Gm|D/F#|Em A'
B='G|A/G|F#m|Bm|Em|A|D|D7s D7|G|Gm|F#m|B7|Em|Gm|Asus|A'
CODA='G|Gm|D/F#|Bm|Em|Asus|D|D'
def mel(t): return [(None if x.split(':')[0]=='-' else x.split(':')[0],float(x.split(':')[1])) for x in t.replace('|',' ').split()]
MI=mel('-:4|-:4|-:4|-:2 A4:.5 D5:.5 E5:.5 D5:.5|A5:2.5 F#5:.5 D5:1|E5:3 B4:1|A4:4|-:4')
MA=mel('-:.5 A4:.5 D5:.5 E5:.5 F#5:2|E5:1.5 D5:.5 A4:2|-:.5 B4:.5 D5:.5 F#5:.5 A5:1.5 F#5:.5|F#5:1 D5:3|-:.5 B4:.5 D5:.5 F#5:.5 B5:1.5 A5:.5|A5:1 E5:1 C#5:2|-:.5 G4:.5 B4:.5 D5:.5 F#5:1 E5:1|E5:.5 D5:.5 B4:3|'
 '-:.5 A4:.5 D5:.5 E5:.25 D5:.25 A5:2|F#5:1.5 E5:.5 C#5:2|-:.5 D5:.5 F#5:.5 A5:.5 D6:1.5 C#6:.5|B5:1.5 G#5:.5 E5:2|-:.5 D5:.5 G5:.5 A5:.5 B5:1 A5:.5 F#5:.5|G5:1.5 E5:.5 Bb4:2|A4:.5 D5:.5 F#5:1 E5:1 D5:1|E5:1 B4:1 A4:1 C#5:1')
MB=mel('D5:3 B4:.5 D5:.5|E5:2.5 C#5:.5 A4:1|C#5:3 A4:.5 C#5:.5|D5:1.5 C#5:.5 F#4:2|-:.5 G4:.5 B4:.5 D5:.5 F#5:2|G5:1.5 E5:.5 C#5:2|F#5:1 E5:.5 D5:.5 A4:2|-:1 C5:1 D5:1 F#5:1|'
 'B5:2.5 A5:.5 G5:.5 F#5:.5|Bb5:1.5 A5:.5 G5:1 E5:1|A5:2 E5:1 C#5:1|Eb5:1 F#5:1 A5:2|F#5:1.5 G5:.5 E5:1 B4:1|D5:1.5 E5:.5 G5:2|E5:3 D5:.5 B4:.5|C#5:4')
MC=mel('-:.5 B4:.5 D5:.5 F#5:.5 B5:2|Bb5:1.5 G5:.5 E5:2|-:.5 A4:.5 D5:.5 E5:.5 F#5:2|D5:3 C#5:.5 B4:.5|F#4:1 B4:1 D5:2|B4:1.5 E5:2.5|-:.5 A4:.5 D5:.5 E5:.5 A5:2|-:4')
for m,b in((MI,8),(MA,16),(MB,16),(MC,8)): assert sum(d for _,d in m)==b*4,(sum(d for _,d in m),b*4)
class Free(Song):
    """박을 고르게 두지 않는다: 여덟 마디마다 숨을 고르고, 끝으로 갈수록 느려진다"""
    def warp(s,beats,start,total):
        w=[]
        for b in range(beats+40):
            x=1.0+.018*((b*7)%5-2)/2
            k=b%32
            if k>=29: x*=1+.05*(k-28)
            if k<2: x*=1.03
            if b>=beats-12: x*=1+.035*(b-beats+13)
            w.append(x)
        f=total/sum(w[:beats]); s.T=[start]
        for x in w: s.T.append(s.T[-1]+x*f)
        s.q=1; s.o=0
    def at(s,b): i=int(b); return s.T[i]+(s.T[i+1]-s.T[i])*(b-i)
    G=[]
    def note(s,ch,b,p,d,vel,hum=.008):
        t=s.at(max(0,b))
        if ch<2:      # 기타는 따로 모아 녹음으로 연주한다
            s.G.append([max(0,t+s.r.uniform(-hum,hum)),s.at(max(0,b)+d)-t,n(p) if isinstance(p,str) else p,vel+s.r.uniform(-3,3),ch]); return
        super().note(ch,t,p,s.at(max(0,b)+d)-t,vel,hum)
    def cc(s,ch,b,c,v): super().cc(ch,s.at(max(0,b)),c,v)
s=Free(60,11)
s.warp(80*4,.6,295.4-.6)      # 여든 마디. 마지막 화음은 295초쯤에 놓이고 300초에 시그널
s.inst(0,24,112,58,62,8)      # 노래하는 기타
s.inst(1,24,74,82,58,6)       # 받치는 기타
s.inst(2,32,78,64,30)         # 콘트라베이스
s.inst(3,48,52,64,80); s.inst(4,42,58,46,76)   # 현, 첼로
s.inst(5,0,60,70,72)          # 피아노
for c in(0,1): s.cc(c,0,74,52)
def chords(t):
    for i,m in enumerate(t.split('|')):
        cs=m.split()
        for k,c in enumerate(cs): yield i*4+k*4/len(cs),4/len(cs),C[c]
PATS=[[0,1,2,3,2,1,2,1],[0,2,1,3,2,3,1,2],[0,1,3,2,3,1,2,3]]
def back(b0,t,vel,bass=True,st=0,thin=False,seed=0):
    for b,L,(lo,arp,hi) in chords(t):
        pat=PATS[(int(b/4)+seed)%3]
        root=n(lo); root+=12 if root<40 else 0            # 기타의 가장 낮은 줄 아래로는 내려가지 않는다
        for i in range(int(L*2)):
            if thin and i%2 and i!=3: continue
            p=root if i==0 else arp[pat[i%8]]
            s.note(1,b0+b+i*.5,p,(L if i==0 else min(1.6,L-i*.5)),vel+(6 if i==0 else -4 if i%2 else 0)+(b/4%4==0)*2,.013)
        if bass:
            s.note(2,b0+b,lo if n(lo)>=28 else n(lo)+12,min(2.7,L*.95),vel+4,.01)
            if L==4 and int(b/4)%2: s.note(2,b0+b+3,n(lo)+(7 if n(lo)<36 else 0),.9,vel-10,.012)
        if st:
            for p in hi: s.note(3,b0+b,p,L+.2,st,.0)
            s.note(4,b0+b,n(lo)+12,L+.1,st+2,.0)
def sing(b0,m,vel,ch=0,grace=True,oct=0):
    b=b0; top=max(n(p) for p,_ in m if p)
    for i,(p,d) in enumerate(m):
        if p:
            q=n(p)+(-12 if ch==0 else 0); v=vel+(n(p)-n('D5'))*.5+(5 if d>=1.5 else 0)-(4 if d<.5 else 0)
            lay=.03 if d>=1 else 0                         # 긴 음은 반 발짝 늦게
            if grace and ch==0 and d>=2 and i and m[i-1][0] and n(m[i-1][0])<n(p) and (int(b)//4)%3==0:
                s.note(0,b-.07,q-2,.09,v-16,.002)          # 밑에서 미끄러져 올라오는 꾸밈음
            s.note(ch,b+lay,q,d*1.04,v,.016)
        b+=d
back(0,INTRO,64,bass=False,thin=True); sing(0,MI,70)
back(32,A,56,seed=1); sing(32,MA,74)
s.swell(3,[(96,20),(104,62),(128,74),(158,90),(160,70)]); s.swell(4,[(96,20),(104,70),(128,80),(158,92),(160,74)])
back(96,B,58,st=54,seed=2); sing(96,MB,76)
# 셋째 절: 앞 여덟 마디는 피아노가 노래하고 기타가 뒤로 물러났다가, 뒤 여덟 마디에서 기타가 돌아온다
s.swell(3,[(160,56),(176,50),(192,84),(214,98),(224,66)]); s.swell(4,[(160,60),(176,56),(192,86),(214,98),(224,70)])
half=lambda m:next(i for i in range(len(m)) if sum(d for _,d in m[:i])==32)
h=half(MA); back(160,A,55,st=52,seed=0)
sing(160,MA[:h],62,ch=5); sing(192,MA[h:],80)
for b in range(160,192,4): s.cc(5,b-.04,64,0); s.cc(5,b+.06,64,127)
s.cc(5,192,64,0)
for b,p,d in((163,'F#4',1),(167,'E4',1),(171,'A4',1.4),(175,'D4',1),(179,'B4',1),(183,'E4',1.5),(187,'G4',1)): s.note(0,b,p,d,54,.015)
s.swell(3,[(224,60),(240,66),(256,84),(270,94),(287,62)]); s.swell(4,[(224,64),(240,70),(256,86),(270,94),(287,66)])
h=half(MB); back(224,B,57,st=52,seed=1); sing(224,MB[:h],72); sing(256,MB[h:],80)
s.swell(3,[(288,58),(304,58),(318,66),(323,58),(334,20)]); s.swell(4,[(288,62),(304,60),(318,60),(323,54),(334,18)])
back(288,'|'.join(CODA.split('|')[:6]),52,st=50,thin=True); sing(288,MC,68)
for i,p in enumerate(['D2','A2','F#3','A3','E4']): s.note(1,312+i*.12,p,9,64-i*2,.01)
s.note(2,312,'D2',5,50); 
for p in('F#3','A3','E4'): s.note(3,312,p,20,50,0)
s.note(4,312,'D3',20,50,0); s.note(4,312,'A2',20,42,0)
for i,p in enumerate(['D3','A3','D4','F#4','A4','E5']): s.note(0,317.6+i*.11,p,9,72-i*2,.01)
if 'check' in sys.argv:
    for b0,m,t in((0,MI,INTRO),(32,MA,A),(96,MB,B),(288,MC,CODA)):
        cs=list(chords(t)); b=0
        for p,d in m:
            if p and d>=1:
                for cb,L,(lo,arp,hi) in cs:
                    if cb<b+d and b<cb+L:
                        bad=[q for q in [lo]+arp if (n(p)-n(q))%12==1 or 0<n(q)-n(p)<2]
                        if bad: print('부딪힘',b//4+1,'마디',p,d,bad)
            b+=d

# ---------- 나일론 기타 ----------
SR=44100; END=306
def load():
    out={}
    for f in os.listdir(os.environ['GUITAR']):
        m=re.fullmatch(r'([A-G])(s?)(\d)\.wav',f)
        if not m: continue
        w=wave.open(os.path.join(os.environ['GUITAR'],f)); x=np.frombuffer(w.readframes(w.getnframes()),'<i2').reshape(-1,w.getnchannels()).mean(1)/32768
        k=n({'As':'Bb','Ds':'Eb'}.get(m[1]+m[2],m[1]+('#' if m[2] else ''))+m[3])
        on=np.argmax(abs(x)>.05); x=x[max(0,on-120):]
        f0=440*2**((k-69)/12); sp=np.abs(np.fft.rfft(x[2000:2000+SR]*np.hanning(len(x[2000:2000+SR])),SR*8)); fr=np.arange(len(sp))/8   # 음높이 재기
        best=[]
        for h in(1,2,3):
            a,b=int(f0*h*2**(-.7/12)*8),int(f0*h*2**(.7/12)*8)+1; j=a+np.argmax(sp[a:b]); best.append((sp[j],1200*np.log2(fr[j]/f0/h)))
        cents=max(best)[1]
        if abs(cents)>25: continue      # 음이 어긋난 녹음은 쓰지 않고 이웃 음으로 대신한다
        x=x/np.sqrt((x[1500:SR//2]**2).mean())
        out[k]=(x,cents)
    return out
S=load()
if 'check' in sys.argv: print('음높이 어긋남(센트)',{k:round(v[1]) for k,v in sorted(S.items())})
def pluck(p,dur,vel,lead,rng):
    k=min(S,key=lambda q:(abs(q-p),q)); x,c=S[k]
    ratio=2**((p-k-c/100)/12); m=int(min(len(x)/ratio-2,(dur+.5)*SR)); t=np.arange(m)
    pos=t*ratio
    if lead and dur>1.3:      # 긴 음 끝의 아주 얕은 떨림
        e=np.clip((t/SR-.45)/.6,0,1); pos=pos+np.cumsum(e*np.sin(2*np.pi*4.7*t/SR))*ratio*.0022
    pos=np.clip(pos,0,len(x)-1.01); y=np.interp(pos,np.arange(len(x)),x)
    f0=440*2**((p-69)/12); cut=min(4200,(560+2.9*f0)*(.75+vel/200)*(1.1 if lead else .85))
    y=sosfilt(butter(2,cut/(SR/2),output='sos'),y)
    tt=t/SR; y*=np.sin(np.minimum(1,tt/.014)*np.pi/2)**2*(1-.56*np.exp(-tt/.045))      # 손톱이 아니라 살로 뜯은 듯한 첫 소리
    rel=.45 if lead else .35; y*=np.clip((dur+rel-tt)/rel,0,1)**1.5
    f=min(m,int(.12*SR)); y[-f:]*=np.linspace(1,0,f)
    return y*10**((vel-70)/48)
lead=[g for g in s.G if g[4]==0]; notes=[]
for g in s.G:
    if g[4]==1:      # 선율과 맞붙는 반주 음은 한 옥타브 내리거나 뺀다
        if any(l[0]<g[0]+min(g[1],1) and g[0]<l[0]+l[1] and abs(l[2]-g[2])<3 for l in lead):
            if g[2]-12<45: continue
            g[2]-=12
    notes.append(g)
dry=np.zeros((2,SR*END+SR*8)); rng=np.random.default_rng(4)
for t,d,p,v,ch in notes:
    y=pluck(p,d,v,ch==0,rng)*(1 if ch==0 else .5); i=int(t*SR); pan=.48 if ch==0 else .62
    dry[0,i:i+len(y)]+=y*np.cos(pan*np.pi/2); dry[1,i:i+len(y)]+=y*np.sin(pan*np.pi/2)
dry=dry[:,:SR*END]
tt=np.arange(int(SR*2.6))/SR      # 작은 홀의 울림
ir=np.stack([sosfilt(butter(1,[180/(SR/2),3200/(SR/2)],'band',output='sos'),rng.standard_normal(len(tt)))*np.exp(-tt/.5)*np.minimum(1,tt/.02) for _ in(0,1)]); ir/=np.sqrt((ir**2).sum(1,keepdims=True))
wet=np.stack([fftconvolve(dry[c],np.r_[np.zeros(900),ir[c]])[:SR*END] for c in(0,1)])
gtr=dry+.30*wet
# 나머지 악기는 전처럼 fluidsynth로 만들고 둘을 섞는다
s.render('back',END,8,-24,.72,.42,'treble=g=-2.5:f=3800,')
raw=subprocess.run(['ffmpeg','-loglevel','error','-i','back.mp3','-f','f32le','-ac','2','-ar',str(SR),'-'],capture_output=True).stdout
bk=np.frombuffer(raw,'<f4').reshape(-1,2).T[:,:SR*END]; bk=np.pad(bk,((0,0),(0,SR*END-bk.shape[1])))
a,b=100*SR,280*SR; rms=lambda x:np.sqrt((x[:,a:b]**2).mean())
mix=gtr/rms(gtr)+bk/rms(bk)*10**(-6/20)
mix*=.1/rms(mix); fade=np.clip((END-np.arange(SR*END)/SR)/8,0,1); mix*=np.sin(fade*np.pi/2)
subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ac','2','-ar',str(SR),'-i','-','-c:a','pcm_s16le','mix.wav'],input=mix.T.astype('<f4').tobytes(),check=True)
e=subprocess.run(['ffmpeg','-hide_banner','-i','mix.wav','-af','ebur128','-f','null','-'],capture_output=True,text=True).stderr
g=-24-float(re.findall(r'I:\s+(-?[\d.]+) LUFS',e)[-1])
subprocess.run(['ffmpeg','-loglevel','error','-y','-i','mix.wav','-af',f'volume={g}dB,alimiter=limit=0.84:level=0','-b:a','160k','wait.mp3'],check=True)
print('wait',END,'초 gain %.1f'%g,'기타 음',len(notes),'/',len(s.G))
print('마지막 화음',round(s.at(317.6),1),'초 / 한 박',round(s.at(33)-s.at(32),2),'초')
