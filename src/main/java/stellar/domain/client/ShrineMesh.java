package stellar.domain.client;

import com.mojang.blaze3d.vertex.*;
import java.util.function.Consumer;

/** All dimensions here are in blocks. Buildings and ring engravings are uploaded once. */
final class ShrineMesh {
    private final BufferBuilder b;
    private ShrineMesh(BufferBuilder b) { this.b=b; }

    static VertexBuffer bake(Consumer<ShrineMesh> draw) {
        var builder = new BufferBuilder(8192);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        draw.accept(new ShrineMesh(builder));
        var mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        mesh.upload(builder.end());
        VertexBuffer.unbind();
        return mesh;
    }
    private void vertex(double x,double y,double z,int rgb,int alpha) {
        b.vertex(x,y,z).color(rgb>>16&255,rgb>>8&255,rgb&255,alpha).endVertex();
    }
    void quad(double x0,double y0,double z0,double x1,double y1,double z1,
              double x2,double y2,double z2,double x3,double y3,double z3,int rgb,int alpha) {
        vertex(x0,y0,z0,rgb,alpha); vertex(x1,y1,z1,rgb,alpha);
        vertex(x2,y2,z2,rgb,alpha); vertex(x3,y3,z3,rgb,alpha);
    }
    void box(double x,double y,double z,double X,double Y,double Z,int color) {
        int shade = (color>>1)&0x7f7f7f;
        quad(x,Y,z,X,Y,z,X,Y,Z,x,Y,Z,color,255);
        quad(x,y,Z,X,y,Z,X,y,z,x,y,z,shade,255);
        quad(x,y,z,X,y,z,X,Y,z,x,Y,z,color,255);
        quad(X,y,Z,x,y,Z,x,Y,Z,X,Y,Z,color,255);
        quad(x,y,Z,x,y,z,x,Y,z,x,Y,Z,shade,255);
        quad(X,y,z,X,y,Z,X,Y,Z,X,Y,z,shade,255);
    }

    /** One eight-block span, in local coordinates. Repeated with the server's wave front. */
    static void bridgeSpan(ShrineMesh m) {
        m.box(-5,.04,0,5,.41,8,0x503035);
        for (int i=0;i<12;i++) {
            double z=i*8.0/12;
            int timber=i%3==0?0x965951:i%3==1?0xa36455:0x8b534b;
            m.box(-5,.41,z+.009,5,.50,z+8.0/12-.009,timber);
        }
        for (int side : new int[]{-1,1}) {
            double x=side*4.76;
            m.box(x-.13,.62,0,x+.13,.82,8,0x9d3638);
            m.box(x-.16,1.55,0,x+.16,1.72,8,0xb24a41);
            m.box(x-.18,1.72,0,x+.18,1.79,8,0xdfac73);
            for(int z : new int[]{1,3,5,7}) m.box(x-.061,.8,z-.06,x+.061,1.58,z+.06,0x973735);
            m.box(x-.25,-.85,.25,x+.25,2.0,.79,0xa13836);
            m.box(x-.32,1.98,.2,x+.32,2.1,.84,0x51343b);
            m.box(x-.20,2.1,.32,x+.20,2.57,.72,0xffcd87);
            m.box(x-.29,2.55,.23,x+.29,2.68,.81,0x503643);
        }
    }

    static void sphere(ShrineMesh m) {
        for (int ring=0;ring<40;ring++) {
            double a=Math.PI*(ring/40.0-.5), b=a+Math.PI/40;
            for (int i=0;i<96;i++) {
                double u=i*Math.PI/48, v=(i+1)*Math.PI/48;
                m.quad(Math.cos(a)*Math.cos(u),Math.sin(a),Math.cos(a)*Math.sin(u),
                        Math.cos(b)*Math.cos(u),Math.sin(b),Math.cos(b)*Math.sin(u),
                        Math.cos(b)*Math.cos(v),Math.sin(b),Math.cos(b)*Math.sin(v),
                        Math.cos(a)*Math.cos(v),Math.sin(a),Math.cos(a)*Math.sin(v),0x030205,255);
            }
        }
    }

    private static final int INK=0x252333, TILE=0x423e5b, TILE_LIGHT=0x5a536d, GOLD=0xe9b870;
    private static final int LACQUER=0xb94231, WOOD=0x57312e, IVORY=0xf4d7ab;

    // Octagonal shafts catch light on one side, even under a midnight sky.
    private void shaft(double x,double z,double y,double top,double bottomR,double topR,int color) {
        for (int i=0;i<8;i++) {
            double a=i*Math.PI/4,b=a+Math.PI/4;
            double tint=.76+.24*Math.cos(a+.65);
            int c=((int)((color>>16&255)*tint)<<16)|((int)((color>>8&255)*tint)<<8)|(int)((color&255)*tint);
            quad(x+bottomR*Math.cos(a),y,z+bottomR*Math.sin(a),x+bottomR*Math.cos(b),y,z+bottomR*Math.sin(b),
                    x+topR*Math.cos(b),top,z+topR*Math.sin(b),x+topR*Math.cos(a),top,z+topR*Math.sin(a),c,255);
        }
    }

    private void pillar(double x,double z,double y,double top,double r) {
        box(x-r*1.3,y,z-r*1.3,x+r*1.3,y+1,z+r*1.3,0x8e8390);
        shaft(x,z,y+1,top,r,r*.87,LACQUER);
        shaft(x,z,y+1,y+2.6,r*1.07,r*1.07,INK);
        shaft(x,z,y+2.5,y+2.72,r*1.1,r*1.1,GOLD);
        box(x-r*1.4,top-1.1,z-r*1.3,x+r*1.4,top,z+r*1.3,WOOD);
    }

    // A continuous curved beam. Shared endpoints keep the gilded edge flush with the lacquer.
    private void beam(double x,double y,double X,double Y,double z,double depth,double h,int color) {
        quad(x,y,z,X,Y,z,X,Y+h,z,x,y+h,z,color,255);
        quad(x,y,z+depth,X,Y,z+depth,X,Y+h,z+depth,x,y+h,z+depth,color,255);
        quad(x,y+h,z,X,Y+h,z,X,Y+h,z+depth,x,y+h,z+depth,color,255);
        quad(x,y,z,x,y,z+depth,X,Y,z+depth,X,Y,z,INK,255);
        quad(x,y,z,x,y+h,z,x,y+h,z+depth,x,y,z+depth,color,255);
        quad(X,Y,z,X,Y+h,z,X,Y+h,z+depth,X,Y,z+depth,color,255);
    }

    private void torii() {
        double z=-29;
        for (int side : new int[]{-1,1}) pillar(side*12,z,0,23,1.35);
        box(-16,16.4,z-1,16,18.0,z+1,LACQUER);
        box(-1.65,17.3,z-1.13,1.65,22.6,z+1.13,GOLD);
        box(-1.35,17.7,z-1.22,1.35,22.3,z-1.1,INK);
        for(int i=-10;i<10;i++) {
            double x=i*2, X=x+2;
            double y=22+2.8*Math.pow(x/20,4), Y=22+2.8*Math.pow(X/20,4);
            beam(x,y,X,Y,z-1.4,2.8,1.35,LACQUER);
            beam(x,y+1.35,X,Y+1.35,z-1.7,3.4,.24,GOLD);
            beam(x,y+1.59,X,Y+1.59,z-1.85,3.7,.78,INK);
        }
        for(int x=-12;x<12;x++) {
            double y=13.25+2.15*x*x/144.0,Y=13.25+2.15*(x+1)*(x+1)/144.0;
            beam(x,y,x+1,Y,z-.4,.8,.38,0xcaa36d);
            if (x%4==0 && x>-12) {
                beam(x,y-1.1,x+.42,y-.9,z-.43,.12,1,IVORY);
                beam(x+.32,y-1.75,x+.8,y-1.55,z-.44,.12,.82,IVORY);
            }
        }
    }

    private void lantern(double x,double z,double top) {
        box(x-.08,top-1.4,z-.08,x+.08,top,z+.08,GOLD);
        shaft(x,z,top-2,top-1.4,1.35,.4,INK);
        shaft(x,z,top-3.8,top-2,.91,1.04,0xffcd80);
        for (int i=0;i<8;i++) {
            double a=i*Math.PI/4, X=x+.91*Math.cos(a), Z=z+.91*Math.sin(a);
            box(X-.07,top-3.8,Z-.07,X+.07,top-2,Z+.07,WOOD);
        }
        shaft(x,z,top-4.1,top-3.8,.45,1.16,INK);
        box(x-.12,top-4.8,z-.12,x+.12,top-4,z+.12,LACQUER);
    }

    // Sweep shrinking rectangles from the eaves to the ridge. The corners rise,
    // while the slope steepens towards the ridge like a tiled irimoya roof.
    private void roof(double width,double depth,double ridge,double base,double height) {
        for (int flank=0;flank<4;flank++) {
            int n=flank%2==0?32:16;
            for (int i=0;i<n;i++) {
                double u=2.0*i/n-1,U=2.0*(i+1)/n-1;
                for (int row=0;row<8;row++) {
                    double v=row/8.0,V=(row+1)/8.0;
                    int c=i%4==0?TILE_LIGHT:TILE;
                    roofPoint(width,depth,ridge,base,height,flank,u,v,c);
                    roofPoint(width,depth,ridge,base,height,flank,U,v,c);
                    roofPoint(width,depth,ridge,base,height,flank,U,V,c);
                    roofPoint(width,depth,ridge,base,height,flank,u,V,c);
                }
                for (int band=0;band<2;band++) {
                    int c=band==0?GOLD:WOOD;
                    double y=base-(band==0?.22:1),h=band==0?.22:.78;
                    roofPoint(width,depth,ridge,y,height,flank,u,0,c);
                    roofPoint(width,depth,ridge,y,height,flank,U,0,c);
                    roofPoint(width,depth,ridge,y+h,height,flank,U,0,c);
                    roofPoint(width,depth,ridge,y+h,height,flank,u,0,c);
                }
            }
        }
        box(-ridge-.7,base+height-.15,-.65,ridge+.7,base+height+.55,.65,INK);
        for (int sign : new int[]{-1,1}) {
            double x=sign*ridge;
            beam(x,base+height+.25,x+sign*2.8,base+height+2.6,-.4,.8,.45,GOLD);
        }
    }

    private void roofPoint(double w,double d,double ridge,double base,double h,int side,double u,double v,int c) {
        double width=w+(ridge-w)*v, depth=d*(1-v);
        double x=side%2==0?u*width:(side==1?width:-width);
        double z=side%2==1?u*depth:(side==0?-depth:depth);
        double y=base+h*(.33*v+.67*v*v)+2.6*Math.pow(Math.abs(u),5)*(1-v)*(1-v);
        vertex(x,y,z,c,255);
    }

    static void shrine(ShrineMesh m) {
        m.torii();
        for(int step=0;step<10;step++)
            m.box(-9,0,-24+step,9,.44*(step+1),-22.98+step,step%2==0?0x8e8593:0xa096a0);
        m.box(-25,0,-14.5,25,3.6,16,0x706878);
        m.box(-25.5,3.6,-15,25.5,4.4,16.5,0xb6a6a5);
        m.box(-20,4.4,-8,20,17.4,11,WOOD);
        for(int x=-18;x<=18;x+=6) {
            m.box(x-2.5,6.2,-8.08,x+2.5,15.2,-8,IVORY);
            for(int j=-2;j<=2;j++) m.box(x+j-.08,6.2,-8.24,x+j+.08,15.2,-8.08,WOOD);
            for(int j=8;j<=14;j+=2) m.box(x-2.5,j,-8.25,x+2.5,j+.13,-8.08,WOOD);
        }
        m.box(-2.8,4.4,-8.5,2.8,13.2,-8.28,LACQUER);
        m.box(-.10,4.4,-8.6,.10,13.2,-8.45,GOLD);
        for (int z : new int[]{-12,12}) {
            for(int x=-21;x<=21;x+=7) {
                m.pillar(x,z,4.4,18.2,.66);
                m.box(x-1.25,16.4,z-.8,x+1.25,17.2,z+.8,LACQUER);
                m.box(x-1.65,17.2,z-.74,x+1.65,17.65,z+.74,GOLD);
            }
            m.box(-24,17.7,z-.8,24,18.8,z+.8,LACQUER);
        }
        for(int side : new int[]{-1,1}) {
            for(int x=10;x<=24;x+=2) m.box(side*x-.18,4.4,-14.6,side*x+.18,6.65,-14.2,LACQUER);
            m.box(side<0?-24:10,6.5,-14.7,side<0?-10:24,6.8,-14.05,WOOD);
            for(int z=-14;z<=16;z+=3) m.box(side*24-.18,4.4,z-.18,side*24+.18,6.65,z+.18,LACQUER);
            m.box(side*24-.35,6.5,-14.7,side*24+.35,6.8,16.35,WOOD);
            m.lantern(side*10.5,-12.3,17.6);
            m.lantern(side*18,-12.3,17.6);
        }
        m.roof(29,18,15,18.7,7.1);
        m.box(-13,24.3,-5.3,13,28.4,5.3,LACQUER);
        for(int x=-10;x<=10;x+=4) m.box(x-1.3,25.4,-5.4,x+1.3,27.7,-5.3,IVORY);
        m.roof(18.5,8.4,8.5,28.5,9.0);
        m.box(-2.3,37.5,-1.2,2.3,39,1.2,INK);
    }

    private void line(double x,double z,double X,double Z,double width,int color,int alpha) {
        double length=Math.hypot(X-x,Z-z);
        double dx=(Z-z)*width/length, dz=(x-X)*width/length;
        quad(x-dx,0,z-dz,x+dx,0,z+dz,X+dx,0,Z+dz,X-dx,0,Z-dz,color,alpha);
    }

    static void astrolabe(ShrineMesh m) {
        int gold=0xffce79, violet=0xc69aff;
        for (double radius : new double[]{.19,.61,.91,1}) {
            for (int i=0;i<112;i++) {
                double a=i*Math.PI/56,b=(i+1)*Math.PI/56;
                m.line(radius*Math.cos(a),radius*Math.sin(a),radius*Math.cos(b),radius*Math.sin(b),
                        .0035,radius==.61?violet:gold,225);
            }
        }
        for(int i=0;i<72;i++) {
            double a=i*Math.PI/36, x=Math.cos(a),z=Math.sin(a);
            m.line(x*.975,z*.975,x*(i%6==0?.91:.948),z*(i%6==0?.91:.948),.0028,gold,220);
            if(i%9==0) {
                double b=a+Math.PI*.75;
                m.line(x*.61,z*.61,Math.cos(b)*.61,Math.sin(b)*.61,.0025,violet,190);
                m.line(x*.84,z*.84,x*.91,z*.91,.008,gold,230);
            }
        }
        m.line(-.15,-.08,.78,.42,.009,gold,255);
    }
}
