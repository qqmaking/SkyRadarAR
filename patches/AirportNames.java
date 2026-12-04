package tw.skyradar.ar;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Offline IATA-to-Traditional-Chinese airport names. */
final class AirportNames {
    private static volatile Map<String,String> names=Collections.emptyMap();
    private static String code(String value){return value==null?"":value.trim().toUpperCase(Locale.ROOT);}
    private static void read(Map<String,String> result,InputStream in)throws IOException{
        if(in==null)return;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
            String line;while((line=reader.readLine())!=null){
                if(line.startsWith("#")||line.trim().isEmpty())continue;
                String[] cols=line.split("\t",2);
                if(cols.length!=2)continue;
                String key=code(cols[0]),label=cols[1].trim();
                if(key.matches("[A-Z]{3}")&&containsHan(label)&&label.length()<=64)result.put(key,label);
            }
        }
    }
    static synchronized void install(InputStream additional,InputStream curated)throws IOException{
        HashMap<String,String> result=new HashMap<>();
        read(result,additional);read(result,curated);
        names=Collections.unmodifiableMap(result);
    }
    static boolean containsHan(String value){return value!=null&&value.codePoints().anyMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN);}
    static int count(){return names.size();}
    static String display(String iata,String original){
        String k=code(iata);
        if(k.isEmpty())return original==null||original.trim().isEmpty()?"機場未知":original.trim();
        String chinese=names.get(k);
        if(chinese!=null)return chinese+" "+k;
        String fallback=original==null?"":original.trim();
        // Keep a valid unknown code visible. Never invent a translation or duplicate the code.
        if(fallback.isEmpty()||fallback.equalsIgnoreCase(k))return k;
        if(fallback.toUpperCase(Locale.ROOT).endsWith(" "+k))return fallback;
        return fallback+" "+k;
    }
    static String route(String origin,String from,String destination,String to){
        if(code(origin).isEmpty()||code(destination).isEmpty())return "航線未查到";
        return display(origin,from)+" → "+display(destination,to);
    }
}
