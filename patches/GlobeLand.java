package tw.skyradar.ar;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Natural Earth public-domain 1:110m land polygons, rasterized on a 0.25-degree grid. */
final class GlobeLand{
    final int w,h;final byte[] land;
    private GlobeLand(int w,int h){this.w=w;this.h=h;land=new byte[w*h];}
    static GlobeLand read(InputStream input)throws IOException{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(input,StandardCharsets.US_ASCII))){
            String header=in.readLine();if(!"1440 720".equals(header))throw new IOException("Invalid land grid");
            GlobeLand result=new GlobeLand(1440,720);int count=0;
            for(int y=0;y<result.h;y++){
                String row=in.readLine();if(row==null)throw new IOException("Truncated land grid");
                if(row.isEmpty())continue;
                int prev=0;
                for(String run:row.split(",")){
                    String[] p=run.split(":");if(p.length!=2)throw new IOException("Invalid land run");
                    int x=Integer.parseInt(p[0]),n=Integer.parseInt(p[1]);
                    if(x<prev||n<=0||x+n>result.w)throw new IOException("Invalid land bounds");
                    java.util.Arrays.fill(result.land,y*result.w+x,y*result.w+x+n,(byte)1);prev=x+n;count+=n;
                }
            }
            if(in.readLine()!=null||count<result.land.length*.2||count>result.land.length*.4)throw new IOException("Invalid global land coverage");
            return result;
        }catch(NumberFormatException e){throw new IOException("Invalid land data",e);}
    }
    boolean isLand(double lon,double lat){
        if(!Double.isFinite(lon)||!Double.isFinite(lat))return false;
        int x=(int)((GlobeMath.wrap(lon)+180)*w/360);
        int y=(int)((GlobeMath.clamp(lat,-90,90)+90)*h/180);
        return land[Math.max(0,Math.min(h-1,y))*w+Math.max(0,Math.min(w-1,x))]!=0;
    }
}