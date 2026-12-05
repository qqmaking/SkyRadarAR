package tw.skyradar.ar;
import java.util.*;

/** Shared offline airport catalog -> true bearing + approximate ground-coordinate projection. */
final class ArAirportGuide {
    static final class Nearby{
        final GlobeAirports.Airport airport;
        final double distance,azimuth;
        final Geo.Target ground;
        Nearby(GlobeAirports.Airport a,double dist,double az,Geo.Target ground){
            airport=a;distance=dist;azimuth=az;this.ground=ground;
        }
    }
    static List<Nearby> nearby(GlobeAirports catalog,double lat,double lon,double altitude,boolean hasAltitude,int radiusKm){
        if(!DestinationGuide.validCoordinate(lat,lon))return Collections.emptyList();
        double limit=Math.max(25,Math.min(500,radiusKm))*1000.0;
        ArrayList<Nearby> out=new ArrayList<>();
        for(GlobeAirports.Airport a:catalog.all){
            // Nearby civil airports, including regional airfields with IATA codes.
            if(!a.scheduled&&a.iata.isEmpty()&&a.rank<3)continue;
            if(Math.abs(a.lat-lat)>limit/110000.0+.02)continue;
            double dist=DestinationGuide.distance(lat,lon,a.lat,a.lon);
            if(!Double.isFinite(dist)||dist<100||dist>limit)continue;
            double bearing=DestinationGuide.bearing(lat,lon,a.lat,a.lon);
            if(!Double.isFinite(bearing))continue;
            Geo.Target ground=hasAltitude&&Double.isFinite(altitude)&&Double.isFinite(a.elevationM)
                ?Geo.relative(lat,lon,altitude,a.lat,a.lon,a.elevationM):null;
            out.add(new Nearby(a,dist,bearing,ground));
        }
        out.sort(Comparator.comparingDouble(a->a.distance));
        if(out.size()>100)return Collections.unmodifiableList(new ArrayList<>(out.subList(0,100)));
        return Collections.unmodifiableList(out);
    }
    static double wrap(double degrees){return ((degrees+180)%360+360)%360-180;}
    /** Camera looks down device -Z; matrix maps to magnetic ENU. Declination converts to true north. */
    static double heading(float[] r,double declination){
        if(r==null||r.length<9||!Double.isFinite(declination))return Double.NaN;
        double east=-r[2],north=-r[5];
        if(!Double.isFinite(east)||!Double.isFinite(north)||Math.hypot(east,north)<.15)return Double.NaN;
        return (Math.toDegrees(Math.atan2(east,north))+declination+360)%360;
    }
    /** A horizontal bearing guide, explicitly not a physical camera projection. */
    static double bearingX(double bearing,double heading,double fx,double cx,double width){
        if(!Double.isFinite(bearing)||!Double.isFinite(heading)||!Double.isFinite(fx)||fx<=0||width<=0)return Double.NaN;
        double delta=wrap(bearing-heading);
        if(Math.abs(delta)>=89)return Double.NaN;
        double x=cx+fx*Math.tan(Math.toRadians(delta));
        return x>=0&&x<=width?x:Double.NaN;
    }
}
