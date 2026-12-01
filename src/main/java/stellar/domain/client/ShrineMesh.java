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

    static void shrine(ShrineMesh m) {
        int red=0xa6382d, vermilion=0xd95338, wood=0x50302d, roof=0x363451, gold=0xffc96f;
        // Torii stands at the threshold, twelve blocks in front of the sanctuary.
        for (int side : new int[]{-1,1}) {
            int x=side*5;
            m.box(x-.5,0,-11,x+.5,10,-10,vermilion);
            m.box(x-.7,0,-11.2,x+.7,1.4,-9.8,wood);
        }
        m.box(-7,7.5,-11.2,7,8,-9.8,red);
        m.box(-8,10,-11.6,8,10.8,-9.4,vermilion);
        m.box(-8.4,10.8,-11.8,8.4,11.2,-9.2,roof);
        for (int side : new int[]{-1,1}) m.box(side*8-.55,11,-11.8,side*8+.55,11.55,-9.2,roof);
        m.box(-.7,7.8,-11.3,.7,10,-9.8,wood);
        for (int step=0;step<4;step++) m.box(-5,0,-8+step,5,(step+1)*.4,-6.9+step,0x817680);
        m.box(-9,0,-4,9,1.7,9,0x777182);
        m.box(-7,1.7,-3,7,8,7,wood);
        for(int x=-6;x<=6;x+=3) {
            m.box(x-.8,3,-3.1,x+.8,6.8,-3,0xffca80);
            m.box(x-.08,3,-3.2,x+.08,6.8,-3.1,wood);
            m.box(x-.85,4.8,-3.2,x+.85,5,-3.1,wood);
        }
        for(int x=-8;x<=8;x+=4) m.box(x-.26,1.7,-4.4,x+.26,8.8,-3.8,vermilion);
        for(int tier=0;tier<2;tier++) {
            double width=11-tier*3, depth=7-tier*2, base=8+tier*4;
            for(int row=0;row<5;row++) {
                double w=width-row*.95, d=depth-row*.68, y=base+row*.72;
                m.box(-w,y,-d+2,w,y+.8,d+2,row==0?gold:roof);
                for(int side:new int[]{-1,1}) {
                    double x=side*w;
                    m.box(x-.5,y+.6,-d+2,x+.5,y+1.15,-d+2.8,roof);
                }
            }
        }
        m.box(-3.5,15.5,-.5,3.5,16.9,1.5,roof);
        for(int x:new int[]{-7,7}) {
            m.box(x-.65,5,-4.8,x+.65,6.3,-3.6,0xffbd57);
            m.box(x-.8,6.3,-4.9,x+.8,6.6,-3.5,wood);
        }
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
