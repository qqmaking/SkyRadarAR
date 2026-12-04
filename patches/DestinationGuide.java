package tw.skyradar.ar;

/** Destination guide geometry. A direct great-circle guide, NOT a filed flight plan. */
final class DestinationGuide {
    static final double R=6371008.8;
    static boolean validCoordinate(double lat,double lon){
        return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;
    }
    static double bearing(double lat,double lon,double dstLat,double dstLon){
        if(!validCoordinate(lat,lon)||!validCoordinate(dstLat,dstLon))return Double.NaN;
        double p=Math.toRadians(lat),q=Math.toRadians(dstLat),d=Math.toRadians(dstLon-lon);
        double y=Math.sin(d)*Math.cos(q),x=Math.cos(p)*Math.sin(q)-Math.sin(p)*Math.cos(q)*Math.cos(d);
        if(Math.hypot(x,y)<1e-12)return Double.NaN;
        return (Math.toDegrees(Math.atan2(y,x))+360)%360;
    }
    static double distance(double lat,double lon,double dstLat,double dstLon){
        if(!validCoordinate(lat,lon)||!validCoordinate(dstLat,dstLon))return Double.NaN;
        double p=Math.toRadians(lat),q=Math.toRadians(dstLat),d=Math.toRadians(dstLon-lon);
        double s=Math.sin((q-p)*.5),t=Math.sin(d*.5);
        double h=s*s+Math.cos(p)*Math.cos(q)*t*t;
        return 2*R*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }
    /** Rotation in Canvas coordinates: an upright icon has its nose along -Y. */
    static float rotation(double x0,double y0,double x1,double y1){
        double dx=x1-x0,dy=y1-y0;
        if(!Double.isFinite(dx)||!Double.isFinite(dy)||Math.hypot(dx,dy)<.3)return Float.NaN;
        return (float)Math.toDegrees(Math.atan2(dx,-dy));
    }
    /** A geographic guide projected at the current aircraft altitude. No descent is assumed. */
    static Geo.Target[] route(double obsLat,double obsLon,double obsAlt,double lat,double lon,double alt,
                              double destLat,double destLon){
        double d=distance(lat,lon,destLat,destLon),b=bearing(lat,lon,destLat,destLon);
        if(!validCoordinate(obsLat,obsLon)||!Double.isFinite(obsAlt)||!Double.isFinite(alt)
                ||!Double.isFinite(d)||!Double.isFinite(b)||d<10)return new Geo.Target[0];
        int n=40;
        Geo.Target[] out=new Geo.Target[n+1];
        for(int i=0;i<=n;i++){
            // More points close to the plane, where the AR projection changes most rapidly.
            double f=i/(double)n;f=f*f;
            double[] ll=i==n?new double[]{destLat,destLon}:Geo.advance(lat,lon,b,d*f);
            out[i]=Geo.relative(obsLat,obsLon,obsAlt,ll[0],ll[1],alt);
        }
        return out;
    }
}
