package tw.skyradar.ar;
public final class DestinationGuideTest{
    static int count;
    static void check(boolean condition){if(!condition)throw new AssertionError("DestinationGuide check "+(count+1));count++;}
    static void eq(double a,double b,double tol){check(Math.abs(a-b)<=tol);}
    public static void main(String[] args){
        eq(DestinationGuide.rotation(100,100,100,20),0,.001);
        eq(DestinationGuide.rotation(100,100,200,100),90,.001);
        eq(DestinationGuide.rotation(100,100,100,200),180,.001);
        eq(DestinationGuide.rotation(100,100,20,100),-90,.001);
        eq(DestinationGuide.rotation(0,0,5,-5),45,.001);
        check(Float.isNaN(DestinationGuide.rotation(1,1,1,1)));
        check(Float.isNaN(DestinationGuide.rotation(Double.NaN,0,2,2)));
        eq(DestinationGuide.bearing(0,0,0,10),90,.001);
        eq(DestinationGuide.bearing(0,0,0,-10),270,.001);
        eq(DestinationGuide.bearing(0,0,10,0),0,.001);
        eq(DestinationGuide.bearing(0,179,0,-179),90,.001);
        eq(DestinationGuide.distance(0,179,0,-179),222390,5);
        check(Double.isNaN(DestinationGuide.bearing(0,0,0,0)));
        check(Double.isNaN(DestinationGuide.bearing(0,0,0,180)));
        check(Double.isNaN(DestinationGuide.distance(91,0,0,0)));
        check(!DestinationGuide.validCoordinate(Double.NaN,0));
        Geo.Target[] g=DestinationGuide.route(24,120,0,24,120,10000,37.46,126.44);
        check(g.length==41);
        eq(g[0].up,10000,.01);
        eq(g[0].east,0,.01);
        Geo.Target dest=Geo.relative(24,120,0,37.46,126.44,10000);
        eq(g[40].east,dest.east,.01);
        eq(g[40].north,dest.north,.01);
        eq(g[40].up,dest.up,.01);
        check(g[1].distance<g[20].distance);
        check(DestinationGuide.route(24,120,0,24,120,10000,Double.NaN,0).length==0);
        check(DestinationGuide.route(24,120,0,24,120,10000,24,120).length==0);
        System.out.println("All "+count+" projected heading and destination geometry checks passed.");
    }
}
