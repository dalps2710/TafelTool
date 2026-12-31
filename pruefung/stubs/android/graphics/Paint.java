package android.graphics;
public class Paint { public static final int ANTI_ALIAS_FLAG=1,SUBPIXEL_TEXT_FLAG=128,FILTER_BITMAP_FLAG=2; public enum Style{FILL,STROKE,FILL_AND_STROKE} public enum Cap{BUTT,ROUND,SQUARE} public enum Join{MITER,ROUND,BEVEL} public enum Align{LEFT,CENTER,RIGHT}
 Style style=Style.FILL; Cap cap=Cap.BUTT; Join join=Join.MITER; Align align=Align.LEFT; float width,size=12; int color=0xff000000; PathEffect pe;
 public Paint(int f){} public void setStyle(Style s){style=s;} public Style getStyle(){return style;} public void setStrokeCap(Cap c){cap=c;} public void setStrokeJoin(Join j){join=j;} public void setTextAlign(Align a){align=a;}
 public void setStrokeWidth(float w){width=w;} public void setTextSize(float s){size=s;} public float getTextSize(){return size;} public void setColor(int c){color=c;} public int getColor(){return color;} public PathEffect setPathEffect(PathEffect p){pe=p;return p;}
 static final java.awt.Graphics2D G=new java.awt.image.BufferedImage(1,1,1).createGraphics();
 java.awt.Font font(){return new java.awt.Font("Liberation Sans",0,1).deriveFont(size);} public float measureText(String s){return (float)font().getStringBounds(s,new java.awt.font.FontRenderContext(null,true,true)).getWidth();} }
