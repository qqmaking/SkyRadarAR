package tw.skyradar.ar;
public final class AircraftIconTest {
    static int count;
    static void check(String type,String name,AircraftIconType expected){
        AircraftIconType got=AircraftIconType.resolve(type,name);
        if(got!=expected)throw new AssertionError(type+" / "+name+": "+got+" != "+expected);
        count++;
    }
    public static void main(String[] args){
        check("B748","747 867F",AircraftIconType.B748);
        check("","747 867F",AircraftIconType.B748);
        check("B744","Boeing 747-400",AircraftIconType.B747);
        check("A388","",AircraftIconType.A380);
        check("A346","",AircraftIconType.A340);
        check("A359","",AircraftIconType.A350);
        check("A35K","",AircraftIconType.A350);
        check("B789","",AircraftIconType.B787);
        check("B77W","",AircraftIconType.B777);
        check("B77F","",AircraftIconType.B777);
        check("A339","",AircraftIconType.A330);
        check("B763","",AircraftIconType.B767);
        check("B752","",AircraftIconType.B757);
        check("A21N","",AircraftIconType.A320);
        check("B38M","",AircraftIconType.B737);
        check("B738","",AircraftIconType.B737);
        check("BCS3","",AircraftIconType.A220);
        check("MD11","",AircraftIconType.DC10);
        check("MD83","",AircraftIconType.MD80);
        check("E190","",AircraftIconType.EJET);
        check("E295","",AircraftIconType.EJET);
        check("CRJ9","",AircraftIconType.CRJ);
        check("AT76","",AircraftIconType.ATR);
        check("DH8D","",AircraftIconType.DASH8);
        check("DA42","",AircraftIconType.LIGHT_TWIN);
        check("C172","",AircraftIconType.LIGHT_SINGLE);
        check("H145","",AircraftIconType.HELI);
        check("","Boeing 737-800",AircraftIconType.B737);
        check("","Airbus A380-800",AircraftIconType.A380);
        check("","Unknown",AircraftIconType.GENERIC);
        check(null,null,AircraftIconType.GENERIC);
        check("B748","Airbus A320",AircraftIconType.B748);
        System.out.println("All "+count+" aircraft icon selection checks passed.");
    }
}
