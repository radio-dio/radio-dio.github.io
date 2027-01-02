package kr.radiodio.app; import android.content.Context; import java.util.*; import java.io.*; import java.nio.file.*;
class Rec{static List<String> log=new java.util.concurrent.CopyOnWriteArrayList<String>();static void init(Context c){}static synchronized void add(String s){log.add(String.format("%7.1f ",android.os.Handler.now/1000.0)+s);}}
class Compat{static void foreground(Object s,int i,Object n){}}
class Notes{static final int AIR=1;static android.app.Notification air(Context c,String ch,String t,String s,boolean p,Object o){if(t==null||s==null)throw new NullPointerException();return null;}}
class Library{static volatile long last;static List<Song> songs=new ArrayList<Song>();static Map<String,Long> played=new java.util.concurrent.ConcurrentHashMap<String,Long>();static List<Song> todo(Context c){return new ArrayList<Song>();}static void measure(Context c,Song s){}static int[] count(){return new int[2];}static boolean allowed(Context c){return true;}static Object uri(Song s){return "song"+s.path;}static List<Song> songs(Context c){return songs;}static Map<String,Long> played(Context c){return played;}static void markPlayed(Context c,Song s,String ch){played.put(s.path,last=System.currentTimeMillis());}}
/** 저장소의 진짜 대본과 목소리 목록을 읽는다. newest가 있으면 그보다 새 회는 아직 안 올라온 것으로 */
class Net{static volatile boolean off;static volatile String newest;/** 사이트에서 다시 읽혀 올린 글: {옛 표, 새 표} */static volatile String[] again;static int asked;
 static String text(String u)throws IOException{if(off)throw new IOException("끊김");asked++;String f=u.replace(Show.VOICES,"../../out/").replace(Show.SITE,"../../radio-dio.github.io/").replace(Space.SITE,"../../literarymorning/literarymorning.github.io/");Path p=Paths.get(f);if(!Files.exists(p))return null;String s=new String(Files.readAllBytes(p),"UTF-8");if(again!=null)s=s.replace(again[0],again[1]);
  if(newest!=null&&f.endsWith("index.json")){org.json.JSONArray a=new org.json.JSONArray(s),b=new org.json.JSONArray();for(int i=0;i<a.length();i++)if(a.getJSONObject(i).getString("date").compareTo(newest)<=0)b.put(a.getJSONObject(i));return b.toString();}return s;}
 static File voice(Context c,String u)throws IOException{return new File("/v/"+u.substring(u.lastIndexOf('/')+1));}}
class Weather{static String sky="rain";static void refresh(Context c){}}
/** 그릴 때마다 무엇을 그렸는지 모두 남긴다(잠깐 스치는 화면까지 보려고) */
class Widget{static int drawn;static Face.Card card;static final List<Face.Card> all=new ArrayList<Face.Card>();static void draw(Context c,boolean f){drawn++;card=Station.card(c);all.add(card);}}
class Hush{static int ms(String p,double s){return 0;}}
class R{static class raw{static final int night_open=1,night_close=2,drive_open=3,drive_close=4;}}
