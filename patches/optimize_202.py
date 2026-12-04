#!/usr/bin/env python3
"""Apply auditable 2.0.2 improvements to the verified 2.0.1 source archive."""
from pathlib import Path
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def replace(s,old,new):
    if s.count(old)!=1:
        raise RuntimeError("Patch mismatch: "+old[:160])
    return s.replace(old,new,1)
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
if "import android.hardware.Camera;" not in s:
    s=replace(s,"package tw.skyradar.ar;","package tw.skyradar.ar;\n\nimport android.hardware.Camera;")
s=replace(s,"private final Map<String,Flights.Info> infoCache=new HashMap<>();",'''private final Map<String,Flights.Info> infoCache=new LinkedHashMap<>();
    private final Map<String,Long> infoExpires=new HashMap<>();
    private final IdentityHashMap<Flights.Aircraft,Geo.Target> targets=new IdentityHashMap<>();
    private long targetBucket=-1;
    private int fetchFailures=0;''')
s=replace(s,"exploreTick();updateCard();main.postDelayed(this,1000);","if(selected!=null&&relative(selected,now)!=null)requestDetails(selected);exploreTick();updateCard();main.postDelayed(this,1000);")
s=replace(s,"preview.setVisibility(radar?View.INVISIBLE:View.VISIBLE);sky.invalidate();","preview.setVisibility(radar?View.INVISIBLE:View.VISIBLE);if(radar){closeCamera();cameraStatus=\"雷達模式 · 鏡頭暫停\";}else openCamera();sky.invalidate();")
s=replace(s,"if(!active||camera!=null||preview==null||!preview.isAvailable())return;","if(!active||radar||camera!=null||preview==null||!preview.isAvailable())return;")
s=replace(s,"fix=new Location(loc);declination=","fix=new Location(loc);targetBucket=-1;targets.clear();declination=")
s=replace(s,"if(fix!=null&&loc.getAccuracy()>fix.getAccuracy()+30&&loc.getTime()-fix.getTime()<15000)return;","if(fix!=null&&(loc.getTime()<fix.getTime()&&loc.getAccuracy()>=fix.getAccuracy()||loc.getAccuracy()>fix.getAccuracy()+30&&loc.getTime()-fix.getTime()<15000))return;")
s=replace(s,"try{tracks.store(snap.planes,System.currentTimeMillis());}catch(Exception ignored){}main.post","main.post")
s=replace(s,"planes=snap.planes;source=snap.source;updated=System.currentTimeMillis();fetching=false;nextFetch=updated+12000;","planes=snap.planes;targets.clear();targetBucket=-1;source=snap.source;updated=System.currentTimeMillis();fetching=false;fetchFailures=0;nextFetch=updated+((selected!=null&&!radar)?12000:20000);")
s=replace(s,"if(replacement!=null)selected=replacement;else if(!pinned)selected=null;}updateCard();});}catch(Exception e){main.post(()->{if(isDestroyed())return;fetching=false;networkStatus=\"資料源連線失敗 · 30秒後重試\";nextFetch=System.currentTimeMillis()+30000;updateCard();});}});",'''if(replacement!=null)selected=replacement;else if(!pinned)selected=null;}updateCard();});try{tracks.store(snap.planes,System.currentTimeMillis());}catch(Exception ignored){}}catch(Exception e){main.post(()->{if(isDestroyed())return;fetching=false;fetchFailures=Math.min(6,fetchFailures+1);long delay=Math.min(120000L,5000L*(1L<<fetchFailures));if(e instanceof Flights.RetryLater)delay=Math.max(delay,((Flights.RetryLater)e).until-System.currentTimeMillis());nextFetch=System.currentTimeMillis()+delay;networkStatus="資料暫不可用 · "+Math.max(1,(delay+999)/1000)+"秒後重試";updateCard();});}});''')
s=replace(s,"String k=key(a);if(infoCache.containsKey(k)||!infoPending.add(k))return;","String k=key(a);long now=System.currentTimeMillis();if(infoExpires.getOrDefault(k,0L)>now||infoPending.size()>=4||!infoPending.add(k))return;")
s=replace(s,"infoPending.remove(k);infoCache.put(k,i);","infoPending.remove(k);Flights.Info old=infoCache.get(k);if(old!=null&&old.validRoute()&&!i.validRoute())i=old;infoCache.put(k,i);infoExpires.put(k,System.currentTimeMillis()+(i.validRoute()?1200000L:30000L));while(infoCache.size()>256){String first=infoCache.keySet().iterator().next();infoCache.remove(first);infoExpires.remove(first);}")
# Java lambda capture: retain the final variable i and use a separate local reference instead.
s=replace(s,"if(old!=null&&old.validRoute()&&!i.validRoute())i=old;infoCache.put(k,i);infoExpires.put(k,System.currentTimeMillis()+(i.validRoute()?1200000L:30000L));","Flights.Info merged=old!=null&&old.validRoute()&&!i.validRoute()?old:i;infoCache.put(k,merged);infoExpires.put(k,System.currentTimeMillis()+(i.validRoute()?1200000L:30000L));")
s=replace(s,"if(fix==null||now-a.received+a.seen*1000>45000)return null;return a.target(fix.getLatitude(),fix.getLongitude(),fix.hasAltitude()?fix.getAltitude():0,now);","if(fix==null||now-a.received+a.seen*1000>45000)return null;long bucket=now/125;if(bucket!=targetBucket){targetBucket=bucket;targets.clear();}Geo.Target t=targets.get(a);if(t==null){t=a.target(fix.getLatitude(),fix.getLongitude(),fix.hasAltitude()?fix.getAltitude():0,now);targets.put(a,t);}return t;")
s=replace(s,"private final ArrayList<Hit> hits=new ArrayList<>();","private final ArrayList<Hit> hits=new ArrayList<>();private final ArrayList<RectF> labelBounds=new ArrayList<>();")
s=replace(s,"setLayerType(View.LAYER_TYPE_HARDWARE,null);setClickable(true);","setClickable(true);")
s=replace(s,"hits.clear();float w=","hits.clear();labelBounds.clear();float w=")
s=replace(s,"if(bottom<top)bottom=h;Flights.Aircraft nearest=null;double nearestAngle=7;","if(bottom<top)bottom=h;float aimY=Math.max(top+dp(8),Math.min(bottom-dp(8),cy));Flights.Aircraft nearest=null;double nearestAngle=7,nearestDistance=Double.POSITIVE_INFINITY;")
s=replace(s,"line(c,cx-dp(16),cy,cx-dp(5),cy,MINT);line(c,cx+dp(5),cy,cx+dp(16),cy,MINT);line(c,cx,cy-dp(16),cx,cy-dp(5),MINT);line(c,cx,cy+dp(5),cx,cy+dp(16),MINT);","line(c,cx-dp(16),aimY,cx-dp(5),aimY,MINT);line(c,cx+dp(5),aimY,cx+dp(16),aimY,MINT);line(c,cx,aimY-dp(16),cx,aimY-dp(5),MINT);line(c,cx,aimY+dp(5),cx,aimY+dp(16),MINT);")
s=replace(s,"if(q.angle<nearestAngle&&y>=top&&y<=bottom){nearestAngle=q.angle;nearest=a;}","double angle=Math.toDegrees(Math.atan(Math.hypot((x-cx)/fx,(y-aimY)/fy)));if(angle<7&&y>=top&&y<=bottom&&(nearest==null||angle<nearestAngle-.6||Math.abs(angle-nearestAngle)<=.6&&t.distance<nearestDistance)){nearestAngle=angle;nearestDistance=t.distance;nearest=a;}")
s=replace(s,"p.setColor(0xbb071824);c.drawRoundRect(tx-dp(4),ty-dp(13),tx+tw+dp(4),ty+dp(5),dp(5),dp(5),p);label(c,s,tx,ty,color,12);hits.add(new Hit(a,x,y));","RectF bounds=new RectF(tx-dp(4),ty-dp(13),tx+tw+dp(4),ty+dp(5));boolean overlaps=false;for(RectF other:labelBounds)if(RectF.intersects(bounds,other)){overlaps=true;break;}if(chosen||!overlaps&&labelBounds.size()<32){labelBounds.add(bounds);p.setColor(0xbb071824);c.drawRoundRect(bounds,dp(5),dp(5),p);label(c,s,tx,ty,color,12);}hits.add(new Hit(a,x,y));")
s=replace(s,"if(active)postInvalidateOnAnimation();","if(active){if(radar)postInvalidateDelayed(200);else postInvalidateDelayed(16);}")
p.write_text(s,encoding="utf-8")
p=java/"Flights.java"
s=p.read_text(encoding="utf-8")
s=replace(s,"static JSONObject get(String url) throws Exception {","""static final class RetryLater extends IOException {
        final long until;
        RetryLater(long until){super("Provider temporarily unavailable");this.until=until;}
    }
    private static final long[] cooldown={0,0};
    static JSONObject get(String url) throws Exception { return get(url,9000,12000); }
    private static JSONObject get(String url,int connect,int read) throws Exception {""")
s=replace(s,'c.setConnectTimeout(9000);c.setReadTimeout(12000);','c.setConnectTimeout(connect);c.setReadTimeout(read);')
s=replace(s,'"SkyRadarAR/1.0 (Android)"','"SkyRadarAR/2.0.2 (Android)"')
s=replace(s,'if(status!=200)throw new IOException("HTTP "+status);','''if(status==429||status==503){long wait=300000;String retry=c.getHeaderField("Retry-After");if(retry!=null){try{wait=Math.max(1000,Long.parseLong(retry.trim())*1000);}catch(Exception e){try{wait=Math.max(1000,java.time.ZonedDateTime.parse(retry,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-System.currentTimeMillis());}catch(Exception ignored){}}}throw new RetryLater(System.currentTimeMillis()+wait);}if(status!=200)throw new IOException("HTTP "+status);''')
s=replace(s,'''String path=String.format(Locale.US,"%.2f/lon/%.2f/dist/%d",lat,lon,nm);
        JSONObject root;String src;
        try{root=get("https://api.adsb.lol/v2/lat/"+path);src="adsb.lol · ODbL";}
        catch(Exception e){root=get(String.format(Locale.US,"https://api.airplanes.live/v2/point/%.2f/%.2f/%d",lat,lon,nm));src="airplanes.live";}
        JSONArray arr=root.optJSONArray("ac");if(arr==null)throw new IOException("缺少航機資料");''','''String point=String.format(Locale.US,"%.2f/%.2f/%d",lat,lon,nm);
        String[] urls={"https://api.adsb.lol/v2/point/"+point,"https://api.airplanes.live/v2/point/"+point};
        String[] names={"adsb.lol · ODbL","airplanes.live"};
        JSONObject root=null;String src="";
        for(int n=0;n<urls.length;n++){
            long now=System.currentTimeMillis();if(now<cooldown[n])continue;
            try{
                JSONObject reply=get(urls[n],4500,6500);
                if(reply.optJSONArray("ac")==null&&reply.optInt("total",-1)!=0)throw new IOException("Missing aircraft data");
                root=reply;src=names[n];cooldown[n]=0;break;
            }catch(Exception e){cooldown[n]=e instanceof RetryLater?((RetryLater)e).until:now+60000;}
        }
        if(root==null)throw new RetryLater(Math.max(System.currentTimeMillis()+1000,Math.min(cooldown[0],cooldown[1])));
        JSONArray arr=root.optJSONArray("ac");if(arr==null)arr=new JSONArray();''')
s=replace(s,'double alt=o.optDouble("alt_geom",o.optDouble("alt_baro",Double.NaN));','''double alt=o.optDouble("alt_geom",o.optDouble("alt_baro",Double.NaN));
            double stamp=root.optDouble("now",Double.NaN);if(Double.isFinite(stamp)){if(stamp<1e11)stamp*=1000;double lag=(now-stamp)/1000;if(lag>0&&lag<300)seen+=lag;}''')
s=replace(s,'||seen>30||','||!Double.isFinite(seen)||seen<0||seen>30||')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 3","versionCode 4")
s=replace(s,"versionName '2.0.1'","versionName '2.0.2'")
p.write_text(s)
print("Applied SkyRadar AR 2.0.2 performance, reliability and AR patch.")
