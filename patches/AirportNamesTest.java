package tw.skyradar.ar;

import java.io.*;
import java.nio.charset.StandardCharsets;

public final class AirportNamesTest{
    private static int count;
    private static void check(boolean v){if(!v)throw new AssertionError("Airport name check "+(count+1));count++;}
    private static void eq(String got,String expected){if(!got.equals(expected))throw new AssertionError(got+" != "+expected);count++;}
    private static void name(String code,String expected){eq(AirportNames.display(code,""),expected+" "+code);}
    public static void main(String[] args)throws Exception{
        byte[] sample=("DAD\t岘港机场\nQZZ\t測試機場\nBAD\tEnglish only\n").getBytes(StandardCharsets.UTF_8);
        AirportNames.install(new ByteArrayInputStream(sample),new FileInputStream(args[0]));
        check(AirportNames.count()>=350);
        eq(AirportNames.route("DAD","Da Nang","ICN","Seoul"),"峴港 DAD → 首爾仁川 ICN");
        eq(AirportNames.route("TPE","Taipei","NRT","Tokyo"),"桃園 TPE → 東京成田 NRT");
        name("HND","東京羽田");name("KIX","大阪關西");name("TSA","台北松山");
        name("RMQ","台中清泉崗");name("KHH","高雄小港");name("PUS","釜山金海");
        name("GMP","首爾金浦");name("PVG","上海浦東");name("SHA","上海虹橋");
        name("PEK","北京首都");name("PKX","北京大興");name("BKK","曼谷蘇凡納布");
        name("DMK","曼谷廊曼");name("SIN","新加坡樟宜");name("HAN","河內內排");
        name("SGN","胡志明市新山一");name("MNL","馬尼拉尼諾伊艾奎諾");
        name("LHR","倫敦希斯洛");name("JFK","紐約甘迺迪");name("MIA","邁阿密");
        name("ANC","安克拉治");name("SYD","雪梨");name("CDG","巴黎戴高樂");
        name("FRA","法蘭克福");name("DXB","杜拜");
        eq(AirportNames.display(" dad ","Da Nang"),"峴港 DAD");
        eq(AirportNames.display("QZZ","Test"),"測試機場 QZZ");
        eq(AirportNames.display("BAD","Unknown airport"),"Unknown airport BAD");
        eq(AirportNames.display("QQQ",""),"QQQ");
        eq(AirportNames.display("QQQ","QQQ"),"QQQ");
        eq(AirportNames.display("QQQ","Unknown QQQ"),"Unknown QQQ");
        eq(AirportNames.route("","", "ICN","Seoul"),"航線未查到");
        System.out.println("All "+count+" airport localization checks passed.");
    }
}
