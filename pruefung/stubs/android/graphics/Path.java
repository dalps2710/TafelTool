package android.graphics; import java.awt.geom.*;
public class Path { public enum Direction{CW,CCW} final Path2D.Float p=new Path2D.Float();
 public void moveTo(float x,float y){p.moveTo(x,y);} public void lineTo(float x,float y){p.lineTo(x,y);} public void quadTo(float a,float b,float x,float y){p.quadTo(a,b,x,y);} public void close(){p.closePath();}
 public void addCircle(float x,float y,float r,Direction d){p.append(new Ellipse2D.Float(x-r,y-r,2*r,2*r),false);} public void addArc(RectF r,float s,float w){p.append(new Arc2D.Float(r.left,r.top,r.width(),r.height(),-s,-w,Arc2D.OPEN),false);} }
