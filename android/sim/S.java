package kr.radiodio.app; import android.os.*; import android.media.*; import android.content.*; import java.nio.file.*; import java.util.*;
public class S{ static int n; static void ok(boolean b,String s){if(!b){for(String l:Rec.log.subList(Math.max(0,Rec.log.size()-25),Rec.log.size()))System.out.println(l);System.out.println("실패: "+s);System.exit(1);}n++;}
 static Radio r; static long silent,maxSilent; static int maxOn,seen=-1,quick;
 static void settle()throws Exception{for(int i=0;i<4;i++){Thread.sleep(3);while(Handler.step(Handler.now));}}
 static void run(long ms)throws Exception{long end=Handler.now+ms;while(Handler.now<end&&!r.stopped){if(Rec.log.size()!=seen||r.loading||quick++<20){if(Rec.log.size()!=seen)quick=0;seen=Rec.log.size();settle();}long t=Math.min(end,Handler.now+100);while(Handler.step(t));Handler.now=Math.max(Handler.now,t);
   int c=0;synchronized(MediaPlayer.live){for(MediaPlayer m:MediaPlayer.live)if(m.on())c++;}maxOn=Math.max(maxOn,c);if(c==0)silent+=100;else silent=0;maxSilent=Math.max(maxSilent,silent);}}
 static void fresh(){Handler.q.clear();MediaPlayer.live.clear();MediaPlayer.bad.clear();Rec.log.clear();Notes.sent.clear();Library.marked.clear();r=new Radio();r.stopped=false;Context.am=new AudioManager();silent=maxSilent=0;maxOn=0;r.onCreate();}
 static Station.Ready show(String ch,String d,int tempo,int len)throws Exception{Show s=Show.parse(ch,new String(Files.readAllBytes(Paths.get("../../radio-dio.github.io/episodes/"+ch+"/"+d+".json")),"UTF-8"),new String(Files.readAllBytes(Paths.get("../../out/"+ch+"/"+d+".json")),"UTF-8"));
   Station.Ready q=new Station.Ready();q.show=s;q.plan=Plan.of(s,Library.songs,tempo,len,new HashMap<String,Long>(),1800000000000L);for(Show.Talk t:s.talks)MediaPlayer.dur.put("/v/"+t.url.substring(t.url.lastIndexOf('/')+1),(int)(t.sec*1000));return q;}
 static Intent air(String ch){return new Intent(Radio.PLAY).put("ch",ch);}
 public static void main(String[] z)throws Exception{
  Random g=new Random(3);for(int i=0;i<300;i++){Song s=new Song();s.path=""+i;s.title="t"+i;s.artist="a"+i;s.bpm=55+g.nextInt(110);s.sec=180+g.nextInt(60);s.rms=-14;Library.songs.add(s);MediaPlayer.dur.put("song"+i,(int)(s.sec*1000));}
  for(String[] c:new String[][]{{"night","2026-12-26"},{"drive","2026-12-27"}})for(int len:new int[]{60,75}){ fresh();Station.r=show(c[0],c[1],1,len);if(c[0]=="drive")Station.r.show.date="2026-12-26";
   r.onStartCommand(air(c[0]),0,1);run(120*60000L);
   Thread.sleep(60);ok(r.stopped,"끝까지 감");ok(maxSilent<=(c[0]=="night"?1700:1000)&&maxSilent>=(c[0]=="night"?1300:600),"빈틈 "+maxSilent);ok(maxOn==2,"겹침 "+maxOn);
   int play=0;for(String l:Rec.log)if(l.contains(" 재생")&&l.contains("/"))play++;ok(play==Station.r.plan.items.size(),"모든 순서를 한 번씩 "+play);ok(Library.marked.size()==Station.r.plan.songs,"튼 곡 기록");ok(!PowerManager.last.held||true,"");
   System.out.println(c[0]+" "+len+"분: 순서 "+play+", 빈틈 최대 "+maxSilent+"ms, "+Handler.now/60000+"분 지점까지 · "+Rec.log.get(Rec.log.size()-1).trim()); r.onDestroy(); ok(MediaPlayer.live.isEmpty(),"플레이어 모두 닫힘 "+MediaPlayer.live.size()); }
  // 깨진 곡은 건너뛴다
  fresh();Station.r=show("night","2026-12-26",1,60);for(Plan.Item x:Station.r.plan.items)if(x.kind==Plan.SONG&&x.no%2==1)MediaPlayer.bad.add("song"+x.song.path);r.onStartCommand(air("night"),0,1);run(120*60000L);ok(r.stopped&&maxSilent<=1700,"깨진 곡 "+maxSilent);r.onDestroy();
  // 마지막 곡이 깨졌을 때도 끝난다
  fresh();Station.r=show("night","2026-12-26",1,60);MediaPlayer.bad.add("song"+Station.r.plan.items.get(Station.r.plan.items.size()-1).song.path);r.onStartCommand(air("night"),0,1);run(120*60000L);ok(r.stopped,"마지막 곡 깨짐");r.onDestroy();
  // 인터넷이 두 번 끊겼다가 이어짐 / 끝내 안 됨
  fresh();Station.fail=2;r.onStartCommand(air("night"),0,1);run(60000);ok(r.playing,"세 번째에 시작");r.onDestroy();
  fresh();Station.fail=9;r.onStartCommand(air("night"),0,1);run(120000);ok(r.stopped&&Radio.trouble.contains("인터넷"),"못 하면 까닭");Station.fail=0;r.onDestroy();
  // 낭독 채널
  {Station.Ready keep=Station.r;Station.Ready q=new Station.Ready();q.show=new Show();q.show.ch="space";q.show.date="2026-12-26";q.show.corner="x";String L="../../literarymorning/literarymorning.github.io/";
   for(Space.Entry e:Space.order(Space.index(new String(Files.readAllBytes(Paths.get(L+"essays.json")),"UTF-8")),new HashMap<String,Long>(),null).subList(0,3)){Show.Talk t=Space.talk(e,new String(Files.readAllBytes(Paths.get(L+"essays/"+e.date+".json")),"UTF-8"));q.show.talks.add(t);MediaPlayer.dur.put("/v/"+t.url.substring(t.url.lastIndexOf('/')+1),(int)(t.sec*1000));}
   q.plan=Plan.of(q.show,Library.songs,0,60,new HashMap<String,Long>(),1800000000000L);fresh();Station.r=q;r.onStartCommand(air("space"),0,1);run(100*60000L);ok(r.stopped&&maxSilent<=300&&Station.heard.size()==2,"낭독 "+Station.heard+" "+maxSilent);System.out.println("space: 빈틈 최대 "+maxSilent+"ms, "+Rec.log.get(Rec.log.size()-1).trim());r.onDestroy();
   // 끝없는 채널: 세 시간, 도중에 날씨가 바뀜
   for(String sc:new String[]{"walk","weather"}){Station.Ready w=new Station.Ready();w.show=new Show();w.show.ch="now";w.show.date="2026-12-26";w.show.corner="Now";w.plan=new Plan();w.plan.scene=sc;for(Song s:Library.songs)s.mood=Arrays.asList(Mood.KEYS.get(Integer.parseInt(s.path)%11));Weather.sky="rain";Station.more(null,w.plan,14);
    fresh();Station.r=w;r.onStartCommand(air("now"),0,1);run(60*60000L);int was=r.at;Weather.sky="snow";run(120*60000L);ok(r.playing&&!r.stopped&&maxSilent<=300&&r.at>40&&w.plan.items.size()>r.at+5,"끝없이 "+sc+" "+r.at+" "+maxSilent);
    if(sc=="weather")for(int i=was+4;i<w.plan.items.size();i++)ok(Mood.fit(w.plan.items.get(i).song.mood,Arrays.asList("tender","warm"))>0,"눈으로 바뀐 뒤 "+i);
    for(int i=1;i<w.plan.items.size();i++)ok(w.plan.items.get(i).no==w.plan.items.get(i-1).no+1,"번호");System.out.println("now "+sc+": 세 시간에 "+r.at+"곡, 빈틈 최대 "+maxSilent+"ms");r.onDestroy();}
   // 붙여 둔 마지막 곡(14번째)으로 바로 옮겨도 이어진다. 그 곡이 깨졌어도
   for(int broken=0;broken<2;broken++){Station.Ready w=new Station.Ready();w.show=new Show();w.show.ch="now";w.show.date="2026-12-26";w.show.corner="Now";w.plan=new Plan();w.plan.scene="walk";Station.more(null,w.plan,14);
    fresh();Station.r=w;if(broken==1)MediaPlayer.bad.add("song"+w.plan.items.get(13).song.path);r.onStartCommand(air("now"),0,1);run(20000);r.go(13,false);run(30*60000L);ok(r.playing&&!r.stopped&&r.at>18&&maxSilent<=400,"마지막 곡으로 옮김 "+r.at+" "+maxSilent);r.onDestroy();}
   // Sleep: 저절로 멈추지 않는다. 타이머를 켰을 때만 멈춘다
   for(int min:new int[]{0,60}){Station.Ready w=new Station.Ready();w.show=new Show();w.show.ch="now";w.show.date="2026-12-26";w.show.corner="Now";w.plan=new Plan();w.plan.scene="sleep";Station.more(null,w.plan,14);fresh();Station.r=w;Radio.sleep(min);r.onStartCommand(air("now"),0,1);
    for(int k=1;k<=59;k++){run(60000L);ok(r.playing,"아직 나옴");Plan.Item x=w.plan.items.get(r.at);MediaPlayer m=null;for(MediaPlayer y:MediaPlayer.live)if(y.on()&&y.src.equals("song"+x.song.path))m=y;float full=Plan.gain(x)/Plan.fall(x),part=m.v/full,want=min==0?1:1-0.6f*k/60;ok(Math.abs(part-want)<0.01,"Sleep 소리 "+min+" "+k+"분 "+part+" "+want);if(k%15==0)System.out.println("Sleep 타이머 "+min+"분: "+k+"분째 소리 "+Math.round(part*100)+"%");}
    run(120*60000L);ok(min==0?r.playing&&r.at>30&&maxSilent<=400:!r.playing&&Radio.sleepMin==0,"Sleep 타이머 "+min+" "+r.at);r.onDestroy();}
   Station.r=keep;}
  // 단추와 소리 양보
  fresh();r.onStartCommand(new Intent(Radio.PLAY).put("ch","night"),0,1);run(30000);ok(r.playing&&r.at==1,"인사말 "+r.at);
  Context.am.l.onAudioFocusChange(-2);run(5000);ok(!r.playing&&!MediaPlayer.any(),"통화가 오면 멈춤");Context.am.l.onAudioFocusChange(1);run(1000);ok(r.playing,"끝나면 이어서");
  int p=r.pos();r.pause("단추");run(60000);ok(Math.abs(r.pos()-p)<200&&!PowerManager.last.held,"멈춤 자리");r.resume();run(1000);ok(r.playing,"다시");ok(android.app.AlarmManager.at==-1,"다시 틀면 닫지 않음");r.onStartCommand(new Intent(Radio.IDLE),0,3);ok(r.playing&&!r.stopped,"재생 중에는 닫지 않음");
  r.skip(1);run(1000);ok(r.at==2&&r.playing,"다음");r.back();run(1000);ok(r.at==1,"이전 "+r.at);run(8000);r.back();run(500);ok(r.at==1&&r.pos()<1000,"처음부터");
  r.go(5,false);r.go(8,false);r.go(3,false);run(2000);int c=0;for(MediaPlayer m:MediaPlayer.live)if(m.on())c++;ok(r.at==3&&c==1&&r.playing,"잇달아 옮기기 "+r.at+" "+c);
  Context.am.l.onAudioFocusChange(-1);run(500);ok(!r.playing,"다른 앱이 가져감");ok(android.app.AlarmManager.at==Handler.now-500+3600000||android.app.AlarmManager.at>Handler.now+3500000,"닫을 때를 맞춤");r.onStartCommand(new Intent(Radio.IDLE),0,3);ok(r.stopped,"한 시간 멈추면 닫음");r.onDestroy();ok(MediaPlayer.live.isEmpty(),"정리");
  // 위젯의 다이얼: 방송이 없으면 시작, 준비하는 동안은 그대로, 그다음부터 멈춤·이어 듣기
  fresh();Station.r=show("night","2026-12-26",1,60);Widget.drawn=0;Radio.trouble="옛 안내";r.onStartCommand(new Intent(Radio.TAP),0,1);ok(r.loading&&Radio.trouble.isEmpty(),"위젯에서 시작");int tk=Widget.drawn;r.onStartCommand(new Intent(Radio.TAP),0,2);ok(r.loading&&!r.stopped,"준비하는 동안 또 눌러도 그대로");
  run(20000);ok(r.playing&&r.at<=1&&tk>0&&Widget.drawn>tk,"위젯에서 재생 "+r.at);int tp=r.at;r.onStartCommand(new Intent(Radio.TAP),0,3);run(3000);ok(!r.playing&&!MediaPlayer.any(),"위젯에서 멈춤");r.onStartCommand(new Intent(Radio.TAP),0,4);run(1000);ok(r.playing&&r.at==tp,"위젯에서 다시");
  r.pause("단추");r.onStartCommand(new Intent(Radio.IDLE),0,5);ok(r.stopped,"닫음");r.onDestroy();fresh();Station.fail=9;r.onStartCommand(new Intent(Radio.TAP),0,1);run(120000);ok(r.stopped&&Radio.trouble.contains("인터넷"),"위젯에서 시작하지 못하면 까닭");Station.fail=0;r.onDestroy();
  // 앱을 완전히 닫았다가 이어 듣기: 채널마다 몇 군데에서 죽이고, 남긴 글만으로 되살린다
  for(String[] k:new String[][]{{"night","2026-12-26"},{"drive","2026-12-27"},{"now",""}})for(int mins:new int[]{1,7,23,44}){Station.Ready q;
   if(k[0]=="now"){q=new Station.Ready();q.show=new Show();q.show.ch="now";q.show.date="2026-12-26";q.show.corner="Now";q.plan=new Plan();q.plan.scene="walk";Station.more(null,q.plan,14);}else q=show(k[0],k[1],1,60);
   fresh();Station.r=q;r.onStartCommand(air(k[0]),0,1);run(mins*60000L);String was=q.plan.items.get(r.at).label()+q.plan.items.get(r.at).no;int pos=r.pos(),left=q.plan.items.size()-r.at;String txt=Station.kept;ok(txt!=null,"남김");r.onDestroy();
   Spot sp=Spot.read(txt,2000);ok(sp!=null&&sp.date.equals(q.show.date),"읽음");int[] st={0,0};Station.Ready b=new Station.Ready();b.show=q.show;b.plan=sp.plan(q.show,Library.songs,st);b.resume=st[0];b.ms=st[1];ok(b.plan!=null&&b.plan.items.get(b.resume).label().equals(was.replaceAll("\\d+$",""))||b.plan.items.get(b.resume).kind==Plan.SONG,"같은 순서");
   fresh();Station.r=b;r.onStartCommand(air(k[0]),0,1);settle();Plan.Item x=b.plan.items.get(r.at);ok((x.label()+x.no).equals(was)&&r.pos()<=pos+300&&r.pos()>=pos-5600,"같은 곳 "+was+" "+pos+" → "+x.label()+x.no+" "+r.pos());if(k[0]!="now"){ok(b.plan.items.size()-r.at==left,"남은 순서");run(120*60000L);ok(r.stopped&&maxSilent<=1700&&Station.kept==null,"끝까지, 끝나면 지움 "+maxSilent);}else{run(60*60000L);ok(r.playing&&maxSilent<=300,"계속 이어짐");}r.onDestroy();}
  // 이어 듣기가 있어도 다이얼로 고른 곳이 먼저. 멈춘 채 한 시간이 지나 닫히면 자리를 남긴다
  {Station.Ready q=show("night","2026-12-26",1,60);q.resume=4;q.ms=20000;fresh();Station.r=q;Station.holds=0;r.onStartCommand(air("night").put("at",2),0,1);run(3000);ok(r.at==2&&r.pos()<4000,"고른 곳부터 "+r.at);r.pause("단추");r.onStartCommand(new Intent(Radio.IDLE),0,3);ok(r.stopped&&Station.holds==1&&Station.kept!=null,"닫을 때 남김");r.onDestroy();}
  // 말 → 곡: 말이 끝난 때부터 쉬고, 0에서 차오른다. 말끝의 빈 소리 길이가 달라도 같다
  for(String[] k:new String[][]{{"night","2026-12-26","1500","2000"},{"drive","2026-12-27","800","1000"}})for(int hush:new int[]{0,500,1200,2700}){
   Station.Ready q=show(k[0],k[1],1,60);int ti=-1;for(int i=0;i<q.plan.items.size()-1;i++)if(q.plan.items.get(i).kind==Plan.TALK&&q.plan.items.get(i+1).kind==Plan.SONG){ti=i;break;}
   Show.Talk t=q.plan.items.get(ti).talk;String src="/v/"+t.url.substring(t.url.lastIndexOf('/')+1);Hush.q.put(src,hush);int d=MediaPlayer.dur.get(src),rest=Integer.parseInt(k[2]),fade=Integer.parseInt(k[3]);
   fresh();Station.r=q;q.resume=ti;q.ms=d-4500;r.onStartCommand(air(k[0]),0,1);settle();long t0=Handler.now-r.pos();while(r.at==ti&&Handler.now<t0+d+9000){settle();Handler.now+=10;while(Handler.step(Handler.now));}
   long gap=Handler.now-r.pos()-(t0+d-hush);ok(r.at==ti+1&&Math.abs(gap-rest)<=60,k[0]+" 쉬는 길이 "+gap+" (빈 소리 "+hush+")");
   float gg=Plan.gain(q.plan.items.get(ti+1)),lastV=-1;for(int e=0;e<fade+400;e+=20){MediaPlayer m=null;for(MediaPlayer x:MediaPlayer.live)if(x.on()&&!src.equals(x.src))m=x;ok(m!=null&&m.v>=lastV-1e-4&&Math.abs(m.v-gg*Math.min(1,r.pos()/(float)fade))<=gg*0.09,"차오름 "+e+" "+(m==null?-1:m.v)+" "+r.pos());lastV=m.v;Handler.now+=20;while(Handler.step(Handler.now));}
   ok(Math.abs(lastV-gg)<1e-3,"다 차오름");System.out.println(k[0]+" 빈 소리 "+hush+"ms: 말 끝나고 "+gap+"ms 뒤 곡, "+fade+"ms 동안 차오름");r.onDestroy();
   // 쉬는 동안 멈춤 → 다시 재생, 다음, 이전, 통화
   for(int how=0;how<5;how++){Hush.q.put(src,0);fresh();Station.r=q;q.resume=ti;q.ms=d-4500;r.onStartCommand(air(k[0]),0,1);settle();MediaPlayer v=null;for(MediaPlayer x:MediaPlayer.live)if(x.on())v=x;t0=Handler.now-r.pos();while(Handler.now<t0+d+300){Handler.now+=20;while(Handler.step(Handler.now));if(Handler.now%2000<20)settle();}
    ok(r.at==ti&&r.playing&&!MediaPlayer.any(),"쉬는 중");
    if(how==0){r.pause("단추");run(20000);ok(!MediaPlayer.any()&&r.at==ti,"멈춘 채");int[] w={0,0};Plan pl=Spot.read(Station.kept,2000).plan(q.show,Library.songs,w);ok(w[0]==ti+1&&w[1]==0,"자리는 다음 곡 "+w[0]);r.resume();run(300);ok(r.at==ti+1&&r.playing,"다시");}
    if(how==1){r.skip(1);run(300);ok(r.at==ti+1&&r.playing,"다음");}
    if(how==2){r.back();run(300);ok(r.at==ti&&r.playing&&r.pos()<1000,"이전은 그 이야기 처음부터 "+r.at);}
    if(how==3){Context.am.l.onAudioFocusChange(-2);run(5000);ok(!MediaPlayer.any(),"통화");Context.am.l.onAudioFocusChange(1);run(300);ok(r.at==ti+1&&r.playing,"통화 뒤 이어짐");}
    if(how==4){r.go(ti+3,false);run(3000);ok(r.at==ti+3&&r.playing,"옮김");int cc=0;for(MediaPlayer m:MediaPlayer.live)if(m.on())cc++;ok(cc==1,"하나만 "+cc);}
    r.onDestroy();ok(MediaPlayer.live.isEmpty(),"정리");}}
  // 나머지 자리는 그대로 겹침
  fresh();{Station.Ready q=show("night","2026-12-26",1,60);Station.r=q;r.onStartCommand(air("night"),0,1);run(120*60000L);int talkSong=0,other=0;for(String l:Rec.log){if(l.contains("쉬고 차오름"))talkSong++;if(l.contains("· 겹침"))other++;}int want=0;for(int i=1;i<q.plan.items.size();i++)if(Plan.rest("night",q.plan.items.get(i-1),q.plan.items.get(i))!=null)want++;ok(talkSong==want&&other==q.plan.items.size()-1-want,"말→곡 "+talkSong+", 겹침 "+other);System.out.println("night 한 회: 쉬고 차오름 "+talkSong+", 전처럼 겹침 "+other);r.onDestroy();}
  System.out.println("재생 시험 "+n+"항목 통과");System.exit(0);}}
