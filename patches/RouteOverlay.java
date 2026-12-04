package tw.skyradar.ar;

import java.util.Locale;

/** Pure display-name and route-projection helpers; no Android dependencies. */
final class RouteOverlay {
    static String typeLabel(String code,String description){
        String k=code==null?"":code.trim().toUpperCase(Locale.ROOT);
        switch(k){
            case "B748":return "B747-8";
            case "B744":return "B747-400";
            case "B742":return "B747-200";
            case "B743":return "B747-300";
            case "B741":return "B747-100";
            case "A388":return "A380-800";
            case "A332":return "A330-200";
            case "A333":return "A330-300";
            case "A338":return "A330-800neo";
            case "A339":return "A330-900neo";
            case "A342":return "A340-200";
            case "A343":return "A340-300";
            case "A345":return "A340-500";
            case "A346":return "A340-600";
            case "A359":return "A350-900";
            case "A35K":return "A350-1000";
            case "B788":return "B787-8";
            case "B789":return "B787-9";
            case "B78X":return "B787-10";
            case "B772":return "B777-200";
            case "B77L":return "B777-200LR";
            case "B773":return "B777-300";
            case "B77W":return "B777-300ER";
            case "B77F":return "B777F";
            case "B763":return "B767-300";
            case "B762":return "B767-200";
            case "B764":return "B767-400ER";
            case "B752":return "B757-200";
            case "B753":return "B757-300";
            case "A318":case "A319":case "A320":case "A321":return k;
            case "A19N":return "A319neo";
            case "A20N":return "A320neo";
            case "A21N":return "A321neo";
            case "B733":return "B737-300";
            case "B734":return "B737-400";
            case "B735":return "B737-500";
            case "B736":return "B737-600";
            case "B737":return "B737-700";
            case "B738":return "B737-800";
            case "B739":return "B737-900";
            case "B37M":return "B737 MAX 7";
            case "B38M":return "B737 MAX 8";
            case "B39M":return "B737 MAX 9";
            case "B3XM":return "B737 MAX 10";
            case "BCS1":return "A220-100";
            case "BCS3":return "A220-300";
            case "AT46":return "ATR 42-600";
            case "AT76":return "ATR 72-600";
            case "DH8D":return "Dash 8 Q400";
        }
        if(!k.isEmpty()&&k.matches("[A-Z0-9]{2,6}"))return k;
        AircraftIconType type=AircraftIconType.resolve("",description);
        switch(type){
            case B748:return "B747-8";
            case B747:return "B747";
            case A380:return "A380";
            case A350:return "A350";
            case B787:return "B787";
            case B777:return "B777";
            case A330:return "A330";
            case A340:return "A340";
            case B767:return "B767";
            case B757:return "B757";
            case A320:return "A320 系列";
            case B737:return "B737";
            case A220:return "A220";
            case ATR:return "ATR";
            case DASH8:return "Dash 8";
            default:return "機型未知";
        }
    }

    static boolean validTrack(double speed,double course,boolean known){
        return known&&Double.isFinite(speed)&&speed>=10&&speed<=1500&&Double.isFinite(course)&&course>=0&&course<360;
    }
    /** Current position uses the same 20-second maximum age extrapolation as aircraft marker. */
    static Geo.Target[] forecast(double lat0,double lon0,double alt0,double lat,double lon,double alt,
                                 double speed,double course,double verticalRate,double age,int minutes){
        if(!validTrack(speed,course,true)||minutes<=0)return new Geo.Target[0];
        age=Math.min(20,Math.max(0,age));
        minutes=Math.min(30,minutes);
        int count=Math.max(6,Math.min(24,minutes*2));
        Geo.Target[] points=new Geo.Target[count+1];
        double altitude=alt+(Double.isFinite(verticalRate)?verticalRate*.00508*age:0);
        for(int i=0;i<=count;i++){
            double seconds=age+minutes*60.0*i/count;
            double[] ll=Geo.advance(lat,lon,course,speed*.514444*seconds);
            points[i]=Geo.relative(lat0,lon0,alt0,ll[0],ll[1],altitude);
        }
        return points;
    }

    /** Clip an oriented projected segment to the visible camera area. */
    static boolean clip(double x0,double y0,double x1,double y1,double l,double t,double r,double b,float[] out){
        if(!Double.isFinite(x0)||!Double.isFinite(y0)||!Double.isFinite(x1)||!Double.isFinite(y1)||r<=l||b<=t)return false;
        double dx=x1-x0,dy=y1-y0,lo=0,hi=1;
        if(Math.abs(dx)<1e-12){if(x0<l||x0>r)return false;}
        else{double a=(l-x0)/dx,z=(r-x0)/dx;lo=Math.max(lo,Math.min(a,z));hi=Math.min(hi,Math.max(a,z));}
        if(Math.abs(dy)<1e-12){if(y0<t||y0>b)return false;}
        else{double a=(t-y0)/dy,z=(b-y0)/dy;lo=Math.max(lo,Math.min(a,z));hi=Math.min(hi,Math.max(a,z));}
        if(lo>hi)return false;
        out[0]=(float)(x0+lo*dx);out[1]=(float)(y0+lo*dy);
        out[2]=(float)(x0+hi*dx);out[3]=(float)(y0+hi*dy);
        return true;
    }
}
