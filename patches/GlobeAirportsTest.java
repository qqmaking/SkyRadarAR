package tw.skyradar.ar;
import java.io.*;
public final class GlobeAirportsTest{
    static int count;
    static void check(boolean c){if(!c)throw new AssertionError("Airport test "+(count+1));count++;}
    static void coords(GlobeAirports d,String code,double lat,double lon){
        GlobeAirports.Airport a=d.get(code);check(a!=null);check(Math.abs(a.lat-lat)<.15&&Math.abs(a.lon-lon)<.15);
    }
    public static void main(String[] args)throws Exception{
        AirportNames.install(null,new FileInputStream(args[1]));
        GlobeAirports d=GlobeAirports.read(new FileInputStream(args[0]));
        check(d.all.size()>=6000);check(d.all.stream().map(a->a.country).distinct().count()>=150);
        check(d.all.stream().filter(a->a.scheduled).count()>=3000);
        coords(d,"TPE",25.08,121.23);coords(d,"RMQ",24.26,120.62);coords(d,"TSA",25.07,121.55);coords(d,"KHH",22.58,120.35);
        coords(d,"NRT",35.77,140.39);coords(d,"ICN",37.46,126.44);coords(d,"JFK",40.64,-73.78);coords(d,"SYD",-33.95,151.18);
        check(d.get("RCTP")==d.get("TPE"));check(d.get("tpe")==d.get("TPE"));check(d.get("INVALID")==null);
        check(d.get("TPE").label().equals("桃園 TPE"));check(d.search("清泉崗",20).contains(d.get("RMQ")));
        check(d.search("rctp",20).get(0)==d.get("TPE"));check(d.search(" ",20).isEmpty());check(d.search("airport",5).size()<=5);
        check(!GlobeAirports.eligible(d.get("TPE"),1,0));check(GlobeAirports.eligible(d.get("TPE"),1,1));
        check(GlobeAirports.eligible(d.get("GNI"),20,1));check(GlobeAirports.eligible(d.get("GNI"),1,2));
        GlobeMath.Camera c=new GlobeMath.Camera(400,400,121.23,25.08,12);
        GlobeMath.Point p=c.project(d.get("TPE").lat,d.get("TPE").lon,0);check(p.visible&&Math.hypot(p.x-c.cx,p.y-c.cy)<15);
        p=c.project(d.get("JFK").lat,d.get("JFK").lon,0);check(!p.visible);
        System.out.println("All "+count+" airport checks passed. Catalog "+d.all.size()+" airports.");
    }
}
