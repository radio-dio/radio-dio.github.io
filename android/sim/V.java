package kr.radiodio.app; import android.os.*; import android.media.*; import android.content.*; import java.util.*;
@SuppressWarnings("unchecked")
/** 위젯만으로 듣기. 채널·이어 듣기(Station, Spot)와 재생(Radio)은 앱의 것 그대로 */
public class V{static int n;static Radio r;static final Context app=new Context();
 static void ok(boolean b,String s){if(!b){for(String l:Rec.log.subList(Math.max(0,Rec.log.size()-25),Rec.log.size()))System.out.println(l);System.out.println("실패: "+s);System.exit(1);}n++;}
 static void settle()throws Exception{for(int i=0;i<6;i++){Thread.sleep(8);while(Handler.step(Handler.now));}}
 static int seen=-1,quick;
 static void run(long ms)throws Exception{long end=Handler.now+ms;while(Handler.now<end&&r!=null&&!Radio.stopped){if(Rec.log.size()!=seen||r.loading||quick++<15){if(Rec.log.size()!=seen)quick=0;seen=Rec.log.size();settle();}long t=Math.min(end,Handler.now+100);while(Handler.step(t));Handler.now=Math.max(Handler.now,t);}}
 /** 폰이 하는 일: 닫힌 서비스는 치우고, 없으면 새로 만든다 */
 static void bury(){if(r!=null&&Radio.stopped){r.onDestroy();r=null;}}
 static void send(String a){bury();if(r==null){r=new Radio();Radio.stopped=false;r.onCreate();}r.onStartCommand(new Intent(a),0,1);}
 static void dial()throws Exception{send(Radio.TAP);settle();}
 static boolean pick(String ch){boolean b=Station.choose(app,ch);Widget.draw(app,false);bury();return b;}
 /** 앱이 통째로 죽음. 글로 남긴 것만 남는다 */
 static void kill()throws Exception{java.lang.reflect.Field f=Station.class.getDeclaredField("ready");f.setAccessible(true);if(r!=null){Radio.stopped=true;r.onDestroy();r=null;}((Map<?,?>)f.get(null)).clear();}
 static void voices()throws Exception{for(String ch:new String[]{"night","drive","space"}){Station.Ready q=Station.peek(ch);if(q!=null)for(Show.Talk t:q.show.talks)if(t.url!=null)MediaPlayer.dur.put("/v/"+t.url.substring(t.url.lastIndexOf('/')+1),(int)(t.sec*1000));}}
 static String here(){Plan.Item x=r.plan.items.get(r.at);return r.ch+" "+r.show.date+" "+(r.plan.scene==null?r.at:x.no)+" "+x.kind+" "+x.label();}
 /** 끝나기 3초 안쪽에서 멈춘 것은 처음부터 튼다(Radio.start) */
 static void same(String was,int pos,int slack,String s){if(pos>=r.dur()-3000)pos=0;ok(r.playing&&here().equals(was)&&r.pos()>=pos-slack&&r.pos()<=pos+900,s+": "+was+" "+pos+" → "+here()+" "+r.pos());}
 /** 재생을 누른 뒤 소리가 날 때까지 다른 채널이나 다른 자리가 스치지 않는다 */
 static void steady(String ch,int needle){ok(Widget.all.size()>1,"그림");for(Face.Card k:Widget.all){ok(k.ch.equals(ch),"재생을 누르자 "+ch+" 대신 "+k.ch+"이(가) 스침");if(needle>=0)ok(k.at==needle,"바늘이 튐 "+ch+" "+needle+" → "+k.at);}}
 static int sounding(){int c=0;for(MediaPlayer m:MediaPlayer.live)if(m.on())c++;return c;}
 static void age(String ch,int min){Station.peek(ch).at-=min*60000L;}
 public static void main(String[] z)throws Exception{
  Random g=new Random(3);for(int i=0;i<400;i++){Song s=new Song();s.path=""+i;s.title="t"+i;s.artist="a"+i;s.bpm=55+g.nextInt(110);s.sec=180+g.nextInt(60);s.rms=-14;s.mood=Arrays.asList(Mood.KEYS.get(i%11));Library.songs.add(s);MediaPlayer.dur.put("song"+i,(int)(s.sec*1000));}
  for(String ch:new String[]{"night","drive","space"})Station.load(app,ch);voices();kill();                 // 목소리 길이만 알아 둔다
  // 채널을 누르면 위젯의 채널만 바뀐다
  Widget.draw(app,true);ok(Widget.card.ch.equals("night"),"처음은 Night");
  for(String ch:new String[]{"drive","space","now","night","drive"}){ok(pick(ch)&&Widget.card.ch.equals(ch)&&Station.channel(app).equals(ch)&&r==null&&Radio.me==null&&!Widget.card.air,"고르기만 "+ch);Station.glance(app);Widget.draw(app,false);ok(!Widget.card.title.isEmpty()&&!Widget.card.title.equals("RADIODIO"),"제목 "+Widget.card.title);System.out.println("고름 "+ch+" → "+Widget.card.title+" / "+Widget.card.sub);}
  ok(!pick("drive"),"같은 채널은 그대로");
  // 네 채널을 오가며 듣던 자리부터
  Map<String,String> was=new HashMap<String,String>();Map<String,Integer> at=new HashMap<String,Integer>();
  String[] turn={"drive","night","now","space"};
  for(int lap=0;lap<4;lap++)for(String ch:turn){
   pick(ch);ok(sounding()==0,"고르기만 하면 조용함");int needle=Widget.card.at;bury();Widget.all.clear();dial();run(300);steady(ch,needle);ok(r.playing&&r.ch.equals(ch)&&sounding()==1&&Widget.card.air&&Widget.card.ch.equals(ch),"재생 "+ch);
   if(was.containsKey(ch))same(was.get(ch),at.get(ch),400,"듣던 자리 "+ch);else ok(r.at==0,"처음부터 "+ch);
   run((3+lap*4)*60000L+7000*lap);was.put(ch,here());at.put(ch,r.pos());
   if(lap%2==1){dial();ok(!r.playing&&sounding()==0&&!Widget.card.air,"다이얼로 멈춤");dial();same(was.get(ch),at.get(ch),400,"다이얼로 다시");was.put(ch,here());at.put(ch,r.pos());}
   ok(!pick(ch)&&r.playing,"듣는 채널을 또 눌러도 그대로 나옴");}
  System.out.println("네 채널을 네 바퀴 오가며 이어 듣기: "+was);
  // 재생을 누르고 소리가 나기도 전에 마음을 바꿔도 자리를 잃지 않는다
  for(String ch:new String[]{"drive","night"}){String o=ch=="drive"?"night":"drive";pick("now");bury();pick(ch);send(Radio.TAP);Thread.sleep(40);for(int i=0;i<2;i++)Handler.step(Handler.now);pick(o);bury();pick(ch);dial();run(300);same(was.get(ch),at.get(ch),400,"서둘러 바꿈 "+ch);was.put(ch,here());at.put(ch,r.pos());}
  // 앱이 죽은 뒤에도
  for(String ch:turn){pick(ch);bury();dial();run(4*60000L);String w=here();int p=r.pos();kill();Widget.draw(app,true);ok(Widget.card.ch.equals(ch)&&!Widget.card.air,"죽은 뒤 위젯 "+ch);dial();run(300);same(w,p,5600,"죽은 뒤 이어 듣기 "+ch);was.put(ch,here());at.put(ch,r.pos());}
  // 인터넷이 끊겨도 짜 둔 순서가 있으면 이어서, 앱까지 죽었으면 까닭을 보이고, 다른 채널을 고르면 지운다
  pick("night");bury();dial();run(60000);String w=here();int p=r.pos();pick("drive");bury();age("night",50);Net.off=true;pick("night");dial();run(300);same(w,p,400,"인터넷 없이");
  kill();dial();run(30000);ok(Radio.stopped&&Widget.card.sub.contains("인터넷"),"까닭 "+Widget.card.sub);pick("drive");ok(Radio.trouble.isEmpty()&&!Widget.card.sub.contains("인터넷"),"까닭을 지움");Net.off=false;kill();pick("night");dial();run(300);same(w,p,5600,"다시 이어짐");
  // 어젯밤 회를 다 들었고 앱은 살아 있는데, 그 사이 새 회가 올라왔으면 새 회
  kill();Context.prefs.get("spot").edit().remove("night").apply();String today=Station.day(System.currentTimeMillis()-5*3600000L);Net.newest=Show.past(Net.text(Show.indexUrl("night")),"night",today,"2000-01-01").get(1)[0];dial();run(100*60000L);ok(Radio.stopped,"끝까지");String old=Station.peek("night").show.date;ok(old.equals(Net.newest),"어제 회 "+old);bury();age("night",600);Net.newest=null;Station.glance(app);Widget.draw(app,false);String t=Widget.card.title;dial();run(300);ok(r.playing&&r.show.date.compareTo(old)>0&&r.show.title.equals(t)&&r.at==0,"새 회 "+old+" → "+r.show.date+" "+t);System.out.println("새 회: "+old+" → "+r.show.date+" "+t);
  // Now는 30분이 지났으면 새 곡부터(작가 결정), 그 안이면 듣던 곡
  pick("now");bury();dial();run(6*60000L);w=here();pick("drive");bury();age("now",40);SharedPreferences sp=Context.prefs.get("spot");String x=sp.getString("now","");String[] f=x.split("\t",3);sp.edit().putString("now",f[0]+"\t"+(Long.parseLong(f[1])-40*60000L)+"\t"+f[2]).apply();pick("now");dial();run(300);ok(r.playing&&r.at==0&&!here().equals(w),"Now 40분 뒤 "+w+" → "+here());
  // 듣던 글을 사이트에서 다시 읽혀 올렸으면: 5분 안에는 받아 둔 것, 그 뒤에는 새 목소리를 그 글의 처음부터(작가가 발견, 1.17)
  java.lang.reflect.Field gf=Station.class.getDeclaredField("got");gf.setAccessible(true);Map<String,Long> got=(Map<String,Long>)gf.get(null);
  pick("space");bury();Context.prefs.get("spot").edit().remove("space").apply();kill();dial();run(4*60000L);ok(r.plan.items.get(r.at).kind==Plan.TALK&&r.pos()>100000,"글을 듣는 중 "+here());
  Show.Talk tk=r.plan.items.get(r.at).talk;String id=tk.key,hash=tk.url.substring(tk.url.indexOf("?v=")+3);w=here();p=r.pos();pick("drive");bury();Net.again=new String[]{hash,"again"};
  for(Map.Entry<String,Long> e:got.entrySet())e.setValue(System.currentTimeMillis());age("space",50);pick("space");dial();run(300);same(w,p,400,"방금 받은 글은 그대로");p=r.pos();pick("drive");bury();
  MediaPlayer.dur.put("/v/"+id+".mp3?v=again",900000);for(Map.Entry<String,Long> e:got.entrySet())e.setValue(System.currentTimeMillis()-Station.KEEP-1);Net.off=true;
  Show.Talk keep=null;{java.lang.reflect.Method m=Station.class.getDeclaredMethod("talk",Space.Entry.class);m.setAccessible(true);Space.Entry en=new Space.Entry();en.id=id;en.date=id;en.stop=tk.stop;keep=(Show.Talk)m.invoke(null,en);}ok(keep!=null&&keep.url.endsWith(hash),"인터넷이 끊겼으면 받아 둔 글");Net.off=false;
  age("space",50);pick("space");dial();run(300);ok(r.playing&&here().equals(w)&&r.plan.items.get(r.at).talk.url.endsWith("?v=again")&&r.pos()<=900,"바뀐 글은 새 목소리로 처음부터 "+here()+" "+r.pos());System.out.println("다시 읽힌 글: "+w+" "+p+" → "+r.plan.items.get(r.at).talk.url+" "+r.pos());Net.again=null;
  System.out.println("위젯 시험 "+n+"항목 통과");System.exit(0);}}
