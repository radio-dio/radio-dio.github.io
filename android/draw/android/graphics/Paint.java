package android.graphics;
public class Paint{public int c=0xff000000;public void setColor(int x){c=x;}public void setAlpha(int a){c=c&0xffffff|a<<24;}}
