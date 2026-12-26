package kr.radiodio.app;
import java.awt.*;import java.awt.geom.*;import java.awt.image.*;import java.nio.file.*;import java.util.*;
public class D{static float S=2;static Font B,H,F;static Graphics2D g;
 static void t(String s,Font f,float z,int c,float x,float y){g.setFont(f.deriveFont(z*S));g.setColor(new Color(c));g.drawString(s,x*S,y*S);}
 static float w(String s,Font f,float z){return (float)f.deriveFont(z*S).getStringBounds(s,g.getFontRenderContext()).getWidth()/S;}
 static void box(int c,float x,float y,float a,float b,float r){g.setColor(new Color(c));g.fill(new RoundRectangle2D.Float(x*S,y*S,a*S,b*S,2*r*S,2*r*S));}
 static BufferedImage one(int sk,String ch,Show sh,Plan p,int at,int open){int W=384,HH=780;BufferedImage im=new BufferedImage((int)(W*S),(int)(HH*S),1);g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
  Skin s=new Skin(sk);box(s.body,0,0,W,HH,0);t("RADIODIO",F,28,s.ink,24,38);t("On air",H,13,s.ink,W-24-w("On air",H,13),34);box(s.dark?0xfff0545a:0xffc22b30,W-24-w("On air",H,13)-18,25,10,10,5);
  boolean n=ch.equals("night");box(s.ink,n?16:192,52,176,44,22);t("Night",H,15,n?s.body:s.ink,16+88-w("Night",H,15)/2,79);t("Drive",H,15,n?s.ink:s.body,192+88-w("Drive",H,15)/2,79);
  float top=106,bot=HH-12-62-2-16-8,st=bot-top,wh=(st-12)/2.08f,dh=wh*1.08f;
  android.graphics.Paint q=new android.graphics.Paint();android.graphics.Canvas c=new android.graphics.Canvas(g);
  if(open<0){box(s.screen,16,top,W-32,wh,18);Plan.Item x=p.items.get(at);
   if(x.kind==Plan.TALK){t(x.label(),H,14,s.glow,36,top+31);g.setClip(new Rectangle2D.Float(0,(top+40)*S,W*S,(wh-54)*S));float y=top+48,z=18*S;Font f=B.deriveFont(z);int from=0,to=0,pi=1;String pp=x.talk.paras.get(1);from=0;to=Lines.sentence(pp,0,true);
    for(int i=0;i<x.talk.paras.size();i++){String a=x.talk.paras.get(i);float[] cw=new float[a.length()];for(int k=0;k<cw.length;k++)cw[k]=(float)f.getStringBounds(a,k,k+1,g.getFontRenderContext()).getWidth();
     for(Lines.Line l:Lines.of(a,cw,(W-72)*S,z)){for(int k=l.start;k<l.end;k++){g.setFont(f);g.setColor(new Color(i==pi&&k>=from&&k<to?Skin.CREAM:Skin.mix(Skin.CREAM,0xff141c37,.38f)));g.drawString(a.substring(k,k+1),36*S+l.x[k-l.start],(y+21)*S);}y+=30.6f;}y+=10.8f;}g.setClip(null);}
   else{t("Track "+x.no+" / "+p.songs,H,14,s.glow,36,top+31);t(x.song.title,H,30,Skin.CREAM,36,top+wh-92);t(x.song.artist,B,17,0xffa7adc3,36,top+wh-62);t(Mood.names(x.song.mood),B,15,s.glow,36,top+wh-34);box(Skin.mix(s.screen,0xffffffff,.14f),36,top+wh-18,W-72,4,2);box(s.glow,36,top+wh-18,(W-72)*.38f,4,2);}
   float cx=W/2f,cy=top+wh+12+dh/2,sz=Math.min(W-32,dh);Art.dial(c,q,cx*S,cy*S,sz*S,s,p,at,Art.angle(at,p.items.size()));
   g.setColor(new Color(0x2a1416));for(int k=0;k<2;k++)g.fill(new Rectangle2D.Float((cx-9+k*11)*S,(cy-10)*S,6*S,20*S));
   g.setColor(new Color(s.ink));for(int k=-1;k<2;k+=2){float ex=k<0?42:W-42,ey=bot-26;Path2D tr=new Path2D.Float();tr.moveTo((ex-4*k)*S,(ey-8)*S);tr.lineTo((ex-4*k)*S,(ey+8)*S);tr.lineTo((ex+6*k)*S,ey*S);g.fill(tr);g.fill(new Rectangle2D.Float((k<0?ex-9:ex+6)*S,(ey-8)*S,3*S,16*S));}}
  else{box(s.screen,16,top,W-32,st,18);t("Time",H,22,Skin.CREAM,36,top+40);t("Report",H,13,0xffa7adc3,W-36-w("Report",H,13),top+38);float y=top+74;String[][] rows={{"Length","60 min","75 min"},{"Sleep timer","Off","15","30","45","60"}};
   for(String[] r:rows){t(r[0],H,14,0xffa7adc3,36,y);y+=12;box(Skin.mix(s.screen,0xff000000,.35f),36,y,W-72,50,25);float cw=(W-78f)/(r.length-1);for(int k=1;k<r.length;k++){if(k==1)box(s.glow,39,y+3,cw,44,22);t(r[k],H,14,k==1?0xff14202a:0xffa7adc3,39+cw*(k-.5f)-w(r[k],H,14)/2,y+30);}y+=50+36;}
   t("Color",H,14,0xffa7adc3,36,y);y+=12;for(int k=0;k<8;k++){float x=36+(W-72)/4f*(k%4+.5f),yy=y+31+62*(k/4);q.setColor(k==sk?Skin.CREAM:Skin.mix(Skin.color(k),0xffffffff,.35f));c.drawCircle(x*S,yy*S,25*S,q);q.setColor(Skin.color(k));c.drawCircle(x*S,yy*S,(k==sk?21:24)*S,q);}}
  String[] m={"Time","Music","List","Script"};for(int k=0;k<4;k++){float x=16+88*(k+.5f);Art.knob(c,q,x*S,(bot+8+31)*S,62*.42f*S,s,k==open?135:0,k==open);t(m[k],H,13,s.ink,x-w(m[k],H,13)/2,bot+8+62+14);}
  return im;}
 public static void main(String[] z)throws Exception{B=Font.createFont(0,new java.io.File(z[0]));H=Font.createFont(0,new java.io.File(z[1]));F=Font.createFont(0,new java.io.File("assets/flag.ttf"));
  java.util.List<Song> a=new ArrayList<>();for(int i=0;i<60;i++){Song s=new Song();s.path=""+i;s.title="늦은 귀갓길";s.artist="견본 곡 "+i;s.bpm=60+i*2;s.sec=200;s.mood=Arrays.asList("warm","wistful");a.add(s);}
  String[] ch={"night","drive"},d={"2026-12-26","2026-12-27"};Plan[] p=new Plan[2];Show[] sh=new Show[2];for(int i=0;i<2;i++){sh[i]=Show.parse(ch[i],new String(Files.readAllBytes(Paths.get("../radio-dio.github.io/episodes/"+ch[i]+"/"+d[i]+".json")),"UTF-8"),new String(Files.readAllBytes(Paths.get("../out/"+ch[i]+"/"+d[i]+".json")),"UTF-8"));p[i]=Plan.of(sh[i],a,1,60,new HashMap<>(),1800000000000L);}
  BufferedImage[] v={one(5,"night",sh[0],p[0],1,-1),one(1,"drive",sh[1],p[1],4,-1),one(5,"night",sh[0],p[0],1,0)};save(v,"main");
  BufferedImage[] u=new BufferedImage[8];for(int i=0;i<8;i++)u[i]=one(i,"night",sh[0],p[0],i%2==0?1:4,-1);save(u,"colors");}
 static void save(BufferedImage[] v,String n)throws Exception{int cols=v.length>4?4:v.length,rows=(v.length+cols-1)/cols,w=v[0].getWidth(),h=v[0].getHeight();BufferedImage o=new BufferedImage(cols*(w+30)+30,rows*(h+30)+30,1);Graphics2D q=o.createGraphics();q.setColor(new Color(0x8a8a8a));q.fillRect(0,0,9999,9999);for(int i=0;i<v.length;i++)q.drawImage(v[i],30+i%cols*(w+30),30+i/cols*(h+30),null);javax.imageio.ImageIO.write(o,"png",new java.io.File("/home/claude/design/"+n+".png"));}}
