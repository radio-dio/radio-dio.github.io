package android.content;
import java.util.*;
public class Context{public static final String AUDIO_SERVICE="a",POWER_SERVICE="p",NOTIFICATION_SERVICE="n"; public static android.media.AudioManager am=new android.media.AudioManager();
 public Object getSystemService(String s){return s=="a"?am:s=="p"?new android.os.PowerManager():new android.app.NotificationManager();}
 public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){return null;} public void unregisterReceiver(BroadcastReceiver r){} public android.content.res.Resources getResources(){return new android.content.res.Resources();}}
