package kr.radiodio.app;
import java.awt.*;import java.awt.geom.*;import java.awt.image.*;import java.io.*;import java.util.*;
/** 위젯 그림을 폰 없이 그려 본다. java W 결과폴더. 위젯 고르는 화면의 미리 보기(res/drawable-nodpi/widget_shot.png)도 여기서 */
public class W{static android.graphics.Typeface B,F;
 static BufferedImage one(float w,float h,float d,float scale,Face.Card k){BufferedImage im=new BufferedImage(Math.round(w*d),Math.round(h*d),BufferedImage.TYPE_INT_ARGB);Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
  g.setColor(new Color(new Skin(k.skin).body));g.fill(new RoundRectangle2D.Float(0,0,im.getWidth(),im.getHeight(),52*d,52*d));Face.draw(new android.graphics.Canvas(g),w,h,d,scale,k,B,F);return im;}
 static Face.Card card(String ch,int skin,String t,String s,boolean air,int at,Plan p){Face.Card k=new Face.Card();k.ch=ch;k.skin=skin;k.title=t;k.sub=s;k.air=air;k.at=at;k.plan=p;return k;}
 static Plan plan(){Plan p=new Plan();String m="gtststststtss".replace("tt","t");for(int i=0;i<m.length();i++){Plan.Item x=new Plan.Item();x.kind=m.charAt(i)=='t'?Plan.TALK:m.charAt(i)=='s'?Plan.SONG:Plan.SIG;x.slow=i>8;p.items.add(x);}return p;}
 public static void main(String[] z)throws Exception{B=new android.graphics.Typeface(Font.createFont(0,new File("assets/bold.otf")));F=new android.graphics.Typeface(Font.createFont(0,new File("assets/body.otf")));Plan p=plan();
  Face.Card[] k={card("night",5,"The wrong door","Meet Cute",false,-1,null),card("night",5,"안 맞는 열쇠","Meet Cute",true,3,p),card("drive",1,"One ring short","Courtly Love",false,0,p),card("drive",1,"All Out of Love","Air Supply",true,4,p),
   card("space",4,"벽돌담 앞의 사무실에서 하루를 보내는 사람","「필경사 바틀비」 1/2",true,1,p),card("now",2,"Walk","",false,-1,null),card("now",2,"아주 긴 제목이 붙은 노래의 라이브 앨범 수록 버전","긴 이름의 가수와 친구들",true,3,null),card("night",7,"방송을 준비하고 있어요","",false,-1,null)};
  float[][] s={{352,88},{352,72},{290,96},{250,60},{372,110}};
  float d=2;int W=0,H=20;for(float[] a:s){W=Math.max(W,(int)(a[0]*d));H+=(int)(a[1]*d)+20;}
  BufferedImage o=new BufferedImage(4*(W+20)+20,(H)*2,1);Graphics2D g=o.createGraphics();g.setPaint(new GradientPaint(0,0,new Color(0x6f86a6),o.getWidth(),o.getHeight(),new Color(0xc9b79c)));g.fillRect(0,0,9999,9999);
  for(int i=0;i<k.length;i++){int y=20+(i/4)*H;for(float[] a:s){g.drawImage(one(a[0],a[1],d,1,k[i]),20+i%4*(W+20),y,null);y+=(int)(a[1]*d)+20;}}
  javax.imageio.ImageIO.write(o,"png",new File(z[0]+"/widget.png"));
  javax.imageio.ImageIO.write(one(352,88,3,1,card("night",5,"The longest night","Hello, Human",false,0,p)),"png",new File("res/drawable-nodpi/widget_shot.png"));}}
