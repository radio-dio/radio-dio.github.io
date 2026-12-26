package android.content;
import java.util.*;
public class Intent{public static final String ACTION_SCREEN_ON="on",ACTION_SCREEN_OFF="off";String a;Map<String,Object> m=new HashMap<String,Object>();public Intent(String a){this.a=a;}public String getAction(){return a;}public Intent put(String k,Object v){m.put(k,v);return this;}public String getStringExtra(String k){return (String)m.get(k);}public int getIntExtra(String k,int d){return m.containsKey(k)?(Integer)m.get(k):d;}public boolean getBooleanExtra(String k,boolean d){return m.containsKey(k)?(Boolean)m.get(k):d;}}
