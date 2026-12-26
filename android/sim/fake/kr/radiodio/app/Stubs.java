package kr.radiodio.app; import android.content.Context; import java.util.*; import java.io.File;
class Rec{static List<String> log=new ArrayList<String>();static void init(Context c){}static synchronized void add(String s){log.add(String.format("%7.1f ",android.os.Handler.now/1000.0)+s);}}
class Compat{static void foreground(Object s,int i,Object n){}}
class Notes{static final int AIR=1;static List<String> sent=new ArrayList<String>();static android.app.Notification air(Context c,String ch,String t,String s,boolean p,Object o){if(t==null||s==null)throw new NullPointerException();return null;}static void invite(Context c,String ch,String w){sent.add(ch+": "+w);}}
class Library{static List<Song> songs=new ArrayList<Song>();static List<Song> marked=Collections.synchronizedList(new ArrayList<Song>());static boolean allowed(Context c){return true;}static Object uri(Song s){return "song"+s.path;}static void markPlayed(Context c,Song s){marked.add(s);}}
class Net{static int fail;static File voice(Context c,String u)throws java.io.IOException{return new File("/v/"+u.substring(u.lastIndexOf('/')+1));}}
class Station{static class Ready{Show show;Plan plan;}static Ready r;static int fail;static String day(long t){return "2026-12-26";}static Ready peek(String c){return null;}static Ready load(Context c,String ch,String w)throws Exception{if(fail-->0)throw new Exception("끊김");return r;}}
class R{static class raw{static final int night_open=1,night_close=2,drive_open=3,drive_close=4;}}
