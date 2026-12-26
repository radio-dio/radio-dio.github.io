package android.os;
import java.util.*;
public class PowerManager{public static final int PARTIAL_WAKE_LOCK=1; public static WakeLock last; public WakeLock newWakeLock(int a,String b){return last=new WakeLock();}
 public class WakeLock{public boolean held;public void setReferenceCounted(boolean b){}public void acquire(long t){held=true;}public void release(){held=false;}public boolean isHeld(){return held;}}}
