package android.content;
import java.util.*;
public class SharedPreferences{final Map<String,Object> m=new HashMap<String,Object>();
 @SuppressWarnings("unchecked") private <T> T g(String k,T d){return m.containsKey(k)?(T)m.get(k):d;}
 public String getString(String k,String d){return g(k,d);}public int getInt(String k,int d){return g(k,d);}public boolean getBoolean(String k,boolean d){return g(k,d);}public boolean contains(String k){return m.containsKey(k);}public Map<String,?> getAll(){return new HashMap<String,Object>(m);}
 public Editor edit(){return new Editor();}
 public class Editor{private Editor p(String k,Object v){m.put(k,v);return this;}public Editor putString(String k,String v){return p(k,v);}public Editor putInt(String k,int v){return p(k,v);}public Editor putLong(String k,long v){return p(k,v);}public Editor putBoolean(String k,boolean v){return p(k,v);}public Editor remove(String k){m.remove(k);return this;}public void apply(){}}}
