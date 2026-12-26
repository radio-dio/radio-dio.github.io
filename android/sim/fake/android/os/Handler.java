package android.os;
import java.util.*;
public class Handler{ public Handler(Looper l){}
 public static long now=0; static long seq=0; static class E{long t,s;Runnable r;Handler h;}
 public static final List<E> q=new ArrayList<E>();
 public boolean post(Runnable r){return postDelayed(r,0);} public boolean postDelayed(Runnable r,long d){synchronized(q){E e=new E();e.t=now+d;e.s=seq++;e.r=r;e.h=this;q.add(e);}return true;}
 public void removeCallbacks(Runnable r){synchronized(q){for(Iterator<E> i=q.iterator();i.hasNext();)if(i.next().r==r)i.remove();}}
 public void removeCallbacksAndMessages(Object o){synchronized(q){for(Iterator<E> i=q.iterator();i.hasNext();)if(i.next().h==this)i.remove();}}
 public static boolean step(long until){Runnable r;synchronized(q){E b=null;for(E e:q)if(e.t<=until&&(b==null||e.t<b.t||e.t==b.t&&e.s<b.s))b=e;if(b==null){return false;}q.remove(b);if(b.t>now)now=b.t;r=b.r;}r.run();return true;} }
