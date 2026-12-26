package android.app;
import java.util.*;
public class AlarmManager{public static final int ELAPSED_REALTIME_WAKEUP=2;public static long at=-1;public void cancel(PendingIntent p){at=-1;}public void setAndAllowWhileIdle(int t,long a,PendingIntent p){at=a;}}
