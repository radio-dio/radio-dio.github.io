# 시그널 음악 만들기: python3 make_signal.py  (필요: fluidsynth, fluid-soundfont-gm, ffmpeg, pip mido)
# 음원 FluidR3 GM(Frank Wen, MIT 라이선스). 곡은 이 파일에 적은 음표가 전부다.
import mido, random, re, subprocess, os
SF='/usr/share/sounds/sf2/FluidR3_GM.sf2'
P={'C':0,'C#':1,'D':2,'Eb':3,'E':4,'F':5,'F#':6,'G':7,'G#':8,'A':9,'Bb':10,'B':11}
def n(s): return P[s[:-1]]+12*(int(s[-1])+1)
# 이 음원의 피아노는 건반마다 녹음 크기가 다르다(잰 값, dB). 고르게 들리도록 세기로 메운다
UNEVEN=[(45,4),(48,2.6),(51,2),(55,3),(57,2),(59,1),(63,3),(65,-1),(67,-2),(71,2),(74,0),(75,-1),(85,-4.5),(127,-2)]
def even(p): return next(d for top,d in UNEVEN if p<top)-(1 if p<60 else 0)
class Song:
    def __init__(s,bpm,seed=1): s.q=60/bpm; s.ev=[]; s.r=random.Random(seed); s.piano=None; s.o=0      # o: 전주 길이(박). 전주의 음은 음수 박에 적는다
    def inst(s,ch,prog,vol=100,pan=64,rev=50,cho=0):
        if prog==0 and ch!=9: s.piano=ch
        if ch!=9: s.ev.append((0,0,mido.Message('program_change',channel=ch,program=prog)))
        for c,v in((7,vol),(10,pan),(91,rev),(93,cho)): s.ev.append((0,1,mido.Message('control_change',channel=ch,control=c,value=v)))
    def cc(s,ch,beat,c,v): s.ev.append((max(0,(beat+s.o)*s.q),1,mido.Message('control_change',channel=ch,control=c,value=int(v))))
    def note(s,ch,beat,p,dur,vel,hum=.008):
        t=max(0,(beat+s.o)*s.q+s.r.uniform(-hum,hum)); p=n(p) if isinstance(p,str) else p
        if s.piano==ch: vel*=10**(-even(p)/40)
        v=max(1,min(127,int(vel+s.r.uniform(-3,3))))
        s.ev+=[(t,3,mido.Message('note_on',channel=ch,note=p,velocity=v)),(t+dur*s.q,2,mido.Message('note_off',channel=ch,note=p))]
    def swell(s,ch,pts):   # 현악기의 부풀고 잦아드는 세기
        for (b0,v0),(b1,v1) in zip(pts,pts[1:]):
            k=max(1,int((b1-b0)*6))
            for i in range(k): s.cc(ch,b0+(b1-b0)*i/k,11,v0+(v1-v0)*i/k)
    def pedal(s,ch,beats):
        for b in beats: s.cc(ch,b-.04,64,0); s.cc(ch,b+.06,64,127)
    def render(s,name,secs,fade,lufs,room=.75,wet=.5,eq='',fin=0,head=0):
        # fin: 떠오르는 시간(초), head: 앞에 두는 쉼(초). 라디오는 말이 끝나기 1~1.8초 전에 다음 소리를 틀기 시작하므로 쉼을 파일에 넣는다
        m=mido.MidiFile(ticks_per_beat=1000); tr=mido.MidiTrack(); m.tracks.append(tr); tr.append(mido.MetaMessage('set_tempo',tempo=1000000)); last=0
        for t,_,e in sorted(s.ev,key=lambda x:(x[0],x[1])):
            k=round(t*1000); tr.append(e.copy(time=k-last)); last=k
        tr.append(mido.Message('note_off',channel=15,note=0,time=max(0,round(secs*1000)+500-last)))
        m.save(name+'.mid')
        subprocess.run(['fluidsynth','-ni','-q','-g','.6','-r','44100','-o','synth.reverb.active=1','-o',f'synth.reverb.room-size={room}','-o','synth.reverb.damp=.35','-o',f'synth.reverb.level={wet}','-o','synth.reverb.width=.9','-F',name+'.wav',SF,name+'.mid'],check=True,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
        af=f'atrim=0:{secs},{eq}afade=t=out:st={secs-fade}:d={fade}:curve=hsin'+(f',afade=t=in:st=0:d={fin}:curve=qsin' if fin else '')
        e=subprocess.run(['ffmpeg','-hide_banner','-i',name+'.wav','-af',af+',ebur128','-f','null','-'],capture_output=True,text=True).stderr
        g=lufs-float(re.findall(r'I:\s+(-?[\d.]+) LUFS',e)[-1])
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',name+'.wav','-af',af+f',volume={g}dB,alimiter=limit=0.84:level=0'+(f',adelay={int(head*1000)}:all=1' if head else ''),'-b:a','160k',name+'.mp3'],check=True)
        print(name,secs,'초 gain %.1f'%g)

def arp(s,ch,b,ps,step,vel,hold):
    for i,p in enumerate(ps): s.note(ch,b+i*step,p,hold-i*step,vel-(0 if i==0 else 8),.012)
def line(s,ch,b,seq,vel,leg=1.0):
    for p,d,*v in seq:
        if p: s.note(ch,b,p,d*leg,vel+(v[0] if v else 0),.012)
        b+=d

# ---------- Night: 아련한 피아노 독주. 라-디-오-디-오 = 라 레 미 레 라' ----------
def night_open():
    s=Song(62,3); s.inst(0,0,100,64,78)
    s.pedal(0,[.3,4,8,10,12])
    arp(s,0,.3,['G2','D3','B3','F#4'],.5,44,3.6); arp(s,0,2.5,['D4','B3','F#3'],.5,34,1.4)
    arp(s,0,4,['F#2','C#3','A3','E4'],.5,44,3.8); arp(s,0,6,['C#4','A3','E3','A3'],.5,34,1.8)
    arp(s,0,8,['E2','B2','G3','D4'],.5,44,2); arp(s,0,10,['G2','D3','Bb3','E4'],.5,42,2)      # 솔단조 화음: 아련한 자리
    arp(s,0,12.05,['D2','A2','F#3','A3','E4'],.5,38,5)
    line(s,0,1,[('A4',1,0),('D5',.5,2),('E5',1,6),('D5',.5,0)],62)
    line(s,0,4,[('A5',2.5,8),('F#5',.5,-4),('E5',1,-4)],62)
    line(s,0,8,[('G5',1.5,4),('F#5',.5,-2),('E5',1,-4),('D5',1,-8)],60)
    s.note(0,12.1,'F#5',5,50); s.note(0,14.6,'A5',3,36); s.note(0,15.1,'E5',3,30)
    s.render('night-open',16,4.6,-23,eq='treble=g=-3:f=5000,')
def night_close():
    s=Song(56,4); s.inst(0,0,100,64,84); s.o=3
    s.pedal(0,[-2.9]); arp(s,0,-2.9,['E2','B2','G3','B3','D4','B3'],.5,42,3)
    s.pedal(0,[.3,4,8])
    arp(s,0,.3,['E2','B2','G3','D4'],.5,40,3.5); arp(s,0,2.5,['B3','G3','D3'],.5,30,1.4)
    arp(s,0,4,['G2','D3','Bb3','E4'],.5,40,3.8); arp(s,0,6,['D4','Bb3','G3'],.5,28,1.8)
    arp(s,0,8.05,['D2','A2','F#3','A3','E4'],.6,36,7)
    line(s,0,1,[('A5',1,4),('E5',.5,0),('D5',1.5,0)],56)
    line(s,0,4,[('G5',1.5,2),('E5',.5,-4),('D5',1,-6),('Bb4',1,-6)],54)
    s.note(0,8.15,'A4',3,46); s.note(0,10.3,'D5',5,40); s.note(0,12,'F#5',4,28); s.note(0,12.6,'A5',4,22)
    s.render('night-close',20,6.5,-25,eq='treble=g=-4:f=4500,',fin=3.4,head=2.6)

# ---------- Drive: 미드 템포 시티팝 ----------
CH={'G':(['F#3','A3','B3','D4'],'G1'),'A':(['F#3','G3','B3','C#4'],'A1'),'F#':(['E3','A3','C#4','E4'],'F#1'),'B':(['D3','F#3','A3','C#4'],'B1'),
    'E':(['D3','F#3','G3','B3'],'E1'),'D':(['F#3','A3','C#4','E4'],'D1')}
def band(s):
    s.inst(0,4,88,50,40,50); s.inst(1,36,104,64,8); s.inst(2,27,72,98,35,70); s.inst(3,61,74,38,45); s.inst(4,5,100,72,50,40); s.inst(5,50,56,64,60,40); s.inst(6,11,74,84,50); s.inst(9,0,104,64,28)
def bar(s,b,cs,fill=False,crash=False):
    for k,c in enumerate(cs):
        L=4/len(cs); st=b+k*L; v,r=CH[c]; r=n(r)
        for x,o,d,ve in((0,0,.7,104),(.75,12,.2,84),(1.5,0,.35,92),(1.75,12,.2,80),(2.5,0,.4,98),(2.75,0,.2,76),(3,12,.3,94),(3.5,7,.4,86)):   # 옥타브로 튀는 베이스
            if x<L: s.note(1,st+x,r+12+o,d,ve,.004)
        for p in v:
            s.note(0,st,p,min(L,1.4),72); s.note(5,st,n(p)+12,L*.98,54)
            if L>2: s.note(0,st+2.5,p,1.2,66)
        for x,d,ve in((.5,.12,62),(.75,.1,50),(1.5,.2,70),(2.25,.1,50),(2.5,.12,64),(3.25,.1,52),(3.5,.2,68)):    # 기타 커팅
            if x<L:
                for j,p in enumerate(v[1:]): s.note(2,st+x+j*.012,n(p)+12,d,ve,.003)
    for x,ve in((0,112),(1.5,84),(2,104),(2.75,78)): s.note(9,b+x,36,.2,ve,.003)
    for x in(1,3): s.note(9,b+x,40,.2,106,.003); s.note(9,b+x,39,.2,60,.004)
    for i in range(16):
        if i!=14: s.note(9,b+i/4,42,.1,(78,42,60,46)[i%4],.004)
    s.note(9,b+3.5,46,.4,70,.003)
    if crash: s.note(9,b,49,2,92)
    if fill:
        for x,p,ve in((3,50,96),(3.25,50,84),(3.5,47,100),(3.75,45,104)): s.note(9,b+x,p,.2,ve,.003)
def lead(s,b,seq,vel=96):
    line(s,4,b,seq,vel,.92); line(s,6,b,[(p,d) for p,d,*_ in seq],vel-26,.9)
def hits(s,b,c,vel=92,d=.3):
    for p in CH[c][0]: s.note(3,b,n(p)+12,d,vel,.004)
def last(s,b):
    v,r=CH['D']
    for p in v: s.note(0,b,p,6,84); s.note(5,b,n(p)+12,6,58); s.note(3,b,n(p)+12,.9,96,.004); s.note(2,b+.02,n(p)+12,3,66)
    s.note(1,b,n(r)+12,3,108); s.note(9,b,36,.2,112); s.note(9,b,49,4,100)
def drive_open():
    s=Song(102,5); band(s); o=1
    for x,p,ve in((0,40,86),(.25,40,70),(.5,47,96),(.75,45,104)): s.note(9,x,p,.2,ve,.003)
    bar(s,o,['G'],crash=True); bar(s,o+4,['A']); bar(s,o+8,['F#','B']); bar(s,o+12,['E','A'],fill=True); last(s,o+16)
    lead(s,o+.5,[('A4',.5),('D5',.5),('E5',.75),('D5',.75),('A5',1.75,8)]); hits(s,o+3.5,'A')
    lead(s,o+5.5,[('G5',.5),('F#5',.5),('E5',1),('C#5',.5),('E5',1)]); 
    lead(s,o+8.5,[('A4',.5),('D5',.5),('E5',.75),('D5',.75),('F#5',1.4,6)]); hits(s,o+11.5,'E',84)
    lead(s,o+12.5,[('G5',.5),('F#5',.5),('E5',.75),('D5',.75),('C#5',.5),('E5',.5),('F#5',3,4)])
    for i,p in enumerate(['A5','C#6','E6','A6']): s.note(6,o+17+i*.25,p,3,60)
    s.render('drive-open',13.8,3.9,-19,.5,.35)
def drive_close():
    s=Song(102,6); band(s); o=0; s.o=4
    bar(s,-4,['D'])
    bar(s,o,['G'],crash=True); bar(s,o+4,['F#','B']); bar(s,o+8,['E','A'],fill=True); last(s,o+12)
    lead(s,o+.5,[('A4',.5),('D5',.5),('E5',.75),('D5',.75),('A5',1.4,8)])
    lead(s,o+4.5,[('A5',.5),('E5',.5),('D5',1),('C#5',.5),('A4',1.4)]); hits(s,o+7.5,'E',84)
    lead(s,o+8.5,[('B4',.5),('D5',.5),('E5',.75),('F#5',.75),('E5',.5),('C#5',.5),('D5',4,4)])
    for i,p in enumerate(['A5','C#6','E6','F#6','A6']): s.note(6,o+13+i*.25,p,4,58)
    s.render('drive-close',15.4,5,-19,.55,.4,fin=2.6,head=2.6)

# ---------- 공간: 춥지만 따뜻하게, 조금 밝고 조금 아련하게. 옛날 샹송·재즈 발라드처럼(작가: 「붉은 돼지」 음악 같은 느낌. 선율은 새로 씀)
# 베이스가 레-도#-시-라-솔로 한 계단씩 내려가고, 솔장조가 솔단조로 흐려졌다가 돌아온다 ----------
SOFT='lowpass=f=4200:p=1,treble=g=-3.5:f=2400,bass=g=1.5:f=180,'
def strings(s,chs,pts):
    s.inst(1,49,66,64,80); s.inst(2,42,86,80,70); s.inst(3,41,50,46,75)      # 느린 현, 첼로, 비올라
    for b,d,lo,hi in chs:
        s.note(2,b,lo,d+.1,60,.0)
        for p in hi: s.note(1,b,p,d+.15,56,.0)
        s.note(3,b,hi[-1],d+.1,48,.0)
    for c in(1,2,3): s.swell(c,pts)
def left(s,chs,vel):      # 왼손: 낮은음 하나, 그 위로 벌린 화음을 천천히
    for b,d,lo,hi in chs:
        s.note(0,b,lo,d,vel+2)
        for k,p in enumerate(hi): s.note(0,b+.5+.5*(k%3),p,max(.6,d-.5-.5*k),vel-6-k)
def space_open():
    s=Song(62.5,8); s.inst(0,0,78,60,62)
    ch=[(.1,1.9,'D3',['A3','C#4']),(2,2,'C#3',['Bb3','E4']),(4,2,'B2',['F#3','D4']),(6,2,'A2',['F#3','C4']),(8,2,'G2',['D3','B3']),(10,2,'G2',['D3','Bb3']),(12,2,'E2',['D3','G3']),(14,2,'A2',['G3','C#4']),(16,8,'D2',['A2','F#3','A3'])]
    strings(s,[(0 if b<1 else b,d,lo,hi) for b,d,lo,hi in ch],[(0,36),(4,54),(9,84),(13,74),(16.5,86),(21,48)])
    s.pedal(0,[.1,2,4,6,8,10,12,14,16]); left(s,ch,40)
    line(s,0,.5,[('A3',.5,-4),('D4',.5),('E4',.5,2),('F#4',1.25,5),('E4',.25,-3),('C#4',.5,-3)],54)
    line(s,0,4,[('B3',.5,-3),('D4',.5),('F#4',.5,2),('A4',1.75,6),('G4',.25,-2),('F#4',.5,-3)],55)
    line(s,0,8,[('G4',.33),('B4',.33,3),('D5',1.34,8),('Bb4',1.25,1),('A4',.25,-3),('G4',.5,-4)],56)
    line(s,0,12,[('F#4',.5,-3),('G4',.5),('B4',.8,4),('A4',.3,-1),('F#4',1,-2),('E4',.95,-5)],53)
    s.note(0,16.12,'D4',6,49); s.note(0,18,'A4',4,35); s.note(0,18.66,'E5',4,27)
    s.render('space-open',19.6,4.6,-22,.7,.45,SOFT)
def space_close():
    s=Song(57,9); s.inst(0,0,78,60,66); s.o=3
    s.pedal(0,[-2.9]); arp(s,0,-2.9,['G2','D3','B3','D4','B3','D3'],.5,38,3)
    ch=[(.1,1.9,'G2',['D3','B3']),(2,2,'G2',['D3','Bb3']),(4,2,'F#2',['D3','A3']),(6,2,'B2',['A3','Eb4']),(8,2,'E2',['D3','G3']),(10,2.1,'A2',['G3','C#4']),(12.1,9,'D2',['A2','F#3','A3'])]
    strings(s,[(-3 if b<1 else b,5 if b<1 else d,lo,hi) for b,d,lo,hi in ch],[(-3,50),(0,48),(4,66),(7,78),(12.5,84),(19,44)])
    s.pedal(0,[.1,2,4,6,8,10,12.1]); left(s,ch,38)
    line(s,0,.5,[('G4',.5,-3),('B4',.5),('D5',.5,4),('Bb4',1.25,3),('A4',.25,-3),('G4',.5,-3)],53)
    line(s,0,4,[('A4',1.25,3),('F#4',.25,-3),('D4',.5,-2),('Eb4',.5,-2),('F#4',.5),('A4',1,3)],53)
    line(s,0,8,[('G4',1.25,2),('F#4',.25,-3),('E4',.5,-2),('B3',.5,-4),('D4',.6,-2),('C#4',.95,-3)],51)
    s.note(0,12.25,'D4',7,47); s.note(0,14.4,'A4',5,32); s.note(0,15.1,'E5',5,25)
    s.render('space-close',23.4,6,-23,.7,.45,SOFT,fin=3.4)
if __name__=='__main__':
    for f in(night_open,night_close,drive_open,drive_close,space_open,space_close): f()
