package tw.skyradar.ar;
import java.io.*;
import java.util.*;
public final class ArAirportGuideTest{
    static int n;
    static void check(boolean b){if(!b)throw new AssertionError("AR airport check "+(n+1));n++;}
    static void eq(double a,double b,double tol){check(Math.abs(a-b)<=tol);}
    public static void main(String[] args)throws Exception{
        GlobeAirports d=GlobeAirports.read(new FileInputStream(args[0]));
        check(d.all.stream().filter(a->Double.isFinite(a.elevationM)).count()>5000);
        check(Double.isFinite(d.get("RMQ").elevationM));
        List<ArAirportGuide.Nearby> nearby=ArAirportGuide.nearby(d,24.1,120.7,80,true,250);
        check(!nearby.isEmpty()&&nearby.size()<=100);
        ArAirportGuide.Nearby rmq=nearby.stream().filter(a->a.airport.iata.equals("RMQ")).findFirst().orElseThrow();
        check(rmq.distance>10000&&rmq.distance<30000);
        check(rmq.azimuth>270&&rmq.azimuth<360);
        check(rmq.ground!=null);check(nearby.stream().noneMatch(a->a.airport.iata.equals("JFK")));
        for(int i=1;i<nearby.size();i++)check(nearby.get(i-1).distance<=nearby.get(i).distance);
        check(ArAirportGuide.nearby(d,24.1,120.7,0,false,250).stream().allMatch(a->a.ground==null));
        check(ArAirportGuide.nearby(d,Double.NaN,0,0,false,250).isEmpty());
        float[] north={1,0,0,0,0,-1,0,1,0};
        float[] east={0,0,-1,-1,0,0,0,1,0};
        eq(ArAirportGuide.heading(north,0),0,1e-6);
        eq(ArAirportGuide.heading(east,0),90,1e-6);
        eq(ArAirportGuide.heading(north,5),5,1e-6);
        check(Double.isNaN(ArAirportGuide.heading(new float[]{1,0,0,0,1,0,0,0,-1},0)));
        eq(ArAirportGuide.bearingX(0,0,500,200,400),200,1e-6);
        check(ArAirportGuide.bearingX(10,0,500,200,400)>200);
        check(ArAirportGuide.bearingX(350,0,500,200,400)<200);
        check(Double.isNaN(ArAirportGuide.bearingX(180,0,500,200,400)));
        check(Double.isNaN(ArAirportGuide.bearingX(60,0,500,200,400)));
        check(Double.isNaN(ArAirportGuide.bearingX(20,Double.NaN,500,200,400)));
        Geo.Projection q=Geo.project(new Geo.Target(0,1000,0),north,0,500,500,200,300);
        eq(q.x,200,1e-6);eq(q.y,300,1e-6);
        check(Geo.project(new Geo.Target(0,-1000,0),north,0,500,500,200,300)==null);
        System.out.println("All "+n+" AR airport coordinates, elevation, bearing and projection checks passed.");
    }
}
