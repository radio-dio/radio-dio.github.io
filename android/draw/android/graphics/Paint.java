package android.graphics;
import java.awt.Font;import java.awt.font.FontRenderContext;
public class Paint{public static final int ANTI_ALIAS_FLAG=1;public int c=0xff000000;Font f;float z=12;public Paint(){}public Paint(int x){}public void setColor(int x){c=x;}public void setAlpha(int a){c=c&0xffffff|a<<24;}
public Typeface setTypeface(Typeface t){f=t.f.deriveFont(z);return t;}public void setTextSize(float x){z=x;f=f.deriveFont(x);}
public float measureText(String s){return (float)f.getStringBounds(s,new FontRenderContext(null,true,true)).getWidth();}}
