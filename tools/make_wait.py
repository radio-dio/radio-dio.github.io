# 방송을 기다리는 동안의 연주곡: python3 make_wait.py  (필요한 것은 make_signal.py와 같음)
# 작가: 「듣기 좋은 연주곡, 5분 안팎, 팻 메시니의 If I Could 같은 느낌」. 나일론 기타 발라드의 결만 따르고 선율과 화성은 새로 썼다.
# 시작하고 300초가 되는 때가 방송 시작. 마지막 화음의 여운 위로 시그널이 들어온다.
import bisect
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
    def note(s,ch,b,p,d,vel,hum=.008): t=s.at(max(0,b)); super().note(ch,t,p,s.at(max(0,b)+d)-t,vel,hum)
    def cc(s,ch,b,c,v): super().cc(ch,s.at(max(0,b)),c,v)
s=Free(60,11)
s.warp(80*4,.6,295.4-.6)      # 여든 마디. 마지막 화음은 295초쯤에 놓이고 300초에 시그널
s.inst(0,24,112,58,62,8)      # 노래하는 기타
s.inst(1,24,74,82,58,6)       # 받치는 기타
s.inst(2,32,78,64,30)         # 콘트라베이스
s.inst(3,48,52,64,80); s.inst(4,42,58,46,76)   # 현, 첼로
s.inst(5,0,76,70,72)          # 피아노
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
            q=n(p)+oct; v=vel+(n(p)-n('D5'))*.7+(5 if d>=1.5 else 0)-(4 if d<.5 else 0)
            lay=.03 if d>=1 else 0                         # 긴 음은 반 발짝 늦게
            if grace and ch==0 and d>=2 and i and m[i-1][0] and n(m[i-1][0])<n(p) and (int(b)//4)%3==0:
                s.note(0,b-.07,q-2,.09,v-16,.002)          # 밑에서 미끄러져 올라오는 꾸밈음
            s.note(ch,b+lay,q,d*1.04,v,.016)
        b+=d
back(0,INTRO,54,bass=False,thin=True); sing(0,MI,70)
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
s.swell(3,[(288,58),(304,56),(318,58),(323,52),(334,16)]); s.swell(4,[(288,62),(304,60),(318,60),(323,54),(334,18)])
back(288,'|'.join(CODA.split('|')[:6]),52,st=50,thin=True); sing(288,MC,68)
for i,p in enumerate(['D2','A2','F#3','A3','E4']): s.note(1,312+i*.12,p,9,50-i*2,.01)
s.note(2,312,'D2',5,50); 
for p in('F#3','A3','E4'): s.note(3,312,p,20,50,0)
s.note(4,312,'D3',20,50,0); s.note(4,312,'A2',20,42,0)
for i,p in enumerate(['D3','A3','D4','F#4','A4','E5']): s.note(0,317.6+i*.11,p,9,54-i*2,.01)
import sys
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
s.render('wait',306,8,-24,.72,.42,'treble=g=-2.5:f=3800,')
print('마지막 화음',round(s.at(317.6),1),'초 / 한 박',round(s.at(33)-s.at(32),2),'초')
