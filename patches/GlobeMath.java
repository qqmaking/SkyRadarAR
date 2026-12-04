package tw.skyradar.ar;

/** Orthographic sphere projection. Aircraft altitude is in meters, not visually exaggerated. */
final class GlobeMath {
    static final double R=6371008.8, RAD=Math.PI/180;
    static double wrap(double v){return ((v+180)%360+360)%360-180;}
    static double clamp(double x,double a,double b){return Math.max(a,Math.min(b,x));}
    static final class Camera {
        final double lon,lat,cx,cy,r,sp,cp;
        final int w,h;
        Camera(int w,int h,double lon,double lat,double zoom){
            this.w=w;this.h=h;this.lon=wrap(lon);this.lat=clamp(lat,-89.9,89.9);
            cx=w*.5;cy=h*.5;r=Math.max(1,Math.min(w,h)*.445*clamp(zoom,1,60));
            sp=Math.sin(this.lat*RAD);cp=Math.cos(this.lat*RAD);
        }
        Point project(double latitude,double longitude,double altitude){
            if(!DestinationGuide.validCoordinate(latitude,longitude)||!Double.isFinite(altitude))return null;
            double p=latitude*RAD,l=wrap(longitude-lon)*RAD,sp2=Math.sin(p),cp2=Math.cos(p),cl=Math.cos(l);
            double radius=1+Math.max(0,altitude)/R;
            double x=radius*cp2*Math.sin(l),y=radius*(cp*sp2-sp*cp2*cl),z=radius*(sp*sp2+cp*cp2*cl);
            return new Point(cx+r*x,cy-r*y,z,z>=0||x*x+y*y>=1-1e-12);
        }
        /** Inverse projection of surface point in normalized camera coordinates. */
        boolean inverse(double x,double y,double[] out){
            double q=x*x+y*y;if(q>1)return false;
            double z=Math.sqrt(Math.max(0,1-q));
            out[0]=Math.asin(clamp(sp*z+cp*y,-1,1))/RAD;
            out[1]=wrap(lon+Math.atan2(x,cp*z-sp*y)/RAD);
            out[2]=z;
            return true;
        }
    }
    static final class Point{
        final double x,y,z;final boolean visible;
        Point(double x,double y,double z,boolean visible){this.x=x;this.y=y;this.z=z;this.visible=visible;}
    }
    static float heading(Camera c,double lat,double lon,double altitude,double bearing){
        if(!Double.isFinite(bearing)||bearing<0||bearing>=360)return Float.NaN;
        Point a=c.project(lat,lon,altitude);
        double[] ll=Geo.advance(lat,lon,bearing,10000);
        Point b=c.project(ll[0],ll[1],altitude);
        return a==null||b==null||!a.visible||!b.visible?Float.NaN:DestinationGuide.rotation(a.x,a.y,b.x,b.y);
    }
}