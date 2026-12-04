package tw.skyradar.ar;
import java.io.*;
public final class GlobeMathTest{
    static int n;
    static void check(boolean x){if(!x)throw new AssertionError("Globe test "+(n+1));n++;}
    static void eq(double a,double b,double tol){check(Math.abs(a-b)<=tol);}
    public static void main(String[] args)throws Exception{
        GlobeLand l=GlobeLand.read(new FileInputStream(args[0]));
        check(l.isLand(121,24));check(l.isLand(90,30));check(!l.isLand(-140,0));check(!l.isLand(0,0));check(l.isLand(20,-80));
        check(l.isLand(-100,40));check(l.isLand(135,-25));check(l.isLand(180,-80)==l.isLand(-180,-80));
        GlobeMath.Camera c=new GlobeMath.Camera(400,300,120,23,1);
        GlobeMath.Point p=c.project(23,120,0);eq(p.x,200,1e-8);eq(p.y,150,1e-8);check(p.visible);
        check(!c.project(-23,-60,0).visible);check(c.project(23,120,10000).z>1);
        for(double[] ll:new double[][]{{23,120},{25,121},{-10,150},{60,80}}){
            p=c.project(ll[0],ll[1],0);double[] out=new double[3];
            check(p.visible&&c.inverse((p.x-c.cx)/c.r,(c.cy-p.y)/c.r,out));
            eq(out[0],ll[0],1e-7);eq(GlobeMath.wrap(out[1]-ll[1]),0,1e-7);
        }
        c=new GlobeMath.Camera(400,300,179,0,20);p=c.project(0,-179,0);check(p.x>c.cx&&p.visible);
        double[] out=new double[3];check(c.inverse((p.x-c.cx)/c.r,0,out));eq(out[1],-179,1e-7);
        check(!c.inverse(2,0,out));
        c=new GlobeMath.Camera(400,300,120,23,25);
        eq(GlobeMath.heading(c,23,120,10000,90),90,.1);eq(GlobeMath.heading(c,23,120,10000,0),0,.1);
        eq(GlobeMath.heading(c,23,120,10000,270),-90,.1);
        check(Float.isNaN(GlobeMath.heading(c,23,120,10000,Double.NaN)));
        check(c.project(Double.NaN,0,0)==null);
        System.out.println("All "+n+" globe geography, projection and heading checks passed.");
    }
}