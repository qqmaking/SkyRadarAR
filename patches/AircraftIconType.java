package tw.skyradar.ar;

import java.util.Locale;

/** Select a schematic icon by ICAO aircraft type, never by guessed flight identity. */
enum AircraftIconType {
    B748, B747, A380, A340, A350, B787, B777, A330, B767, B757, A320, B737, A220,
    DC10, MD80, EJET, CRJ, ATR, DASH8, LIGHT_TWIN, LIGHT_SINGLE, HELI, GENERIC;
    static AircraftIconType resolve(String code,String description){
        String k=code==null?"":code.trim().toUpperCase(Locale.ROOT);
        // Recognized ICAO designators take precedence over database descriptions.
        if(k.equals("B748"))return B748;
        if(k.startsWith("B74")||k.equals("BLCF"))return B747;
        if(k.equals("A388"))return A380;
        if(k.startsWith("A34"))return A340;
        if(k.startsWith("A35"))return A350;
        if(k.startsWith("B78"))return B787;
        if(k.startsWith("B77"))return B777;
        if(k.startsWith("A33"))return A330;
        if(k.startsWith("B76"))return B767;
        if(k.startsWith("B75"))return B757;
        if(k.matches("A31[89]|A32[01]|A20N|A21N|A19N"))return A320;
        if(k.startsWith("B73")||k.matches("B3[789]M"))return B737;
        if(k.equals("BCS1")||k.equals("BCS3"))return A220;
        if(k.startsWith("DC10")||k.equals("MD11")||k.equals("L101"))return DC10;
        if(k.startsWith("MD8")||k.equals("MD90")||k.equals("B712")||k.equals("DC9"))return MD80;
        if(k.matches("E1[789][05]|E29[05]|E75[LS]|E190|E195"))return EJET;
        if(k.matches("CRJ[1279X]|CRJ[0-9A-Z]+"))return CRJ;
        if(k.startsWith("AT4")||k.startsWith("AT7"))return ATR;
        if(k.startsWith("DH8"))return DASH8;
        if(k.matches("BE[0-9A-Z]{2}|C(310|340|402|404|414|421|425|441)|PA(23|27|30|31|34|44|60)|D(A42|A62)|SF34|JS(31|32|41)|SW[34]|D228|DHC6|DHC7"))return LIGHT_TWIN;
        if(k.matches("C(150|152|162|170|172|175|177|180|182|185|188|206|207|208|210)|PA(18|24|28|32|38|46)|DA(20|40)|SR(20|22)|P28A|P28B|P28R|P32R|PC12|TBM[789]|M20[PT]|PIL6"))return LIGHT_SINGLE;
        if(k.matches("R(22|44|66)|B(06|06T|407|412|429|430|505)|EC(20|25|30|35|45|55)|H(125|130|135|145|155|160|175|225)|A(109|119|139|169|189)|S(61|76|92)|AS(32|50|55|65)|UH1|H60|BK17|MI(8|17|24|26)|KA(27|32)|H47"))return HELI;
        String d=description==null?"":description.toUpperCase(Locale.ROOT);
        if(d.contains("747-8")||d.matches(".*\\b747[ -]?8[0-9A-Z]*\\b.*"))return B748;
        if(d.contains("747"))return B747;
        if(d.contains("A380"))return A380;
        if(d.contains("A340"))return A340;
        if(d.contains("A350"))return A350;
        if(d.contains("787"))return B787;
        if(d.contains("777"))return B777;
        if(d.contains("A330"))return A330;
        if(d.contains("767"))return B767;
        if(d.contains("757"))return B757;
        if(d.matches(".*\\bA(318|319|320|321)\\b.*"))return A320;
        if(d.contains("737"))return B737;
        if(d.contains("A220")||d.contains("CS100")||d.contains("CS300"))return A220;
        if(d.contains("MD-11")||d.contains("MD11")||d.contains("DC-10"))return DC10;
        if(d.contains("MD-80")||d.contains("MD-90")||d.contains("DC-9"))return MD80;
        if(d.contains("EMBRAER")&&d.matches(".*\\b(E?17[05]|E?19[05]|E?29[05])\\b.*"))return EJET;
        if(d.contains("CRJ"))return CRJ;
        if(d.contains("ATR 42")||d.contains("ATR 72")||d.contains("ATR-42")||d.contains("ATR-72"))return ATR;
        if(d.contains("DASH 8")||d.contains("DASH-8")||d.contains("Q400")||d.contains("DHC-8"))return DASH8;
        if(d.contains("HELICOPTER"))return HELI;
        return GENERIC;
    }
}
