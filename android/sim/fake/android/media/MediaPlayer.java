package android.media;
import java.util.*;
import android.os.Handler; public class MediaPlayer{ public static final List<MediaPlayer> live=new java.util.concurrent.CopyOnWriteArrayList<MediaPlayer>();public static Map<Object,Integer> dur=new HashMap<Object,Integer>();public static Set<Object> bad=new HashSet<Object>();
 public interface OnCompletionListener{void onCompletion(MediaPlayer m);}public interface OnErrorListener{boolean onError(MediaPlayer m,int a,int b);}
 public Object src;int d;long base,since=-1;public float v=1;boolean dead;OnCompletionListener c;Handler h=new Handler(null);
 public MediaPlayer(){live.add(this);} void ck(){if(dead)throw new IllegalStateException("해제됨");}
 final Runnable fin=new Runnable(){public void run(){base=d;since=-1;if(c!=null)c.onCompletion(MediaPlayer.this);}};
 public void setAudioAttributes(AudioAttributes a){}public void setWakeMode(android.content.Context c,int i){}
 public void setDataSource(String s){src=s;}public void setDataSource(android.content.Context c,Object u){src=u;}public void setDataSource(Object f,long a,long b){src=f;}
 public void prepare()throws java.io.IOException{if(bad.contains(src))throw new java.io.IOException("깨진 파일");d=dur.containsKey(src)?dur.get(src):15000;}
 public void start(){ck();if(since<0){if(base>=d)base=0;since=Handler.now;h.postDelayed(fin,d-base);}}public void pause(){ck();if(since>=0){base+=Handler.now-since;since=-1;h.removeCallbacks(fin);}}
 public void seekTo(int p){ck();boolean r=since>=0;pause();base=p;if(r)start();}
 public int getCurrentPosition(){ck();return(int)(base+(since>=0?Handler.now-since:0));}public int getDuration(){ck();return d;}
 public void setVolume(float a,float b){ck();v=a;}public void release(){if(!dead){dead=true;since=-1;h.removeCallbacks(fin);live.remove(this);}}
 public void setOnCompletionListener(OnCompletionListener l){c=l;}public void setOnErrorListener(OnErrorListener l){}
 public boolean on(){return since>=0;} public static boolean any(){for(MediaPlayer m:live)if(m.on())return true;return false;}}
