package android.app;
import java.util.*;
public class Service extends android.content.Context{public static final int START_NOT_STICKY=2;public static boolean stopped;public android.os.IBinder onBind(android.content.Intent i){return null;}public void onCreate(){}public void onDestroy(){}public int onStartCommand(android.content.Intent i,int a,int b){return 0;}public void stopForeground(boolean b){}public void stopSelf(){stopped=true;}}
