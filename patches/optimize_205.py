#!/usr/bin/env python3
"""2.0.5: type labels below AR plane icons and dashed ADS-B direction predictions."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def replace(s,old,new):
    if s.count(old)!=1: raise RuntimeError("Patch mismatch: "+old[:160])
    return s.replace(old,new,1)
shutil.copyfile("patches/RouteOverlay.java",java/"RouteOverlay.java")
shutil.copyfile("patches/RouteOverlayTest.java",root/"tests/RouteOverlayTest.java")
p=java/"Flights.java"
s=p.read_text(encoding="utf-8")
s=replace(s,"long received;","long received; boolean trackKnown;")
s=replace(s,'a.track=o.optDouble("track",0);','a.track=o.optDouble("track",0);a.trackKnown=Double.isFinite(o.optDouble("track",Double.NaN))&&!o.isNull("track");')
p.write_text(s,encoding="utf-8")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
# Display the current plane type under its existing icon; keep the existing flight label.
s=replace(s,"        private AircraftIconType markerType(Flights.Aircraft a){","""        private final Paint routePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path routePath=new Path();
        private final float[] clippedSegment=new float[4];
        private final IdentityHashMap<Flights.Aircraft,Geo.Target[]> routeCache=new IdentityHashMap<>();
        private long routeTime=-1;
        private Location routeFix=null;
        private int routeMinutes=-1;
        private Geo.Target[] routeTargets(Flights.Aircraft a,long now,int minutes){
            long bucket=now/1000;
            if(routeTime!=bucket||routeFix!=fix||routeMinutes!=minutes){routeCache.clear();routeTime=bucket;routeFix=fix;routeMinutes=minutes;}
            Geo.Target[] points=routeCache.get(a);
            if(points==null){
                points=RouteOverlay.forecast(fix.getLatitude(),fix.getLongitude(),fix.hasAltitude()?fix.getAltitude():0,a.lat,a.lon,a.alt,a.gs,a.track,a.vr,(now-a.received)/1000.0+a.seen,minutes);
                routeCache.put(a,points);
            }
            return points;
        }
        private void drawPredictedRoute(Canvas c,Flights.Aircraft a,Geo.Projection origin,long now,float w,float top,float bottom,float cx,float cy,int minutes,boolean chosen){
            if(minutes<=0||!RouteOverlay.validTrack(a.gs,a.track,a.trackKnown))return;
            Geo.Target[] points=routeTargets(a,now,minutes);
            routePath.rewind();
            Geo.Projection previous=origin;
            float ex=0,ey=0,prevX=0,prevY=0;boolean continuous=false,visible=false;
            for(int j=1;j<points.length;j++){
                Geo.Projection q=points[j].elevation>=-1?Geo.project(points[j],matrix,declination,fx,fy,cx,cy):null;
                if(q==null)break;
                if(previous!=null&&RouteOverlay.clip(previous.x,previous.y,q.x,q.y,dp(3),top+dp(2),w-dp(3),bottom-dp(2),clippedSegment)){
                    float x0=clippedSegment[0],y0=clippedSegment[1],x1=clippedSegment[2],y1=clippedSegment[3];
                    if(!continuous||Math.hypot(x0-ex,y0-ey)>1)routePath.moveTo(x0,y0);
                    routePath.lineTo(x1,y1);prevX=x0;prevY=y0;ex=x1;ey=y1;continuous=true;visible=true;
                }else continuous=false;
                previous=q;
            }
            if(!visible||Math.hypot(ex-origin.x,ey-origin.y)<dp(9))return;
            routePaint.setStyle(Paint.Style.STROKE);routePaint.setStrokeCap(Paint.Cap.ROUND);
            routePaint.setColor(chosen?MINT:0x99ffffff);
            routePaint.setStrokeWidth(dp(chosen?2:1.3f));
            routePaint.setPathEffect(new DashPathEffect(new float[]{dp(7),dp(5)},0));
            c.save();c.clipRect(0,top,w,bottom);c.drawPath(routePath,routePaint);
            routePaint.setPathEffect(null);
            double angle=Math.atan2(ey-prevY,ex-prevX);
            if(Math.hypot(ex-prevX,ey-prevY)>dp(4)){
                float r=dp(chosen?8:6);
                c.drawLine(ex,ey,ex-r*(float)Math.cos(angle-.48),ey-r*(float)Math.sin(angle-.48),routePaint);
                c.drawLine(ex,ey,ex-r*(float)Math.cos(angle+.48),ey-r*(float)Math.sin(angle+.48),routePaint);
            }
            if(chosen&&Math.hypot(ex-origin.x,ey-origin.y)>dp(65)&&ey>top+dp(20)&&ey<bottom-dp(12)){
                String text=minutes+"分預估";p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(10));float tw=p.measureText(text);
                float tx=Math.max(dp(4),Math.min(w-tw-dp(4),ex+dp(5)));
                label(c,text,tx,ey-dp(5),MINT,10);
            }
            c.restore();
        }
        private final Map<String,String> typeLabelCache=new HashMap<>();
        private void drawAircraftType(Canvas c,Flights.Aircraft a,float x,float y,float w,float top,float bottom,boolean chosen,int color){
            Flights.Info info=infoCache.get(key(a));
            String code=info!=null&&!info.type.isEmpty()?info.type:a.type;
            String desc=info==null?"":info.name;
            String cacheKey=(code==null?"":code)+"|"+desc;
            String text=typeLabelCache.get(cacheKey);
            if(text==null){text=RouteOverlay.typeLabel(code,desc);if(typeLabelCache.size()>=256)typeLabelCache.clear();typeLabelCache.put(cacheKey,text);}
            float baseline=y+dp(chosen?28:24);
            p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(chosen?12:11));float tw=p.measureText(text);
            if(baseline+dp(4)>bottom)return;
            float tx=Math.max(dp(4),Math.min(w-tw-dp(4),x-tw/2));
            RectF bounds=new RectF(tx-dp(3),baseline-dp(12),tx+tw+dp(3),baseline+dp(3));
            labelBounds.add(bounds);p.setStyle(Paint.Style.FILL);p.setColor(0xcf071824);
            c.drawRoundRect(bounds,dp(4),dp(4),p);label(c,text,tx,baseline,color,chosen?12:11);
        }
        private AircraftIconType markerType(Flights.Aircraft a){""")
# Draw all visible predictions before all aircraft markers, so routes are underneath the icons.
s=replace(s,"if(pose&&fix!=null&&fx>0&&fy>0){for(Flights.Aircraft a:planes){","""if(pose&&fix!=null&&fx>0&&fy>0){
                int predictionMinutes=prefs.getInt("prediction",5);
                if(predictionMinutes>0){
                    for(Flights.Aircraft routePlane:planes){
                        Geo.Target rt=relative(routePlane,now);if(rt==null||rt.elevation<-1)continue;
                        Geo.Projection origin=Geo.project(rt,matrix,declination,fx,fy,cx,cy);
                        if(origin==null||origin.x<0||origin.x>w||origin.y<top||origin.y>bottom)continue;
                        boolean routeSelected=selected!=null&&key(routePlane).equals(key(selected));
                        drawPredictedRoute(c,routePlane,origin,now,w,top,bottom,cx,cy,predictionMinutes,routeSelected);
                    }
                }
                for(Flights.Aircraft a:planes){""")
s=replace(s,"AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);p.setStyle(Paint.Style.FILL);","AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);p.setStyle(Paint.Style.FILL);drawAircraftType(c,a,x,y,w,top,bottom,chosen,color);")
# Keep the old wake overlay; avoid drawing duplicate selected predictions.
s=replace(s,'for(int kind=0;kind<2;kind++){if(kind==0&&minutes<=0||kind==1&&!wake)continue;','for(int kind=1;kind<2;kind++){if(!wake)continue;')
s=replace(s,'setTitle("直線預測（非航管計畫）").setSingleChoiceItems(opts,0,','setTitle("AR 虛線預估航跡（非航管計畫）").setSingleChoiceItems(opts,prefs.getInt("prediction",5)==30?3:prefs.getInt("prediction",5)==10?2:prefs.getInt("prediction",5)==0?0:1,')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 6","versionCode 7")
s=replace(s,"versionName '2.0.4'","versionName '2.0.5'")
p.write_text(s)
print("Applied 2.0.5 model labels and default dashed AR direction predictions.")
