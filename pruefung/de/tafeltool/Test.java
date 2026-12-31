package de.tafeltool;
import java.util.*;
public class Test implements Board.Host {
 long t; int saves; public void redraw(){} public void redrawLater(long m){} public void changed(){} public void menu(){saves++;} public void image(android.graphics.Canvas c,String id,android.graphics.RectF r){android.graphics.Paint q=new android.graphics.Paint(1);q.setColor(0xFFF3E9D2);c.drawRect(r.left,r.top,r.right,r.bottom,q);q.setColor(0xFF7A6A44);q.setTextSize(r.height()/12);c.drawText("Arbeitsblatt "+id,r.left+r.width()/12,r.top+r.height()/8,q);} public long now(){return t;}
 Board b=new Board(this); static int ok,bad;
 static void is(String n,boolean c){ if(c)ok++; else {bad++;System.out.println("FEHLER: "+n);} }
 static void eq(String n,double a,double e,double tol){ is(n+" ist "+a+" soll "+e,Math.abs(a-e)<=tol); }
 float X(double x){return b.ox+(float)x*b.u;} float Y(double y){return b.oy+(float)y*b.u;}
 void drag(int id,double... p){ b.down(id,X(p[0]),Y(p[1]),false); path(id,p); b.up(id);}
 void path(int id,double... p){ for(int i=2;i<p.length;i+=2)for(int k=1;k<=20;k++)b.move(id,X(p[i-2]+(p[i]-p[i-2])*k/20),Y(p[i-1]+(p[i+1]-p[i-1])*k/20)); }
 void tap(String s){Ui.Btn q=b.ui.get(s);b.down(9,q.r.centerX(),q.r.centerY(),false);b.up(9);}
 void swing(double from,double to){ double r=b.z.r,x=b.z.x,y=b.z.y; b.z.t=from; b.down(1,X(x+r*Math.cos(from)),Y(y+r*Math.sin(from)),false); for(int i=1;i<=60;i++){double a=from+(to-from)*i/60;b.move(1,X(x+r*Math.cos(a)),Y(y+r*Math.sin(a)));} }
 void shot(String n){ try{ java.awt.image.BufferedImage i=new java.awt.image.BufferedImage((int)b.w,(int)b.h,1); b.draw(new android.graphics.Canvas(i),true); javax.imageio.ImageIO.write(i,"png",new java.io.File("bilder/"+n+".png")); }catch(Exception e){throw new RuntimeException(e);} }
 El last(){return b.cur().get(b.cur().size()-1);}
 static Test neu(int w,int h,float d){Test t=new Test();t.b.size(w,h,d);t.b.geo.on=t.b.z.on=false;return t;}
 public static void main(String[] a){
  Test s=new Test(); s.b.size(1920,1080,1.5f); s.b.message("Minenspitze: zeichnen · Minenschenkel: öffnen · Nadel oder Griff: einstechen und versetzen"); s.shot("1_start");
  // Linie + Einrasten
  Test q=neu(1920,1080,1.5f); Board b=q.b;
  q.tap("line"); q.drag(1,-4,2,4,2.05); El.Seg l=(El.Seg)q.last(); eq("Linie waagerecht",l.y2,l.y1,1e-6); eq("Laenge mm",l.len(),8,1e-6);
  // Mittelsenkrechte mit dem Zirkel
  b.z.on=true;b.z.x=-7;b.z.y=5;b.z.r=3;b.z.t=0;
  q.drag(1,-7,5,-4.1,2.1); eq("Nadel rastet x",b.z.x,-4,1e-6); eq("Nadel rastet y",b.z.y,2,1e-6); eq("Radius bleibt",b.z.r,3,1e-9);
  int n=b.cur().size(); double mx=(b.z.hx()+b.z.tx())/2,my=(b.z.hy()+b.z.ty())/2; q.drag(1,mx,my,mx+2.02,my); eq("Oeffnen auf 5,0",b.z.r,5,1e-6); is("Oeffnen zeichnet nicht",b.cur().size()==n);
  q.swing(-1.2,1.2); b.up(1); El.Arc ar=(El.Arc)q.last(); eq("Bogenradius",ar.r,5,1e-9); eq("Bogenweite",ar.sweep,2.4,0.03);
  q.drag(1,-4,2,4,2); eq("Nadel in B",b.z.x,4,1e-6); q.swing(Math.PI-1.2,Math.PI+1.2); b.up(1); is("Radius uebertragen",Math.abs(((El.Arc)q.last()).r-5)<1e-9);
  b.z.on=false; b.ruler.on=true; b.ruler.x=0.1;b.ruler.y=-1.1;b.ruler.a=0;
  q.drag(1,3,0,4,1,3-0.1,0.1); eq("Lineal-Null auf Schnittpunkt x",b.ruler.x,0,1e-3); eq("y",b.ruler.y,-1,1e-3);
  double[] g=b.ruler.world(b.ruler.gx,b.ruler.gy); double gr=Math.hypot(g[0],g[1]+1),g0=Math.atan2(g[1]+1,g[0]);
  b.down(1,q.X(g[0]),q.Y(g[1]),false); for(int i=1;i<=90;i++){double w=g0+Math.toRadians(i*1.003);b.move(1,q.X(gr*Math.cos(w)),q.Y(-1+gr*Math.sin(w)));} b.up(1);
  eq("Lineal rastet am 2. Schnittpunkt",Math.toDegrees(b.ruler.a),90,1e-3);
  b.color=1; q.drag(1,0.2,-1.02,0.2,5.03); El.Seg m=(El.Seg)q.last(); eq("Mittelsenkrechte x",m.x1,0,1e-6); eq("bis Schnittpunkt",m.y2,5,1e-3); eq("ab Schnittpunkt",m.y1,-1,1e-3);
  b.measure=true; b.z.on=true; b.z.x=4;b.z.y=2;b.z.t=Math.PI-0.4; q.t=0; q.shot("2_mittelsenkrechte");
  // Text hin und zurueck
  String sv=b.save(); Test r=neu(1920,1080,1.5f); r.b.load(sv); is("Speichern=Laden",r.b.save().equals(sv)); r.b.load("TAFELTOOL 1\nP\nS kaputt\nD 0 0.06 0 1 1 A\n"); is("kaputte Zeile uebersprungen",r.b.cur().size()==1);
  // Undo / Redo / Leeren
  int c=b.cur().size(); q.tap("clear"); is("leer",b.cur().isEmpty()); q.tap("undo"); is("undo",b.cur().size()==c); q.tap("redo"); is("redo",b.cur().isEmpty()); q.tap("undo");
  // Winkel 37 Grad
  Test w=neu(1920,1080,1.5f); b=w.b; w.tap("line"); w.drag(1,-6,4,6,4); b.geo.on=true;b.geo.x=-5.8;b.geo.y=4.1;
  w.drag(1,-5,1,-5.1,1); w.drag(1,-5,1,-5.2,.9); eq("Null auf A",b.geo.x,-6,1e-6);
  double[] h=b.geo.world(0,6.15); b.down(1,w.X(h[0]),w.Y(h[1]),false); for(int i=1;i<=37;i++){double e=Math.toRadians(-90-i-0.2);b.move(1,w.X(-6+6.15*Math.cos(e)),w.Y(4+6.15*Math.sin(e)));} b.measure=true; b.color=2;
  eq("37 Grad",Math.toDegrees(-b.geo.a),37,1e-6); w.shot("3_winkel"); b.up(1);
  double e=Math.toRadians(-37); w.drag(1,-6+.1*Math.cos(e)+.15*Math.sin(-e),4+.1*Math.sin(e)+.15*Math.cos(e),-6+6.02*Math.cos(e)+.15*Math.sin(-e),4+6.02*Math.sin(e)+.15*Math.cos(e)); El.Seg k=(El.Seg)w.last(); eq("Schenkel Winkel",Math.toDegrees(Math.atan2(k.y1-k.y2,k.x2-k.x1)),37,1e-6); eq("Schenkel 6 cm",k.len(),6,1e-6);
  // Festhalten mit einem Finger, zeichnen mit dem anderen
  Test f=neu(1920,1080,1.5f); b=f.b; b.ruler.on=true;b.ruler.x=-8;b.ruler.y=2; f.b.down(1,f.X(-3),f.Y(3.5),false); b.move(1,f.X(-2.97),f.Y(3.52)); f.drag(2,-7,1.85,3,1.8); b.up(1); eq("Lineal blieb liegen",b.ruler.x,-8,0); is("Linie an Kante",f.last() instanceof El.Seg); eq("Kante y",((El.Seg)f.last()).y1,2,1e-9); eq("10 cm",((El.Seg)f.last()).len(),10,1e-6);
  // zwei Finger drehen
  b.down(1,f.X(-6),f.Y(3.5),false); b.down(2,f.X(4),f.Y(3.5),false); for(int i=1;i<=30;i++){double o=Math.toRadians(i);b.move(1,f.X(-1-5*Math.cos(o)),f.Y(3.5-5*Math.sin(o)));b.move(2,f.X(-1+5*Math.cos(o)),f.Y(3.5+5*Math.sin(o)));} b.up(1);b.up(2); eq("zwei Finger",Math.toDegrees(b.ruler.a),30,.5); double[] mm=b.ruler.world(7,-1.5); eq("Drehmitte",Math.hypot(mm[0]+1,mm[1]-3.5),0,.15);
  // Kreis und Radierer
  Test v=neu(1920,1080,1.5f); b=v.b; b.z.on=true;b.z.x=0;b.z.y=0;b.z.r=4; v.swing(0,El.TAU+.1); b.up(1); El.Arc vk=(El.Arc)v.last(); is("Vollkreis",vk.full()); b.z.on=false; v.tap("erase"); v.drag(1,4,-1,4,1); is("Kreis angeschnitten",b.cur().size()==1&&!((El.Arc)v.last()).full()); v.drag(1,-4,-1,-4,1); is("zwei Boegen",b.cur().size()==2); int z=b.cur().size(); v.tap("undo"); is("ein Wisch = ein Undo",b.cur().size()==1); v.drag(1,0,-4,0,-4); is("Tippen loescht ganz",b.cur().isEmpty());
  v.tap("pen"); v.drag(1,-3,0,3,0.5,3,3); is("Freihand",v.last() instanceof El.Stroke); v.tap("erase"); v.drag(1,0,-1,0,2); is("Strich geteilt",b.cur().size()==2);
  // Seiten, Abbruch, Zoom
  v.tap("new"); is("neue Seite",b.pages.size()==2&&b.page==1); v.tap("prev"); is("leere Seite weg",b.pages.size()==1&&b.page==0); int cc=b.cur().size(); v.tap("line"); b.down(1,v.X(0),v.Y(0),false); b.move(1,v.X(3),v.Y(3)); b.cancel(); is("Abbruch zeichnet nicht",b.cur().size()==cc); v.tap("in"); is("Zoom",b.u>b.base); v.tap("menu"); is("Menue",v.saves==1);
  // Blatt verschieben und zoomen, Finger liegen dabei auf dem Geodreieck
  Test bl=new Test(); b=bl.b; b.size(1920,1080,1.5f); bl.tap("line"); bl.drag(1,-14,-5,-10,-5); int bn=b.cur().size(); double gx=b.geo.x,gy=b.geo.y; bl.tap("hand");
  float ax=b.ox,ay=b.oy; float sx=bl.X(gx),sy=bl.Y(gy-2); b.down(1,sx,sy,false); for(int i=1;i<=20;i++)b.move(1,sx+10*i,sy-5*i); b.up(1);
  eq("Blatt x",b.ox-ax,200,.5); eq("Blatt y",b.oy-ay,-100,.5); is("Geodreieck liegt fest auf dem Blatt",b.geo.x==gx&&b.geo.y==gy);
  float u0=b.u; double wx1=(700-b.ox)/b.u,wx2=(1100-b.ox)/b.u,wy1=(500-b.oy)/b.u; b.down(1,700,500,false); b.down(2,1100,500,false); for(int i=1;i<=40;i++){b.move(1,700-5*i,500);b.move(2,1100+5*i,500);} 
  eq("Zoom 2x",b.u/u0,2,.01); eq("Punkt unter Finger 1",bl.X(wx1),500,2); eq("Punkt unter Finger 2",bl.X(wx2),1300,2); eq("Hoehe bleibt",bl.Y(wy1),500,2); bl.shot("5_zoom");
  for(int i=1;i<=40;i++){b.move(1,500,500+3*i);b.move(2,1300,500+3*i);} eq("zwei Finger schieben",bl.Y(wy1),620,4); eq("Zoom bleibt",b.u/u0,2,.02); b.up(1); b.up(2); is("Zeichnung unveraendert",b.cur().size()==bn);
  for(int i=0;i<30;i++)bl.tap("in"); eq("max 300 %",b.u/b.base,3,1e-3); for(int i=0;i<30;i++)bl.tap("out"); eq("min 40 %",b.u/b.base,.4,1e-3); bl.tap("zoom"); eq("100 %",b.u/b.base,1,1e-6);
  // Schenkel immer gleich lang, Teile in jeder Lage greifbar
  Test zz=new Test(); b=zz.b; b.size(1920,1080,1.5f); double worst=0; boolean parts=true;
  for(double rr=.3;rr<=14;rr+=.1)for(int gg=0;gg<360;gg+=5){b.z.r=rr;b.z.t=Math.toRadians(gg);double A=Math.hypot(b.z.hx()-b.z.x,b.z.hy()-b.z.y),B=Math.hypot(b.z.hx()-b.z.tx(),b.z.hy()-b.z.ty());worst=Math.max(worst,Math.max(Math.abs(A-8),Math.abs(B-8)));
   if(rr>2){parts&=b.z.hit((b.z.hx()+b.z.tx())/2,(b.z.hy()+b.z.ty())/2,.65)==Zirkel.LEGP; parts&=b.z.hit((b.z.hx()+b.z.x)/2,(b.z.hy()+b.z.y)/2,.65)==Zirkel.BODY;} parts&=b.z.hit(b.z.hx()+b.z.ux(),b.z.hy()+b.z.uy(),.65)==Zirkel.BODY;}
  eq("Schenkellaenge 8 cm",worst,0,1e-9); is("Schenkel und Griff greifbar",parts);
  Test z4=new Test(); b=z4.b; b.size(1920,1080,1.5f); b.geo.on=false; b.z.x=0;b.z.y=0;b.z.r=5; z4.swing(-.5,2.1); worst=Math.abs(Math.hypot(b.z.hx()-b.z.tx(),b.z.hy()-b.z.ty())-8); eq("auch beim Zeichnen",worst,0,1e-9); b.measure=true; z4.shot("6_zirkel_gedreht"); b.up(1);
  // Leiste: Zeilenzahl, Ueberlappung, Tastengroesse
  float[][] ger={{1920,1080,1.5f,1},{3840,2160,2,1},{1280,800,1.5f,1},{1280,800,1.33f,1},{2200,1080,2.6f,1},{1920,1200,2,1},{1024,600,1,1},{2560,1600,2.5f,1},{1080,2200,2.6f,2},{800,1280,1.33f,2},{1200,1920,1.5f,1}};
  for(float[] q2:ger){Test x=new Test();x.b.size(q2[0],q2[1],q2[2]);Set<Float> tops=new TreeSet<>();boolean over=false,out2=false;float minw=1e9f;List<Ui.Btn> A=x.b.ui.all;for(int i=0;i<A.size();i++){android.graphics.RectF m1=A.get(i).r;if(m1.top>=x.b.ui.barTop)tops.add(m1.top);out2|=m1.left<0||m1.right>q2[0]+.5||m1.bottom>q2[1]+.5;minw=Math.min(minw,m1.width()/A.get(i).units);for(int k2=0;k2<i;k2++){android.graphics.RectF m2=A.get(k2).r;over|=Math.min(m1.right,m2.right)-Math.max(m1.left,m2.left)>.5&&Math.min(m1.bottom,m2.bottom)-Math.max(m1.top,m2.top)>.5;}}
   String nm=(int)q2[0]+"x"+(int)q2[1]+"@"+q2[2];System.out.println(nm+": Zeilen "+tops.size()+", Hoehe "+Math.round(100*(q2[1]-x.b.ui.barTop)/q2[1])+" %, Taste "+Math.round(minw/q2[2])+" dp, Namen "+x.b.ui.labels);eq(nm+" Zeilen",tops.size(),q2[3],0);is(nm+" ueberlappt",!over);is(nm+" ausserhalb",!out2);}
  Test k3=new Test();k3.b.size(1280,800,1.5f);k3.tap("dash");k3.shot("7_tablet");
  // Papier und Koordinatensysteme
  Test ks=new Test(); b=ks.b; b.size(1920,1080,1.5f); b.geo.on=b.z.on=false; ks.tap("paper"); is("Auswahl offen",b.ui.panel); ks.shot("8_auswahl");
  b.down(1,960,300,false); b.up(1); is("Tippen daneben schliesst",!b.ui.panel&&b.cur().isEmpty());
  for(int i=0;i<6;i++){ ks.tap("paper"); android.graphics.RectF pr=b.ui.papers[i].r; b.down(1,pr.centerX(),pr.centerY(),false); b.up(1); Board.Page pg=b.pages.get(0); is("Papier "+i,pg.grid==(i<3)&&pg.axes==i%3&&!b.ui.panel&&b.cur().isEmpty()); }
  Board.Page pg=b.pages.get(0); eq("Ursprung mittig",Math.abs(pg.ax)+Math.abs(pg.ay),0,0);
  ks.tap("dot"); ks.drag(1,2.1,-3.12,2.1,-3.12); ks.drag(1,-4.1,1.9,-4.1,1.9); is("A(2|3)",Board.coordText(pg,(El.Dot)b.cur().get(0)).equals("(2 | 3)")); is("B(-4|-2)",Board.coordText(pg,(El.Dot)b.cur().get(1)).equals("(\u22124 | \u22122)"));
  ks.tap("line"); ks.drag(1,-4,2,2,-3); ks.tap("dot"); ks.drag(1,-1.65,.1,-1.65,.1); El.Dot np=(El.Dot)ks.last(); eq("Schnitt mit x-Achse",np.y,0,1e-6); eq("Nullstelle",np.x,-1.6,1e-6);
  b.measure=true; ks.tap("paper"); { android.graphics.RectF pr=b.ui.papers[2].r; b.down(1,pr.centerX(),pr.centerY(),false); b.up(1);} ks.t+=9000; ks.shot("9_vier"); String kt=b.save(); Test kl=new Test(); kl.b.load(kt); is("Achsen gespeichert",kl.b.save().equals(kt)&&kl.b.pages.get(0).axes==2);
  ks.tap("new"); is("neue Seite erbt Papier",b.pages.get(1).axes==2);
  ks.tap("paper"); { android.graphics.RectF pr=b.ui.papers[4].r; b.down(1,pr.centerX(),pr.centerY(),false); b.up(1);} pg=b.pages.get(1); is("I. Quadrant im Bild",ks.X(pg.ax)>40&&ks.X(pg.ax)<200&&ks.Y(pg.ay)<b.ui.barTop-40); is("Seite 1 unveraendert",b.pages.get(0).axes==2); ks.t+=9000; ks.shot("10_erster");
  Test alt=new Test(); alt.b.load("TAFELTOOL 1\nO 0 1 0 0\nP\nD 0 0.06 0 1 1 A\nP\n"); is("alte Datei",alt.b.pages.size()==2&&!alt.b.pages.get(0).grid&&alt.b.pages.get(0).axes==0&&alt.b.cur().size()==1);
  for(float[] q2:ger){Test x=new Test();x.b.size(q2[0],q2[1],q2[2]);x.b.geo.on=false;x.tap("paper");boolean o3=false;for(Ui.Btn v2:x.b.ui.papers)o3|=v2.r.left<0||v2.r.right>q2[0]||v2.r.top<0||v2.r.bottom>x.b.ui.barTop;is("Auswahl passt "+q2[0],!o3);if(q2[0]==1080)x.shot("11_handy");x.b.press("p12");for(float zf:new float[]{.4f,1,3}){x.b.u=x.b.base*zf;for(int i=0;i<9;i++){x.b.ox=(i%3-1)*q2[0]+300;x.b.oy=(i/3-1)*q2[1]+300;x.b.draw(new android.graphics.Canvas(new java.awt.image.BufferedImage(100,60,1)),true);}}}
  // ---- Handballenschutz
  { Test h1=neu(1920,1080,1.5f); b=h1.b; int F=Board.FINGER,S=Board.STYLUS;
   // Ballen liegt zuerst auf, dann schreibt der Stift darueber
   b.down(1,900,700,false); h1.t+=50; b.move(1,903,702); h1.t+=200; b.down(2,820,600,false); for(int i=1;i<=40;i++){h1.t+=15;b.move(2,820+4*i,600-(i%7)*3);b.move(1,903+4*i,702);} b.up(2); b.up(1);
   is("Ballen zuerst: genau ein Strich",b.cur().size()==1); is("und zwar der Stift",b.cur().size()==1&&((El.Stroke)h1.last()).bounds()[3]<h1.b.oy*0+(620-b.oy)/b.u);
   // Stift zuerst, Ballen und weitere Kontakte danach
   b.down(1,800,300,false); for(int i=1;i<=30;i++){h1.t+=15;b.move(1,800+5*i,300);if(i==5)b.down(2,900,420,false);if(i==8)b.down(3,960,450,false);if(i>5)b.move(2,900+5*i,425);if(i==20)b.up(3);} b.up(1); b.move(2,1200,500); b.up(2); is("Ballen danach: ein Strich mehr",b.cur().size()==2);
   // lange aufliegender, mitwandernder Ballen blockiert den Stift nicht
   b.down(1,500,800,false); for(int i=1;i<=100;i++){h1.t+=40;b.move(1,500+i*.6f,800);} b.down(2,470,700,false); for(int i=1;i<=20;i++){h1.t+=15;b.move(2,470+6*i,700);} b.up(2); b.up(1); is("ruhender Ballen blockiert nicht",b.cur().size()==3);
   // Groesse
   for(int k9=0;k9<3;k9++){b.down(1,300,200+40*k9,false,20,F);for(int i=1;i<=30;i++)b.move(1,300+8*i,200+40*k9,20);b.up(1);} int n9=b.cur().size(); b.down(1,1200,800,false,90,F); for(int i=1;i<=20;i++)b.move(1,1200+5*i,800,95); b.up(1); is("grosse Flaeche zeichnet nicht",b.cur().size()==n9);
   b.down(1,1200,850,false,22,F); for(int i=1;i<=20;i++)b.move(1,1200+3*i,850,22+5*i); b.up(1); is("anwachsende Flaeche verworfen",b.cur().size()==n9);
   b.down(1,1200,850,false,90,Board.PALM); b.move(1,1300,850,90); b.up(1); is("gemeldeter Ballen",b.cur().size()==n9);
   b.down(1,1200,850,false); b.move(1,1300,850); b.drop(1); is("nachtraeglich verworfen",b.cur().size()==n9);
   // Radierer: Ballen darf nichts loeschen
   h1.tap("erase"); b.down(1,1200,900,false); b.move(1,1205,900); b.down(2,1190,700,false); b.move(2,1300,700); b.up(2); b.up(1); is("Radierer mit Ballen",b.cur().size()==n9);
   // Stift erkannt: Finger zeichnen nicht mehr, bewegen aber Geraete
   h1.tap("pen"); b.down(1,300,600,false,5,S); b.move(1,500,600,5); b.up(1); is("Stift zeichnet",b.cur().size()==n9+1); b.down(1,300,650,false,20,F); b.move(1,500,650,20); b.up(1); is("Finger zeichnet nicht",b.cur().size()==n9+1);
   b.ruler.on=true; b.ruler.x=-8;b.ruler.y=4;b.ruler.a=0; h1.drag(1,-3,5.5,-3,3.5); eq("Finger schiebt Lineal",b.ruler.y,2,1e-6);
   b.down(1,h1.X(-3),h1.Y(3.5),false); b.down(2,h1.X(-6),h1.Y(1.9),false,5,S); for(int i=1;i<=20;i++){b.move(2,h1.X(-6+i*.25),h1.Y(1.9),5);b.move(1,h1.X(-3+i*.1),h1.Y(3.5+i*.1));} b.up(2); b.move(1,h1.X(2),h1.Y(7)); b.up(1); eq("Lineal ruht beim Zeichnen",b.ruler.y,2,1e-6); is("Kante gezeichnet",h1.last() instanceof El.Seg&&Math.abs(((El.Seg)h1.last()).y1-2)<1e-5);
   // Schutz aus: zwei zeichnen gleichzeitig
   Test h2=neu(1920,1080,1.5f); b=h2.b; b.palm=false; b.down(1,300,300,false); b.down(2,1500,700,false); b.move(1,400,300); b.move(2,1600,700); b.up(1); b.up(2); is("ohne Schutz zwei Striche",b.cur().size()==2); }
  // ---- Winkel
  { Test w1=neu(1920,1080,1.5f); b=w1.b; b.cur(); El.Seg a1=new El.Seg(0,.055f,false,0,0,8,0),a2=new El.Seg(0,.055f,false,0,0,6*Math.cos(Math.toRadians(-37)),6*Math.sin(Math.toRadians(-37))),a3=new El.Seg(0,.055f,false,0,0,0,-6); List<El> li=new ArrayList<>(Arrays.asList(a1,a2,a3)); b.pages.get(0).push(li); w1.tap("angle");
   w1.drag(1,2,-.7,2,-.7); eq("37 Grad",((El.Ang)w1.last()).degrees(),37,1e-3); is("alpha",((El.Ang)w1.last()).name.equals("α")); w1.drag(1,2,-.7,2,-.7); is("nicht doppelt",b.cur().size()==4);
   w1.drag(1,1,-2.2,1,-2.2); eq("53 Grad",((El.Ang)w1.last()).degrees(),53,1e-3); w1.drag(1,3,.05,.05,-3); El.Ang ra=(El.Ang)w1.last(); eq("ziehen: 90",ra.degrees(),90,1e-3); is("rechter Winkel",ra.right()&&ra.name.equals("γ")); w1.drag(1,-1,1,-1,1); eq("ueberstumpf",((El.Ang)w1.last()).degrees(),270,1e-3);
   int z1=b.cur().size(); w1.drag(1,-9,7,-9,7); is("weit weg: nichts",b.cur().size()==z1); w1.tap("undo"); w1.t+=9000; b.measure=true; w1.shot("12_winkel"); String s1=b.save(); Test w2=new Test(); w2.b.load(s1); is("Winkel gespeichert",w2.b.save().equals(s1));
   w1.tap("erase"); int z2=b.cur().size(); w1.drag(1,.5,-.75,.5,-.75); is("Winkel loeschen",b.cur().size()==z2-1);
   Test w3=neu(1920,1080,1.5f); b=w3.b; El.Seg d1=new El.Seg(0,.055f,false,-6,4,6,4),d2=new El.Seg(0,.055f,false,6,4,1,-5),d3=new El.Seg(0,.055f,false,1,-5,-6,4); b.pages.get(0).push(new ArrayList<El>(Arrays.asList(d1,d2,d3))); w3.tap("angle"); w3.drag(1,-4.5,3.4,-4.5,3.4); double q1=((El.Ang)w3.last()).degrees(); w3.drag(1,5,3.4,5,3.4); q1+=((El.Ang)w3.last()).degrees(); w3.drag(1,.9,-3.5,.9,-3.5); q1+=((El.Ang)w3.last()).degrees(); eq("Winkelsumme",q1,180,1e-6); b.measure=true; w3.t+=9000; w3.shot("16_dreieck"); }
  // ---- Bilder
  { Test i1=new Test(); b=i1.b; b.size(1920,1080,1.5f); i1.tap("line"); i1.drag(1,-3,-6,3,-6.02); b.addImage("b1.jpg",2200,1556); El.Img im1=(El.Img)b.cur().get(0); is("Bild liegt unten",b.cur().size()==2); eq("Seitenverhaeltnis",im1.w/im1.h,2200/1556.,1e-9); i1.shot("13_bild");
   double X0=im1.x,Y0=im1.y,W0=im1.w,H0=im1.h; i1.drag(1,im1.x+2,im1.y+5,im1.x+2.5,im1.y+5.5); im1=(El.Img)b.cur().get(0); eq("Bild verschoben",im1.x-X0,.5,1e-3); double rx=im1.x+im1.w,ry=im1.y+im1.h; i1.drag(1,rx,ry,rx-im1.w/2,ry-im1.h/2); im1=(El.Img)b.cur().get(0); eq("halbe Groesse",im1.w,W0/2,.01); eq("Ecke fest",im1.y-Y0,.5,1e-3);
   i1.drag(1,-16,7,-16,7); int c1=b.cur().size(); i1.drag(1,-2,5,2,5.01); is("danebentippen legt fest",b.cur().size()==c1+1); i1.tap("erase"); i1.drag(1,im1.x+1,im1.y+1,im1.x+3,im1.y+1); is("Radierer laesst Bild",b.cur().contains(im1)); String s2=b.save(); Test i2=new Test(); i2.b.load(s2); is("Bild gespeichert",i2.b.save().equals(s2));
   i1.tap("hand"); i1.drag(1,im1.x+1,im1.y+3,im1.x+1,im1.y+3); float s0=24*b.d; double bx=im1.x+im1.w/2+1.25*s0/b.u; i1.drag(1,bx,im1.y,bx,im1.y); is("Papierkorb",!b.cur().contains(im1)); i1.tap("undo"); is("Bild zurueck",b.cur().contains(im1)); }
  // ---- Achsen
  { Test a5=neu(1920,1080,1.5f); b=a5.b; b.press("p12"); a5.tap("paper"); android.graphics.RectF sr=b.ui.scales[1].r; b.down(1,sr.centerX(),sr.centerY(),false); b.up(1); eq("x 1 Kaestchen = 1",b.pages.get(0).sx,2,0); is("Auswahl bleibt offen",b.ui.panel); for(int i=0;i<3;i++)b.press("yp"); eq("y Zehner",b.pages.get(0).sy,10,0); a5.t+=9000; a5.shot("14_achsen"); b.ui.panel=false; is("Text",Board.scaleText('x',2).equals("x: 1 Kästchen = 1")&&Board.scaleText('y',.5).equals("y: 2 Kästchen = 0,5")&&Board.scaleText('y',10).equals("y: 2 Kästchen = 10"));
   a5.tap("dot"); a5.drag(1,1.55,-3.05,1.55,-3.05); is("Punkt (3|30) "+Board.coordText(b.pages.get(0),(El.Dot)a5.last()),Board.coordText(b.pages.get(0),(El.Dot)a5.last()).equals("(3 | 30)")); String s3=b.save(); Test a6=new Test(); a6.b.load(s3); is("Einteilung gespeichert",a6.b.save().equals(s3)&&a6.b.pages.get(0).sy==10);
   is("value",Board.value(.1).equals("0,1")&&Board.value(-2.5).equals("\u22122,5")&&Board.value(.05).equals("0,05")&&Board.value(100).equals("100")&&Board.value(-0.001).equals("0"));
   b.measure=true; a5.tap("new"); a5.tap("line"); a5.drag(1,-3,2,5,-3); b.addImage("b2.jpg",800,600); try{ java.awt.image.BufferedImage pi=new java.awt.image.BufferedImage(842*2,595*2,1); android.graphics.Canvas pc=new android.graphics.Canvas(pi); java.lang.reflect.Field gf=android.graphics.Canvas.class.getDeclaredField("g"); gf.setAccessible(true); ((java.awt.Graphics2D)gf.get(pc)).scale(2,2); float u9=b.u,ox9=b.ox; b.render(pc,0,842,595); javax.imageio.ImageIO.write(pi,"png",new java.io.File("bilder/15_pdf.png")); is("Ansicht nach PDF unveraendert",b.u==u9&&b.ox==ox9&&b.page==1); }catch(Exception ex){throw new RuntimeException(ex);} }
  // ---- Sammlung
  try{ java.io.File dir=java.nio.file.Files.createTempDirectory("tafel").toFile(); Library L=new Library(dir); L.save("8b Umkreis","eins"); Thread.sleep(20); L.save("Übung: 1/2 *.* ä","zwei"); is("Reihenfolge",L.names().equals(Arrays.asList("Übung: 1/2 *.* ä","8b Umkreis"))); is("lesen",L.open("Übung: 1/2 *.* ä").equals("zwei")); is("eindeutig",L.unique("8b Umkreis").equals("8b Umkreis (2)")); String lang=Library.clean(new String(new char[300]).replace("\0","ü€😀 ")); L.save(lang,"x"); is("langer Name",L.open(lang).equals("x")); is("loeschen",L.delete("8b Umkreis")&&!L.has("8b Umkreis")); is("leer",L.openCurrent()==null);
   java.io.File g1=new java.io.File(L.images,"b1.jpg"),g2=new java.io.File(L.images,"b2.jpg"),g3=new java.io.File(L.images,"b3.jpg"); for(java.io.File y:new java.io.File[]{g1,g2,g3})java.nio.file.Files.write(y.toPath(),new byte[]{1}); g1.setLastModified(1000);g2.setLastModified(1000); L.saveCurrent("P\nB 0 0 0 b1.jpg 1 1 1 1\n"); L.tidy(System.currentTimeMillis()); is("aufraeumen",g1.exists()&&!g2.exists()&&g3.exists());
   Test l1=new Test(); l1.b.size(1920,1080,1.5f); l1.tap("line"); l1.drag(1,-3,-6,3,-6); l1.b.title="8b Umkreis"; String s4=l1.b.save(); Test l2=new Test(); l2.b.load(s4); is("Name gespeichert",l2.b.title.equals("8b Umkreis")&&l2.b.save().equals(s4)); l1.b.fresh(); is("neu",l1.b.blank()&&l1.b.title.isEmpty()&&l1.b.pages.size()==1); }catch(Exception ex){throw new RuntimeException(ex);}
  // ---- Strichstaerke
  { Test d5=new Test(); b=d5.b; b.size(1920,1080,1.5f); b.geo.on=false; d5.drag(1,-15,-6,-9,-6); eq("Vorgabe",d5.last().width,.055,1e-6); d5.tap("c2");
   for(int i=0;i<5;i++){ d5.tap("size"); is("Auswahl offen",b.ui.penPanel); if(i==3)d5.shot("17_dicke"); int n5=b.cur().size(); android.graphics.RectF r5=b.ui.pens[i].r; b.down(1,r5.centerX(),r5.centerY(),false); b.up(1); is("gewaehlt",b.ui.size==i&&!b.ui.penPanel&&b.cur().size()==n5); d5.drag(1,-15,-4+i*1.5,-12,-4.6+i*1.5,-9,-4+i*1.5); eq("Dicke "+i,d5.last().width,Board.SIZES[i],1e-6); }
   b.z.x=0;b.z.y=0;b.z.r=4;b.z.t=0; d5.swing(0,1.5); b.up(1); eq("Zirkel dick",d5.last().width,.35,1e-6); d5.t+=9000; d5.shot("18_dicken");
   d5.tap("size"); d5.tap("size"); is("zweites Tippen schliesst",!b.ui.penPanel); d5.tap("size"); d5.tap("paper"); is("Wechsel zum Papier",b.ui.panel&&!b.ui.penPanel); d5.tap("size"); is("Wechsel zurueck",!b.ui.panel&&b.ui.penPanel); b.down(1,300,300,false); b.up(1); is("daneben schliesst",!b.ui.penPanel);
   d5.tap("erase"); b.press("s0"); is("wechselt zum Stift",b.tool.equals("pen")); b.press("s3"); String s5=b.save(); Test d6=new Test(); d6.b.load(s5); is("Dicke gespeichert",d6.b.ui.size==3&&d6.b.save().equals(s5)); d6.b.load("TAFELTOOL 1\nO 0 1 1 0 1\nP 1 0 0 0 1 1\n"); is("Datei aus 1.4",d6.b.pages.size()==1);
   for(float[] q2:ger){Test x=new Test();x.b.size(q2[0],q2[1],q2[2]);x.tap("size");boolean o3=false;for(Ui.Btn v2:x.b.ui.pens)o3|=v2.r.left<0||v2.r.right>q2[0]||v2.r.top<0||v2.r.bottom>x.b.ui.barTop;is("Dickenauswahl passt "+q2[0],!o3);if(q2[0]==1080)x.shot("19_handy");} }
  // ---- Punkte auf dem Kaestchenraster
  { Test kr=neu(1920,1080,1.5f); b=kr.b; kr.tap("dot"); is("Karopapier",b.pages.get(0).grid&&b.pages.get(0).axes==0);
   double[][] tp={{2.2,-3.2,2,-3},{2.3,-3.3,2.5,-3.5},{-4.26,1.74,-4.5,1.5},{-4.24,1.76,-4,2},{0.1,0.1,0,0}};
   for(double[] o:tp){ kr.drag(1,o[0],o[1],o[0],o[1]); El.Dot pk=(El.Dot)kr.last(); eq("Kaestchen x",pk.x,o[2],1e-6); eq("Kaestchen y",pk.y,o[3],1e-6); }
   Random kz=new Random(7); for(int i=0;i<200;i++){ Test z0=neu(1920,1080,1.5f); z0.tap("dot"); double px=kz.nextDouble()*20-10,py=kz.nextDouble()*8-4; z0.drag(1,px,py,px,py); El.Dot pk=(El.Dot)z0.last(); if(Math.abs(pk.x*2-Math.rint(pk.x*2))>1e-6||Math.abs(pk.y*2-Math.rint(pk.y*2))>1e-6||Math.hypot(pk.x-px,pk.y-py)>.36)is("immer naechster Schnittpunkt "+px+" "+py,false); }
   kr.drag(1,2.3,-3,2.3,-3); eq("Nachbar eines Punktes",((El.Dot)kr.last()).x,2.5,1e-6);
   // schraege Linie, Schnittpunkt der Zeichnung, Linie auf dem Raster
   Test k6=neu(1920,1080,1.5f); b=k6.b; El.Seg s6=new El.Seg(0,.055f,false,-6,0,6,3.3),s7=new El.Seg(0,.055f,false,0.3,-4,0.3,4),s8=new El.Seg(0,.055f,false,-6,-3,6,-3); b.pages.get(0).push(new ArrayList<El>(Arrays.asList(s6,s7,s8))); k6.tap("dot");
   k6.drag(1,.33,1.75,.33,1.75); eq("Schnitt der Zeichnung geht vor",((El.Dot)k6.last()).x,.3,1e-6); eq("Schnitt y",((El.Dot)k6.last()).y,6.3*.275,1e-6);
   double lx=-3.25,ly=2.75*.275; k6.drag(1,lx,ly,lx,ly); El.Dot p6=(El.Dot)k6.last(); eq("Punkt auf schraeger Linie",Math.hypot(p6.x-lx,p6.y-ly),0,.01);
   k6.drag(1,-2.27,-3.02,-2.27,-3.02); eq("Linie auf dem Raster: Kaestchen",((El.Dot)k6.last()).x,-2.5,1e-6); eq("y",((El.Dot)k6.last()).y,-3,1e-6); b.measure=false; k6.t+=9000; k6.shot("20_kaestchen");
   // Einrasten aus, Papier ohne Karos, Linie unveraendert
   k6.tap("snap"); k6.drag(1,3.13,-1.21,3.13,-1.21); eq("aus: frei",((El.Dot)k6.last()).x,3.13,.01); k6.tap("snap"); b.press("p00"); k6.drag(1,3.13,-2.21,3.13,-2.21); eq("ohne Karos: frei",((El.Dot)k6.last()).x,3.13,.01);
   Test k7=neu(1920,1080,1.5f); k7.tap("line"); k7.drag(1,-3.2,2.2,1,2.2); eq("Linie rastet nicht am Raster",((El.Seg)k7.last()).x1,-3.2,.01);
   // mit Achsen auch halbe Koordinaten; verkleinert zaehlt das sichtbare Raster
   Test k8=neu(1920,1080,1.5f); b=k8.b; b.press("p12"); k8.tap("dot"); k8.drag(1,2.45,-3.1,2.45,-3.1); is("(2,5|3)",Board.coordText(b.pages.get(0),(El.Dot)k8.last()).equals("(2,5 | 3)"));
   Test k9=neu(1080,2200,2.6f); b=k9.b; for(int i=0;i<30;i++)k9.tap("out"); k9.tap("dot"); k9.drag(1,4.8,-5.3,4.8,-5.3); El.Dot p9=(El.Dot)k9.last(); eq("grobes Raster x",p9.x,4,1e-3); eq("grobes Raster y",p9.y,-6,1e-3); }
  // Zufallstest
  Random R=new Random(4); for(int run=0;run<30;run++){Test x=new Test();int[][] sz={{1920,1080},{3840,2160},{1080,2200},{1280,720}};int[] o=sz[run%4];x.b.size(o[0],o[1],run%4==2?2.6f:run%4==1?2:1.5f);x.b.ruler.on=true; java.awt.image.BufferedImage im=new java.awt.image.BufferedImage(200,100,1); for(int i=0;i<1500;i++){int id=R.nextInt(3); if(i%60==0)x.b.press(new String[]{"pen","line","dot","angle","erase","hand","p12","p01","new","prev","undo","xp","size","s4","s0"}[R.nextInt(14)]); if(i%400==399)x.b.addImage("b"+i+".jpg",400,300);float px=R.nextFloat()*o[0],py=R.nextFloat()*o[1];switch(R.nextInt(6)){case 0:x.b.down(id,px,py,R.nextInt(9)==0,R.nextInt(60),R.nextInt(8)==0?1:0);break;case 1:x.b.up(id);break;case 2:if(R.nextInt(40)==0)x.b.cancel();break;default:x.b.move(id,px,py);} if(i%150==0)x.b.draw(new android.graphics.Canvas(im),true);} String t=x.b.save(); is("keine NaN",!t.contains("NaN")&&!t.contains("Infinity")); Test y=new Test(); y.b.load(t); is("Zufall laden",y.b.save().equals(t)); }
  Test ph=new Test(); ph.b.size(1080,2200,2.6f); ph.b.ruler.on=true; ph.b.ruler.x=-8;ph.b.ruler.y=9; ph.shot("4_hochformat");
  System.out.println(ok+" bestanden, "+bad+" Fehler"); } }
