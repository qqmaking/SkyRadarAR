package tw.skyradar.ar;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class GlobeAirports {
    static final class Airport {
        final int rank;final boolean scheduled;
        final String iata,icao,ident,country,name;
        final double lat,lon,elevationM;
        Airport(int r,boolean s,String i,String c,String id,double la,double lo,String country,String n,double altitude){
            rank=r;scheduled=s;iata=i;icao=c;ident=id;lat=la;lon=lo;this.country=country;name=n;elevationM=altitude;
        }
        String code(){return !iata.isEmpty()?iata:!icao.isEmpty()?icao:ident;}
        String label(){return iata.isEmpty()?code():AirportNames.display(iata,"");}
        String display(){return iata.isEmpty()?name+" "+code():AirportNames.display(iata,name);}
        String size(){return rank==3?"大型機場":rank==2?"中型機場":"小型機場";}
    }
    final List<Airport> all;
    final Map<String,Airport> byCode;
    private GlobeAirports(List<Airport> a){
        all=Collections.unmodifiableList(a);Map<String,Airport> m=new HashMap<>();
        for(Airport x:a){if(!x.iata.isEmpty())m.putIfAbsent(x.iata,x);if(!x.icao.isEmpty())m.putIfAbsent(x.icao,x);m.putIfAbsent(x.ident,x);}
        byCode=Collections.unmodifiableMap(m);
    }
    static GlobeAirports empty(){return new GlobeAirports(Collections.emptyList());}
    static GlobeAirports read(InputStream input)throws IOException{
        List<Airport> rows=new ArrayList<>();Set<String> ids=new HashSet<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            String line;while((line=in.readLine())!=null){
                if(line.isEmpty()||line.startsWith("#"))continue;
                String[] p=line.split("\t",-1);
                if(p.length!=9&&p.length!=10)throw new IOException("Airport row field count");
                int rank=Integer.parseInt(p[0]);double lat=Double.parseDouble(p[5]),lon=Double.parseDouble(p[6]);
                if(rank<1||rank>3||!DestinationGuide.validCoordinate(lat,lon)||p[4].isEmpty()||p[8].isEmpty()||!ids.add(p[4]))throw new IOException("Invalid airport row");
                double elevation=p.length==10&&!p[9].equalsIgnoreCase("nan")?Double.parseDouble(p[9]):Double.NaN;
                if(Double.isFinite(elevation)&&(elevation< -500||elevation>6000))throw new IOException("Airport elevation invalid");
                rows.add(new Airport(rank,"1".equals(p[1]),p[2],p[3],p[4],lat,lon,p[7],p[8],elevation));
            }
        }catch(NumberFormatException e){throw new IOException("Invalid airport coordinates",e);}
        if(rows.size()<6000)throw new IOException("Airport catalog incomplete");
        rows.sort(Comparator.comparingInt((Airport a)->a.rank).reversed().thenComparing(a->!a.scheduled));
        return new GlobeAirports(rows);
    }
    Airport get(String code){return code==null?null:byCode.get(code.trim().toUpperCase(Locale.ROOT));}
    static boolean eligible(Airport a,double zoom,int mode){
        if(mode==0)return false;
        if(mode==2)return true;
        if(zoom<2.5)return a.rank==3&&a.scheduled;
        if(zoom<7)return a.rank==3||a.rank==2&&a.scheduled;
        if(zoom<15)return a.rank>=2||a.scheduled;
        return true;
    }
    List<Airport> search(String query,int limit){
        String q=query==null?"":query.trim().toLowerCase(Locale.ROOT);
        if(q.isEmpty()||limit<1)return Collections.emptyList();
        ArrayList<Airport> out=new ArrayList<>();Airport exact=get(q);if(exact!=null)out.add(exact);
        for(Airport a:all){
            if(out.size()>=limit)break;
            if(a==exact)continue;
            if(a.code().toLowerCase(Locale.ROOT).startsWith(q)||a.icao.toLowerCase(Locale.ROOT).startsWith(q)||a.name.toLowerCase(Locale.ROOT).contains(q)||a.display().toLowerCase(Locale.ROOT).contains(q))out.add(a);
        }
        return out;
    }
}
