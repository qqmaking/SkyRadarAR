package tw.skyradar.ar;

import android.content.Context;
import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.Toast;
import android.graphics.*;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import java.util.*;
import java.util.concurrent.*;

/** Live local ADS-B globe. The basemap is rendered off the UI thread; all flight selection stays on it. */
final class FlightGlobeView extends View {
    interface Source{
        List<Flights.Aircraft> planes();
        Flights.Aircraft selected();
        Flights.Info info(Flights.Aircraft a);
        Location location();
        void select(Flights.Aircraft a);
        void summary(String s);
    }
    private static final int MINT=0xff66e8c4,WHITE=0xffeff8fb,BLUE=0xff8dbdff,BG=0xff081924;
    private final Source source;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ArrayList<Hit> hits=new ArrayList<>();
    private final Path path=new Path();
    private final float density;
    private volatile boolean disposed=false;
    private boolean rendering=false;
    private GlobeLand land;
    private GlobeMath.Camera wanted,shown;
    private Bitmap image;
    private double lon=120,lat=23,zoom=1;
    private float lastX,lastY,lastSpan,downX,downY;
    private boolean multi,moved;
    private String lastSummary="";
    private GlobeAirports airports=GlobeAirports.empty();
    private boolean airportsLoading=true;
    private int airportMode=1;
    private GlobeAirports.Airport focusedAirport;
    private GlobeMath.Camera airportCamera;
    private int cachedAirportMode=-1;
    private final ArrayList<AirportHit> airportHits=new ArrayList<>();
    private final ArrayList<AirportHit> specialAirportHits=new ArrayList<>();
    private int drawnAirportCount;
    private final ArrayList<RectF> airportLabelBounds=new ArrayList<>();
    private static final int GOLD=0xffffd18a;
    private static final class AirportHit {
        final GlobeAirports.Airport airport;final GlobeMath.Point point;
        AirportHit(GlobeAirports.Airport a,GlobeMath.Point q){airport=a;point=q;}
    }
    private static final class Hit{
        final Flights.Aircraft a;final GlobeMath.Point point;
        Hit(Flights.Aircraft a,GlobeMath.Point point){this.a=a;this.point=point;}
    }
    FlightGlobeView(Context c,Source s){
        super(c);source=s;density=getResources().getDisplayMetrics().density;setClickable(true);
        Location fix=s.location();if(fix!=null){lon=fix.getLongitude();lat=fix.getLatitude();zoom=12;}
        try{land=GlobeLand.read(c.getAssets().open("globe_land_025.txt"));}catch(Exception ignored){}
        worker.execute(()->{GlobeAirports result;try{result=GlobeAirports.read(c.getAssets().open("globe_airports.tsv"));}catch(Exception e){result=GlobeAirports.empty();}final GlobeAirports catalog=result;main.post(()->{if(!disposed){airports=catalog;airportsLoading=false;airportCamera=null;invalidate();}});});
    }
    private float dp(float n){return n*density;}
    private void cameraChanged(){
        if(disposed||getWidth()<2||getHeight()<2)return;
        wanted=new GlobeMath.Camera(getWidth(),getHeight(),lon,lat,zoom);
        if(!rendering)startRender();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);cameraChanged();}
    private void startRender(){
        if(disposed||wanted==null||rendering)return;
        final GlobeMath.Camera c=wanted;rendering=true;
        worker.execute(()->{
            Bitmap bitmap=null;
            try{bitmap=renderMap(c,land);}catch(Exception|OutOfMemoryError ignored){}
            final Bitmap result=bitmap;
            main.post(()->{
                rendering=false;
                if(disposed){if(result!=null)result.recycle();return;}
                if(result!=null){Bitmap prev=image;image=result;shown=c;if(prev!=null)prev.recycle();}
                if(wanted!=c)startRender();
                invalidate();
            });
        });
    }
    private static int rgb(int r,int g,int b,double shade){
        return 0xff000000|((int)Math.min(255,r*shade)<<16)|((int)Math.min(255,g*shade)<<8)|(int)Math.min(255,b*shade);
    }
    private static Bitmap renderMap(GlobeMath.Camera c,GlobeLand land){
        double scale=Math.min(1,420.0/Math.max(c.w,c.h));
        int w=Math.max(2,(int)Math.round(c.w*scale)),h=Math.max(2,(int)Math.round(c.h*scale));
        int[] pixels=new int[w*h];double[] ll=new double[3];
        for(int j=0;j<h;j++){
            double y=(c.cy-(j+.5)*c.h/h)/c.r;
            for(int i=0;i<w;i++){
                double x=((i+.5)*c.w/w-c.cx)/c.r;
                int k=j*w+i;
                if(!c.inverse(x,y,ll)){pixels[k]=BG;continue;}
                double latitude=ll[0],longitude=ll[1],z=ll[2];
                double shade=.62+.38*Math.max(0,-.32*x+.47*y+.82*z);
                boolean isLand=land!=null&&land.isLand(longitude,latitude);
                int r=isLand?71:22,g=isLand?133:72,b=isLand?108:111;
                if(isLand&&Math.abs(latitude)>70){double t=Math.min(1,(Math.abs(latitude)-70)/15);r+=(int)(103*t);g+=(int)(67*t);b+=(int)(99*t);}
                double pixelDegrees=Math.min(2,60/c.r*c.w/w/Math.max(.15,z));
                double glat=Math.abs(latitude-30*Math.rint(latitude/30)),glon=Math.abs(longitude-30*Math.rint(longitude/30));
                if((glat<pixelDegrees*.55||glon<pixelDegrees*.55)&&z>.12){r+=16;g+=18;b+=18;}
                pixels[k]=rgb(r,g,b,shade);
            }
        }
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);out.setPixels(pixels,0,w,0,0,w,h);return out;
    }
    void global(){zoom=1;Location loc=source.location();if(loc!=null){lon=loc.getLongitude();lat=loc.getLatitude();}cameraChanged();}
    void focusUser(){Location loc=source.location();if(loc!=null){lon=loc.getLongitude();lat=loc.getLatitude();zoom=25;cameraChanged();}}
    void focusFlight(){Flights.Aircraft a=source.selected();if(a!=null){lon=a.lon;lat=a.lat;zoom=25;cameraChanged();}}
    void zoomBy(double factor){zoom=GlobeMath.clamp(zoom*factor,1,60);cameraChanged();}
    private static boolean fresh(Flights.Aircraft a,long now){return a!=null&&DestinationGuide.validCoordinate(a.lat,a.lon)&&Double.isFinite(a.alt)&&now-a.received+a.seen*1000<=45000;}
    private static double age(Flights.Aircraft a,long now){return Math.min(20,Math.max(0,(now-a.received)/1000.0+a.seen));}
    private static double[] coords(Flights.Aircraft a,long now){
        double dt=age(a,now);if(!RouteOverlay.validTrack(a.gs,a.track,a.trackKnown))return new double[]{a.lat,a.lon};
        return Geo.advance(a.lat,a.lon,a.track,a.gs*.514444*dt);
    }
    private static boolean same(Flights.Aircraft a,Flights.Aircraft b){return a!=null&&b!=null&&a.hex.equals(b.hex)&&a.call.equals(b.call);}
    private void text(Canvas c,String s,float x,float baseline,int color,int size,boolean center){
        p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(size));
        float width=p.measureText(s),max=getWidth()-dp(12);
        while(width>max&&s.length()>3){s=s.substring(0,s.length()-2)+"…";width=p.measureText(s);}
        x=Math.max(dp(5),Math.min(getWidth()-width-dp(5),center?x-width/2:x));
        baseline=Math.max(dp(size+5),Math.min(getHeight()-dp(5),baseline));
        p.setColor(0xe0081924);c.drawRoundRect(x-dp(3),baseline-dp(size+2),x+width+dp(3),baseline+dp(3),dp(4),dp(4),p);
        p.setColor(color);c.drawText(s,x,baseline,p);
    }
    private boolean onScreen(GlobeMath.Point q){return q!=null&&q.visible&&q.x>=-dp(15)&&q.x<=getWidth()+dp(15)&&q.y>=-dp(15)&&q.y<=getHeight()+dp(15);}
    private void route(Canvas canvas,GlobeMath.Camera c,double la,double lo,double alt,double bearing,double distance,int color,boolean destination){
        if(!Double.isFinite(bearing)||!Double.isFinite(distance)||distance<1)return;
        path.rewind();boolean started=false;int steps=destination?96:20;
        for(int i=0;i<=steps;i++){
            double[] ll=Geo.advance(la,lo,bearing,distance*i/steps);
            GlobeMath.Point q=c.project(ll[0],ll[1],destination?alt*(1-i/(double)steps):alt);
            if(q==null||!q.visible){started=false;continue;}
            if(!started){path.moveTo((float)q.x,(float)q.y);started=true;}else path.lineTo((float)q.x,(float)q.y);
        }
        p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(dp(1.5f));
        p.setPathEffect(new DashPathEffect(new float[]{dp(7),dp(5)},0));
        canvas.drawPath(path,p);p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);canvas.drawColor(BG);hits.clear();
        GlobeMath.Camera c=shown;
        if(image==null||c==null){text(canvas,"地球載入中…",getWidth()*.5f,getHeight()*.5f,MINT,14,true);if(!disposed)postInvalidateDelayed(300);return;}
        p.setStyle(Paint.Style.FILL);canvas.drawBitmap(image,null,new RectF(0,0,c.w,c.h),p);
        long now=System.currentTimeMillis();List<Flights.Aircraft> planes=source.planes();Flights.Aircraft chosen=source.selected();
        drawAirports(canvas,c,chosen);
        Location fix=source.location();
        if(fix!=null){GlobeMath.Point q=c.project(fix.getLatitude(),fix.getLongitude(),0);if(onScreen(q)){p.setColor(0xffffba75);canvas.drawCircle((float)q.x,(float)q.y,dp(4),p);text(canvas,"我的位置",(float)q.x,(float)q.y-dp(9),0xffffba75,11,true);}}
        if(fresh(chosen,now)){
            double[] ll=coords(chosen,now);double altitude=chosen.alt+chosen.vr*.00508*age(chosen,now);
            Flights.Info d=source.info(chosen);
            if(d!=null&&d.validRoute()&&DestinationGuide.validCoordinate(d.destLat,d.destLon)){
                GlobeAirports.Airport destination=airports.get(d.destination);
                double destLat=destination==null?d.destLat:destination.lat,destLon=destination==null?d.destLon:destination.lon;
                route(canvas,c,ll[0],ll[1],altitude,DestinationGuide.bearing(ll[0],ll[1],destLat,destLon),DestinationGuide.distance(ll[0],ll[1],destLat,destLon),BLUE,true);
                if(airportMode!=0&&destination==null){
                    GlobeMath.Point q=c.project(destLat,destLon,0);
                    if(onScreen(q)){
                        drawAirportSymbol(canvas,(float)q.x,(float)q.y,BLUE);drawnAirportCount++;
                        drawAirportName(canvas,AirportNames.display(d.destination,d.to),(float)q.x,(float)q.y,BLUE);
                    }
                }
            }
            if(RouteOverlay.validTrack(chosen.gs,chosen.track,chosen.trackKnown))route(canvas,c,ll[0],ll[1],altitude,chosen.track,chosen.gs*.514444*300,MINT,false);
        }
        int freshCount=0;for(Flights.Aircraft a:planes)if(fresh(a,now)){
            freshCount++;if(!same(a,chosen))drawPlane(canvas,c,a,now,false);
        }
        if(fresh(chosen,now))drawPlane(canvas,c,chosen,now,true);
        String status="附近 ADS-B "+freshCount+" 架 · 畫面內 "+hits.size()+" 架 · 縮放 "+String.format(Locale.ROOT,"%.1f",zoom)+"×";
        if(airportMode!=0)status+="\n機場 "+(airportsLoading?"載入中":airports.all.isEmpty()?"資料讀取失敗":drawnAirportCount+" 個顯示 / "+airports.all.size()+" 個收錄");
        if(land==null)status+=" · 地理輪廓讀取失敗";
        if(chosen!=null){Flights.Info d=source.info(chosen);status+="\n"+chosen.label()+" · "+RouteOverlay.typeLabel(d==null?chosen.type:d.type,d==null?"":d.name)+" · "+Math.round(chosen.alt)+" m"+(d==null?"": "\n"+d.route());}
        if(!status.equals(lastSummary)){lastSummary=status;source.summary(status);}
        if(!disposed)postInvalidateDelayed(250);
    }
    String cycleAirports(){
        airportMode=airportMode==1?2:airportMode==2?0:1;
        if(airportMode==0)focusedAirport=null;
        airportCamera=null;invalidate();
        return airportMode==1?"機場：自動":airportMode==2?"機場：全部":"機場：關閉";
    }
    void chooseAirport(){
        if(airportsLoading){Toast.makeText(getContext(),"機場資料載入中",Toast.LENGTH_SHORT).show();return;}
        if(airports.all.isEmpty()){Toast.makeText(getContext(),"機場資料無法讀取",Toast.LENGTH_SHORT).show();return;}
        EditText input=new EditText(getContext());input.setSingleLine(true);input.setHint("中文名稱、IATA 或 ICAO，例如 TPE");
        new AlertDialog.Builder(getContext()).setTitle("搜尋機場").setView(input).setNegativeButton("取消",null).setPositiveButton("搜尋",(d,w)->{
            List<GlobeAirports.Airport> matches=airports.search(input.getText().toString(),40);
            if(matches.isEmpty()){Toast.makeText(getContext(),"沒有符合的機場",Toast.LENGTH_SHORT).show();return;}
            String[] labels=new String[matches.size()];
            for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).display()+" · "+matches.get(i).country;
            new AlertDialog.Builder(getContext()).setTitle("選擇機場").setItems(labels,(di,n)->focusAirport(matches.get(n))).setNegativeButton("取消",null).show();
        }).show();
    }
    private void focusAirport(GlobeAirports.Airport a){
        focusedAirport=a;lon=a.lon;lat=a.lat;zoom=25;airportCamera=null;cameraChanged();
    }
    private void airportInfo(GlobeAirports.Airport a){
        String msg=a.name+"\n"+a.size()+" · "+a.country+"\nIATA："+(a.iata.isEmpty()?"無":a.iata)+"\nICAO："+(a.icao.isEmpty()?"未收錄":a.icao)
            +String.format(Locale.ROOT,"\n緯度 %.5f° · 經度 %.5f°",a.lat,a.lon)
            +"\n定期航班："+(a.scheduled?"資料庫標示有":"未標示有")+"\n來源：OurAirports 離線資料，不代表即時營運狀態。";
        new AlertDialog.Builder(getContext()).setTitle(a.display()).setMessage(msg).setNeutralButton("定位機場",(d,w)->focusAirport(a)).setPositiveButton("關閉",null).show();
    }
    private void prepareAirportMarkers(GlobeMath.Camera c){
        if(airportCamera==c&&cachedAirportMode==airportMode)return;
        airportCamera=c;cachedAirportMode=airportMode;airportHits.clear();
        if(airportMode==0)return;
        double actualZoom=c.r/Math.max(1,Math.min(c.w,c.h)*.445);
        float cell=dp(actualZoom<4?16:actualZoom<12?13:10);
        Set<Long> occupied=new HashSet<>();
        if(focusedAirport!=null){
            GlobeMath.Point q=c.project(focusedAirport.lat,focusedAirport.lon,0);
            if(onScreen(q)){airportHits.add(new AirportHit(focusedAirport,q));occupied.add(cellKey(q,cell));}
        }
        for(GlobeAirports.Airport a:airports.all){
            if(a==focusedAirport||!GlobeAirports.eligible(a,actualZoom,airportMode))continue;
            GlobeMath.Point q=c.project(a.lat,a.lon,0);
            if(!onScreen(q)||q.z<.035||q.x<dp(5)||q.y<dp(5)||q.x>c.w-dp(5)||q.y>c.h-dp(5))continue;
            if(!occupied.add(cellKey(q,cell)))continue;
            airportHits.add(new AirportHit(a,q));if(airportHits.size()>=1200)break;
        }
    }
    private long cellKey(GlobeMath.Point q,float cell){return (((long)Math.floor(q.x/cell))<<32)^(0xffffffffL&((long)Math.floor(q.y/cell)));}
    /** One small filled square per airport; labels are separate and collision-aware. */
    private void drawAirportSymbol(Canvas c,float x,float y,int color){
        float half=dp(2.5f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRect(x-half,y-half,x+half,y+half,p);
    }
    private void drawAirports(Canvas c,GlobeMath.Camera camera,Flights.Aircraft selected){
        prepareAirportMarkers(camera);specialAirportHits.clear();airportLabelBounds.clear();drawnAirportCount=0;
        if(airportMode==0)return;
        Flights.Info info=selected==null?null:source.info(selected);
        GlobeAirports.Airport origin=info==null?null:airports.get(info.origin);
        GlobeAirports.Airport dest=info==null?null:airports.get(info.destination);
        for(AirportHit h:airportHits){
            GlobeAirports.Airport a=h.airport;GlobeMath.Point q=h.point;
            if(a==origin||a==dest||a==focusedAirport)continue;
            drawAirportSymbol(c,(float)q.x,(float)q.y,GOLD);drawnAirportCount++;
        }
        if(origin!=null)drawSpecialAirport(c,camera,origin,GOLD);
        if(dest!=null&&dest!=origin)drawSpecialAirport(c,camera,dest,BLUE);
        if(focusedAirport!=null&&focusedAirport!=origin&&focusedAirport!=dest)drawSpecialAirport(c,camera,focusedAirport,GOLD);
        // Prefer special airports, then major airports, with bounded non-overlapping names.
        for(AirportHit h:specialAirportHits)
            drawAirportName(c,h.airport.display(),(float)h.point.x,(float)h.point.y,h.airport==dest?BLUE:GOLD);
        double actualZoom=camera.r/Math.max(1,Math.min(camera.w,camera.h)*.445);
        int limit=actualZoom<3?32:actualZoom<8?55:100;
        for(AirportHit h:airportHits){
            if(airportLabelBounds.size()>=limit)break;
            GlobeAirports.Airport a=h.airport;
            if(a==origin||a==dest||a==focusedAirport)continue;
            drawAirportName(c,a.display(),(float)h.point.x,(float)h.point.y,GOLD);
        }
    }
    private boolean drawAirportName(Canvas c,String name,float x,float y,int color){
        p.setStyle(Paint.Style.FILL);p.setTextSize(dp(10));p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
        String s=name;
        float max=getWidth()*.48f;
        if(p.measureText(s)>max){
            int last=s.lastIndexOf(' ');String suffix=last>0?s.substring(last):"";
            String stem=last>0?s.substring(0,last):s;
            while(stem.length()>1&&p.measureText(stem+"…"+suffix)>max)
                stem=stem.substring(0,stem.offsetByCodePoints(stem.length(),-1));
            s=stem+"…"+suffix;
        }
        float w=p.measureText(s),gap=dp(5),h=dp(14),pad=dp(2);
        float[][] candidates={{x+gap,y-dp(4)},{x-gap-w,y-dp(4)},{x+gap,y+dp(12)},{x-gap-w,y+dp(12)}};
        for(float[] a:candidates){
            float tx=a[0],base=a[1];
            RectF bounds=new RectF(tx-pad,base-h+dp(3),tx+w+pad,base+dp(3));
            if(bounds.left<0||bounds.top<0||bounds.right>getWidth()||bounds.bottom>getHeight())continue;
            boolean overlaps=false;
            for(RectF old:airportLabelBounds)if(RectF.intersects(bounds,old)){overlaps=true;break;}
            if(overlaps)continue;
            airportLabelBounds.add(bounds);
            p.setColor(0xb9081924);c.drawRoundRect(bounds,dp(2),dp(2),p);
            p.setColor(color);c.drawText(s,tx,base,p);
            return true;
        }
        return false;
    }
    private void drawSpecialAirport(Canvas c,GlobeMath.Camera camera,GlobeAirports.Airport a,int color){
        GlobeMath.Point q=camera.project(a.lat,a.lon,0);if(!onScreen(q))return;
        drawAirportSymbol(c,(float)q.x,(float)q.y,color);drawnAirportCount++;
        specialAirportHits.add(new AirportHit(a,q));
    }
    private void drawPlane(Canvas canvas,GlobeMath.Camera c,Flights.Aircraft a,long now,boolean selected){
        double[] ll=coords(a,now);double altitude=a.alt+a.vr*.00508*age(a,now);
        GlobeMath.Point q=c.project(ll[0],ll[1],altitude);if(!onScreen(q))return;
        Flights.Info d=source.info(a);String type=d!=null&&!d.type.isEmpty()?d.type:a.type,desc=d==null?"":d.name;
        float angle=GlobeMath.heading(c,ll[0],ll[1],altitude,a.trackKnown?a.track:Double.NaN);
        int color=selected?MINT:WHITE;
        AircraftIcons.draw(canvas,(float)q.x,(float)q.y,dp(selected?28:18),AircraftIconType.resolve(type,desc),color,angle);
        hits.add(new Hit(a,q));
        if(selected){text(canvas,a.label(),(float)q.x,(float)q.y-dp(20),color,12,true);text(canvas,RouteOverlay.typeLabel(type,desc),(float)q.x,(float)q.y+dp(27),color,11,true);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(disposed)return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:lastX=downX=e.getX();lastY=downY=e.getY();multi=moved=false;lastSpan=0;return true;
            case MotionEvent.ACTION_POINTER_DOWN:multi=moved=true;lastSpan=span(e);return true;
            case MotionEvent.ACTION_MOVE:
                if(e.getPointerCount()>1){float s=span(e);if(lastSpan>1&&s>1)zoomBy(s/lastSpan);lastSpan=s;multi=moved=true;return true;}
                float x=e.getX(),y=e.getY();if(!multi){if(Math.hypot(x-downX,y-downY)>dp(6))moved=true;if(moved){
                    double r=Math.max(1,Math.min(getWidth(),getHeight())*.445*zoom);
                    lon=GlobeMath.wrap(lon-(x-lastX)/r/GlobeMath.RAD/Math.max(.25,Math.cos(lat*GlobeMath.RAD)));
                    lat=GlobeMath.clamp(lat+(y-lastY)/r/GlobeMath.RAD,-89.9,89.9);cameraChanged();
                }}lastX=x;lastY=y;return true;
            case MotionEvent.ACTION_POINTER_UP:lastSpan=0;return true;
            case MotionEvent.ACTION_UP:if(!moved&&!multi){Hit best=null;double min=dp(32);for(Hit h:hits){double d=Math.hypot(h.point.x-e.getX(),h.point.y-e.getY());if(d<min){best=h;min=d;}}if(best!=null){source.select(best.a);invalidate();}else if(airportMode!=0){AirportHit airport=null;double nearest=dp(18);for(List<AirportHit> group:Arrays.asList(specialAirportHits,airportHits))for(AirportHit h:group){double d=Math.hypot(h.point.x-e.getX(),h.point.y-e.getY());if(d<nearest){airport=h;nearest=d;}}if(airport!=null)airportInfo(airport.airport);}performClick();}return true;
            case MotionEvent.ACTION_CANCEL:multi=moved=false;return true;
            default:return true;
        }
    }
    private float span(MotionEvent e){return e.getPointerCount()<2?0:(float)Math.hypot(e.getX(1)-e.getX(0),e.getY(1)-e.getY(0));}
    @Override public boolean performClick(){super.performClick();return true;}
    void dispose(){if(disposed)return;disposed=true;worker.shutdownNow();if(image!=null){image.recycle();image=null;}}
    @Override protected void onDetachedFromWindow(){dispose();super.onDetachedFromWindow();}
}