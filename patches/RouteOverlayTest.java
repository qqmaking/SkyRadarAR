package tw.skyradar.ar;
public final class RouteOverlayTest{
    static int count;
    static void check(boolean v){if(!v)throw new AssertionError("RouteOverlay test "+(count+1));count++;}
    static void type(String code,String desc,String expected){check(RouteOverlay.typeLabel(code,desc).equals(expected));}
    public static void main(String[] args){
        type("A333","A330 323X","A330-300");
        type("B748","747 867F","B747-8");
        type("A359","","A350-900");type("B77W","","B777-300ER");
        type("B738","","B737-800");type("A21N","","A321neo");
        type("A388","","A380-800");type("B38M","","B737 MAX 8");
        type("B789","","B787-9");type("AT76","","ATR 72-600");
        type("C172","","C172");type("","Airbus A330","A330");
        type("","Unknown","機型未知");type(null,null,"機型未知");
        check(RouteOverlay.validTrack(450,0,true));
        check(!RouteOverlay.validTrack(450,0,false));
        check(!RouteOverlay.validTrack(0,90,true));
        check(!RouteOverlay.validTrack(450,Double.NaN,true));
        check(!RouteOverlay.validTrack(450,360,true));
        Geo.Target[] east=RouteOverlay.forecast(24,120,0,24,120,10000,450,90,0,0,5);
        check(east.length==11);
        check(Math.abs(east[0].east)<1e-5&&Math.abs(east[0].north)<1e-5);
        check(east[10].east>68000);
        check(Math.abs(east[10].north)<500);
        Geo.Target[] west=RouteOverlay.forecast(24,120,0,24,120,10000,450,270,0,0,5);
        check(west[10].east< -68000);
        check(RouteOverlay.forecast(24,120,0,24,120,10000,450,90,0,0,0).length==0);
        check(RouteOverlay.forecast(24,120,0,24,120,10000,0,90,0,0,5).length==0);
        float[] out=new float[4];
        check(RouteOverlay.clip(-10,50,110,50,0,0,100,100,out));
        check(out[0]==0&&out[2]==100&&out[1]==50&&out[3]==50);
        check(RouteOverlay.clip(110,50,-10,50,0,0,100,100,out));
        check(out[0]==100&&out[2]==0);
        check(!RouteOverlay.clip(-10,-10,-5,-5,0,0,100,100,out));
        check(!RouteOverlay.clip(Double.NaN,0,50,50,0,0,100,100,out));
        check(RouteOverlay.clip(10,10,90,90,0,0,100,100,out));
        check(out[0]==10&&out[1]==10&&out[2]==90&&out[3]==90);
        System.out.println("All "+count+" type-label and projected route checks passed.");
    }
}
