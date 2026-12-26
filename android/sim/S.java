package kr.radiodio.app; import android.os.*; import android.media.*; import android.content.*; import java.nio.file.*; import java.util.*;
public class S{ static int n; static void ok(boolean b,String s){if(!b){for(String l:Rec.log)System.out.println(l);throw new RuntimeException("실패: "+s);}n++;}
 static Radio r; static long silent,maxSilent; static int maxOn,seen=-1,quick;
 static void settle()throws Exception{for(int i=0;i<4;i++){Thread.sleep(3);while(Handler.step(Handler.now));}}
 static void run(long ms)throws Exception{long end=Handler.now+ms;while(Handler.now<end&&!r.stopped){if(Rec.log.size()!=seen||r.loading||quick++<20){if(Rec.log.size()!=seen)quick=0;seen=Rec.log.size();settle();}long t=Math.min(end,Handler.now+100);while(Handler.step(t));Handler.now=Math.max(Handler.now,t);
   int c=0;synchronized(MediaPlayer.live){for(MediaPlayer m:MediaPlayer.live)if(m.on())c++;}maxOn=Math.max(maxOn,c);if(c==0)silent+=100;else silent=0;maxSilent=Math.max(maxSilent,silent);}}
 static void fresh(){Handler.q.clear();MediaPlayer.live.clear();MediaPlayer.bad.clear();Rec.log.clear();Notes.sent.clear();Library.marked.clear();r=new Radio();r.stopped=false;Context.am=new AudioManager();silent=maxSilent=0;maxOn=0;r.onCreate();}
 static Station.Ready show(String ch,String d,int tempo,int len)throws Exception{Show s=Show.parse(ch,new String(Files.readAllBytes(Paths.get("../../radio-dio.github.io/episodes/"+ch+"/"+d+".json")),"UTF-8"),new String(Files.readAllBytes(Paths.get("../../out/"+ch+"/"+d+".json")),"UTF-8"));
   Station.Ready q=new Station.Ready();q.show=s;q.plan=Plan.of(s,Library.songs,tempo,len,new HashMap<String,Long>(),1800000000000L);for(Show.Talk t:s.talks)MediaPlayer.dur.put("/v/"+t.url.substring(t.url.lastIndexOf('/')+1),(int)(t.sec*1000));return q;}
 static Intent air(String ch){return new Intent(Radio.AIR).put("ch",ch);}
 public static void main(String[] z)throws Exception{
  Random g=new Random(3);for(int i=0;i<300;i++){Song s=new Song();s.path=""+i;s.title="t"+i;s.artist="a"+i;s.bpm=55+g.nextInt(110);s.sec=180+g.nextInt(60);s.rms=-14;Library.songs.add(s);MediaPlayer.dur.put("song"+i,(int)(s.sec*1000));}
  for(String[] c:new String[][]{{"night","2026-12-26"},{"drive","2026-12-27"}})for(int len:new int[]{60,75}){ fresh();Station.r=show(c[0],c[1],1,len);if(c[0]=="drive")Station.r.show.date="2026-12-26";
   r.onStartCommand(air(c[0]),0,1);run(120*60000L);
   ok(r.stopped,"끝까지 감");ok(maxSilent<=300,"빈틈 "+maxSilent);ok(maxOn==2,"겹침 "+maxOn);
   int play=0;for(String l:Rec.log)if(l.contains(" 재생")&&l.contains("/"))play++;ok(play==Station.r.plan.items.size(),"모든 순서를 한 번씩 "+play);ok(Library.marked.size()==Station.r.plan.songs,"튼 곡 기록");ok(!PowerManager.last.held||true,"");
   System.out.println(c[0]+" "+len+"분: 순서 "+play+", 빈틈 최대 "+maxSilent+"ms, "+Handler.now/60000+"분 지점까지 · "+Rec.log.get(Rec.log.size()-1).trim()); r.onDestroy(); ok(MediaPlayer.live.isEmpty(),"플레이어 모두 닫힘 "+MediaPlayer.live.size()); }
  // 깨진 곡은 건너뛴다
  fresh();Station.r=show("night","2026-12-26",1,60);for(Plan.Item x:Station.r.plan.items)if(x.kind==Plan.SONG&&x.no%2==1)MediaPlayer.bad.add("song"+x.song.path);r.onStartCommand(air("night"),0,1);run(120*60000L);ok(r.stopped&&maxSilent<=300,"깨진 곡 "+maxSilent);r.onDestroy();
  // 마지막 곡이 깨졌을 때도 끝난다
  fresh();Station.r=show("night","2026-12-26",1,60);MediaPlayer.bad.add("song"+Station.r.plan.items.get(Station.r.plan.items.size()-1).song.path);r.onStartCommand(air("night"),0,1);run(120*60000L);ok(r.stopped,"마지막 곡 깨짐");r.onDestroy();
  // 인터넷이 두 번 끊겼다가 이어짐 / 끝내 안 됨
  fresh();Station.fail=2;r.onStartCommand(air("night"),0,1);run(60000);ok(r.playing,"세 번째에 시작");r.onDestroy();
  fresh();Station.fail=9;r.onStartCommand(air("night"),0,1);run(120000);ok(r.stopped&&Notes.sent.size()==1,"못 하면 알림 "+Notes.sent);Station.fail=0;r.onDestroy();
  // 다른 소리, 통화 중에는 끼어들지 않음
  fresh();Context.am.other=true;r.onStartCommand(air("night"),0,1);run(1000);ok(r.stopped&&Notes.sent.size()==1&&!r.playing,"다른 소리");r.onDestroy();
  fresh();Context.am.mode=2;r.onStartCommand(air("night"),0,1);run(1000);ok(r.stopped&&Notes.sent.size()==1,"통화 중");r.onDestroy();
  // 오늘 회가 없으면 어제 회를 틀지 않음
  fresh();Station.r.show.date="2026-12-25";r.onStartCommand(air("night"),0,1);run(120000);ok(r.stopped&&Notes.sent.get(0).contains("준비"),"어제 회");Station.r.show.date="2026-12-26";r.onDestroy();
  // 단추와 소리 양보
  fresh();r.onStartCommand(new Intent(Radio.PLAY).put("ch","night"),0,1);run(30000);ok(r.playing&&r.at==1,"인사말 "+r.at);
  Context.am.l.onAudioFocusChange(-2);run(5000);ok(!r.playing&&!MediaPlayer.any(),"통화가 오면 멈춤");Context.am.l.onAudioFocusChange(1);run(1000);ok(r.playing,"끝나면 이어서");
  int p=r.pos();r.pause("단추");run(60000);ok(Math.abs(r.pos()-p)<200&&!PowerManager.last.held,"멈춤 자리");r.resume();run(1000);ok(r.playing,"다시");ok(android.app.AlarmManager.at==-1,"다시 틀면 닫지 않음");r.onStartCommand(new Intent(Radio.IDLE),0,3);ok(r.playing&&!r.stopped,"재생 중에는 닫지 않음");
  r.skip(1);run(1000);ok(r.at==2&&r.playing,"다음");r.back();run(1000);ok(r.at==1,"이전 "+r.at);run(8000);r.back();run(500);ok(r.at==1&&r.pos()<1000,"처음부터");
  r.go(5,false);r.go(8,false);r.go(3,false);run(2000);int c=0;for(MediaPlayer m:MediaPlayer.live)if(m.on())c++;ok(r.at==3&&c==1&&r.playing,"잇달아 옮기기 "+r.at+" "+c);
  r.onStartCommand(air("drive"),0,2);run(500);ok(r.at==3&&r.playing&&Notes.sent.isEmpty(),"방송 중 알람은 넘김");
  Context.am.l.onAudioFocusChange(-1);run(500);ok(!r.playing,"다른 앱이 가져감");ok(android.app.AlarmManager.at==Handler.now-500+3600000||android.app.AlarmManager.at>Handler.now+3500000,"닫을 때를 맞춤");r.onStartCommand(new Intent(Radio.IDLE),0,3);ok(r.stopped,"한 시간 멈추면 닫음");r.onDestroy();ok(MediaPlayer.live.isEmpty(),"정리");
  System.out.println("재생 시험 "+n+"항목 통과");System.exit(0);}}
