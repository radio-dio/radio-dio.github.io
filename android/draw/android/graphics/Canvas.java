package android.graphics;
import java.awt.*;import java.awt.geom.*;import java.util.*;
public class Canvas{public Graphics2D g;ArrayDeque<AffineTransform> s=new ArrayDeque<>();public Canvas(Graphics2D g){this.g=g;}
public int save(){s.push(g.getTransform());return 0;}public void restore(){g.setTransform(s.pop());}public void translate(float x,float y){g.translate(x,y);}public void rotate(float a){g.rotate(Math.toRadians(a));}
public void drawCircle(float x,float y,float r,Paint p){g.setColor(new Color(p.c,true));g.fill(new Ellipse2D.Float(x-r,y-r,2*r,2*r));}
public void drawRect(float l,float t,float r,float b,Paint p){g.setColor(new Color(p.c,true));g.fill(new Rectangle2D.Float(l,t,r-l,b-t));}
public void drawPath(Path q,Paint p){g.setColor(new Color(p.c,true));g.fill(q.p);}
public void drawText(String s,float x,float y,Paint p){g.setColor(new Color(p.c,true));g.setFont(p.f);g.drawString(s,x,y);}
public void drawRoundRect(float l,float t,float r,float b,float rx,float ry,Paint p){g.setColor(new Color(p.c,true));g.fill(new RoundRectangle2D.Float(l,t,r-l,b-t,2*rx,2*ry));}}
