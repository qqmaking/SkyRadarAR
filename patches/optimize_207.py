#!/usr/bin/env python3
"""2.0.7: align the nose to the projected forward track and add destination guides."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def replace(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:160])
    return s.replace(old,new,1)
shutil.copyfile("patches/DestinationGuide.java",java/"DestinationGuide.java")
shutil.copyfile("patches/DestinationGuideTest.java",root/"tests/DestinationGuideTest.java")
p=java/"AircraftIcons.java"
s=p.read_text(encoding="utf-8")
s=replace(s,"        Path p=SHAPES.get(kind);if(p==null)p=SHAPES.get(AircraftIconType.GENERIC);",'''        draw(c,x,y,size,kind,color,0);
    }
    static void draw(Canvas c,float x,float y,float size,AircraftIconType kind,int color,float degrees){
        Path p=SHAPES.get(kind);if(p==null)p=SHAPES.get(AircraftIconType.GENERIC);''')
s=replace(s,"c.save();c.translate(x,y);c.scale(size/100f,size/100f);","c.save();c.translate(x,y);if(Float.isFinite(degrees))c.rotate(degrees);c.scale(size/100f,size/100f);")
p.write_text(s,encoding="utf-8")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
anchor="        private final Map<String,String> typeLabelCache=new HashMap<>();"
s=replace(s,anchor,'''        private final Paint destinationPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path destinationPath=new Path();
        private final DashPathEffect destinationDash=new DashPathEffect(new float[]{dp(5),dp(8)},0);
        private final IdentityHashMap<Flights.Aircraft,Geo.Target[]> destinationCache=new IdentityHashMap<>();
        private long destinationBucket=-1;
        private Location destinationFix;
        private Geo.Target[] destinationTargets(Flights.Aircraft a,Flights.Info info,long now){
            long bucket=now/1000;
            if(destinationBucket!=bucket||destinationFix!=fix){destinationBucket=bucket;destinationFix=fix;destinationCache.clear();}
            Geo.Target[] points=destinationCache.get(a);
            if(points==null){
                double age=Math.min(20,Math.max(0,(now-a.received)/1000.0+a.seen));
                double[] ll=Geo.advance(a.lat,a.lon,a.track,Math.max(0,a.gs)*.514444*age);
                points=DestinationGuide.route(fix.getLatitude(),fix.getLongitude(),fix.hasAltitude()?fix.getAltitude():0,ll[0],ll[1],a.alt+a.vr*.00508*age,info.destLat,info.destLon);
                destinationCache.put(a,points);
            }
            return points;
        }
        private boolean hasDestination(Flights.Info info){
            return info!=null&&info.validRoute()&&DestinationGuide.validCoordinate(info.destLat,info.destLon)
                   &&!(info.destLat==0&&info.destLon==0);
        }
        private float markerRotation(Flights.Aircraft a,Geo.Projection origin,long now,float cx,float cy,int minutes){
            if(!RouteOverlay.validTrack(a.gs,a.track,a.trackKnown))return Float.NaN;
            // Match the first forward segment of the same projected forecast used for the dashed line.
            Geo.Target[] points=routeTargets(a,now,minutes>0?minutes:5);
            for(int j=1;j<points.length;j++){
                Geo.Projection q=Geo.project(points[j],matrix,declination,fx,fy,cx,cy);
                if(q==null)break;
                float angle=DestinationGuide.rotation(origin.x,origin.y,q.x,q.y);
                if(Float.isFinite(angle))return angle;
            }
            return Float.NaN;
        }
        private void arrow(Canvas c,float x,float y,float fromX,float fromY,float size,Paint paint){
            if(Math.hypot(x-fromX,y-fromY)<.5)return;
            double angle=Math.atan2(y-fromY,x-fromX);
            c.drawLine(x,y,x-size*(float)Math.cos(angle-.48),y-size*(float)Math.sin(angle-.48),paint);
            c.drawLine(x,y,x-size*(float)Math.cos(angle+.48),y-size*(float)Math.sin(angle+.48),paint);
        }
        private void destinationLabel(Canvas c,String name,float x,float y,float w,float top,float bottom,int color){
            p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(11));
            float tw=p.measureText(name);
            if(tw>w-dp(14)){while(name.length()>2&&p.measureText(name+"…")>w-dp(14))name=name.substring(0,name.length()-1);name+="…";tw=p.measureText(name);}
            float tx=Math.max(dp(5),Math.min(w-tw-dp(5),x-tw*.5f));
            float baseline=Math.max(top+dp(16),Math.min(bottom-dp(5),y-dp(8)));
            p.setStyle(Paint.Style.FILL);p.setColor(0xe00b1c29);
            c.drawRoundRect(tx-dp(3),baseline-dp(13),tx+tw+dp(3),baseline+dp(4),dp(4),dp(4),p);
            label(c,name,tx,baseline,color,11);
        }
        private void drawDestinationRoute(Canvas c,Flights.Aircraft a,Geo.Projection origin,long now,float w,float top,float bottom,float cx,float cy,boolean chosen){
            Flights.Info info=infoCache.get(key(a));if(!hasDestination(info))return;
            Geo.Target[] points=destinationTargets(a,info,now);
            if(points.length<2)return;
            final int color=chosen?0xff88b9fa:0x889ac7ff;
            float left=dp(5),right=w-dp(5),upper=top+dp(6),lower=bottom-dp(6);
            if(right<=left||lower<=upper)return;
            destinationPath.rewind();
            Geo.Projection previous=origin;
            float ex=(float)origin.x,ey=(float)origin.y,fromX=ex,fromY=ey;
            boolean drawn=false,endpointVisible=false,continuous=false;
            // A great-circle guide at present altitude: projection only, not the actual filed route.
            for(int j=1;j<points.length;j++){
                Geo.Projection q=Geo.project(points[j],matrix,declination,fx,fy,cx,cy);
                if(q==null)break;
                if(RouteOverlay.clip(previous.x,previous.y,q.x,q.y,left,upper,right,lower,clippedSegment)){
                    float x0=clippedSegment[0],y0=clippedSegment[1],x1=clippedSegment[2],y1=clippedSegment[3];
                    if(!continuous||Math.hypot(x0-ex,y0-ey)>1)destinationPath.moveTo(x0,y0);
                    destinationPath.lineTo(x1,y1);
                    if(Math.hypot(x1-x0,y1-y0)>.5){fromX=x0;fromY=y0;ex=x1;ey=y1;drawn=true;}
                    continuous=true;
                }else continuous=false;
                if(j==points.length-1)endpointVisible=q.x>=left&&q.x<=right&&q.y>=upper&&q.y<=lower;
                // Once a forward guide leaves the viewport, show a continuation cue there rather than
                // re-entering via the reverse side of the Earth.
                if(drawn&&(q.x<left||q.x>right||q.y<upper||q.y>lower))break;
                previous=q;
            }
            destinationPaint.setColor(color);destinationPaint.setStrokeWidth(dp(chosen?1.9f:1.2f));
            destinationPaint.setStrokeCap(Paint.Cap.ROUND);destinationPaint.setStyle(Paint.Style.STROKE);
            c.save();c.clipRect(0,top,w,bottom);
            if(drawn&&Math.hypot(ex-origin.x,ey-origin.y)>=dp(8)){
                destinationPaint.setPathEffect(destinationDash);c.drawPath(destinationPath,destinationPaint);destinationPaint.setPathEffect(null);
                if(endpointVisible){
                    c.drawCircle(ex,ey,dp(4),destinationPaint);
                }else{
                    arrow(c,ex,ey,fromX,fromY,dp(8),destinationPaint);
                }
                String name="目的地 "+AirportNames.display(info.destination,info.to);
                destinationLabel(c,name+(endpointVisible?"（示意）":""),ex,ey,w,top,bottom,color);
            }else if(chosen){
                // The route may be nearly aligned with the camera ray. Do not invent a screen direction.
                String name="目的地 "+AirportNames.display(info.destination,info.to)+" · 航線重疊／畫面外";
                destinationLabel(c,name,w*.5f,top+dp(30),w,top,bottom,color);
            }
            c.restore();
        }
'''+anchor)
# Integrate both kinds of routes before painting aircraft symbols.
s=replace(s,'''                if(predictionMinutes>0){
                    for(Flights.Aircraft routePlane:planes){''','''                boolean showDestination=prefs.getBoolean("destinationLine",true);
                boolean selectedOnly=prefs.getBoolean("destinationSelectedOnly",true);
                if(showDestination){
                    for(Flights.Aircraft routePlane:planes){
                        boolean routeSelected=selected!=null&&key(routePlane).equals(key(selected));
                        if(selectedOnly&&!routeSelected)continue;
                        Geo.Target rt=relative(routePlane,now);if(rt==null||rt.elevation<-1)continue;
                        Geo.Projection origin=Geo.project(rt,matrix,declination,fx,fy,cx,cy);
                        if(origin==null||origin.x<0||origin.x>w||origin.y<top||origin.y>bottom)continue;
                        drawDestinationRoute(c,routePlane,origin,now,w,top,bottom,cx,cy,routeSelected);
                    }
                }
                if(predictionMinutes>0){
                    for(Flights.Aircraft routePlane:planes){''')
s=replace(s,"AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);","AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color,markerRotation(a,q,now,cx,cy,predictionMinutes));")
# Existing settings already has AI switches; insert destination controls before the search radius.
s=replace(s,'l.addView(text("搜尋範圍（海浬，1 NM = 1.852 km）",14,WHITE,true));','''CheckBox destination=new CheckBox(this);destination.setText("顯示目的地虛線（大圓航線示意）");destination.setChecked(prefs.getBoolean("destinationLine",true));l.addView(destination);CheckBox onlySelected=new CheckBox(this);onlySelected.setText("只顯示選中航班的目的地虛線");onlySelected.setChecked(prefs.getBoolean("destinationSelectedOnly",true));l.addView(onlySelected);l.addView(text("青綠虛線：目前航向預估；淡藍虛線：目的地大圓方向示意，非實際航管計畫。",12,MUTED,false));l.addView(text("搜尋範圍（海浬，1 NM = 1.852 km）",14,WHITE,true));''')
s=replace(s,'prefs.edit().putBoolean("visionEnabled",ai.isChecked())','prefs.edit().putBoolean("destinationLine",destination.isChecked()).putBoolean("destinationSelectedOnly",onlySelected.isChecked()).putBoolean("visionEnabled",ai.isChecked())')
# Ensure route labels and destination guide are distinguishable from the unchanged flight-data card.
s=replace(s,'if(!visible||Math.hypot(ex-origin.x,ey-origin.y)<dp(9))return;','if(!visible||Math.hypot(ex-origin.x,ey-origin.y)<dp(9))return;')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 8","versionCode 9")
s=replace(s,"versionName '2.0.6'","versionName '2.0.7'")
p.write_text(s)
print("Applied SkyRadar AR 2.0.7 projected aircraft heading and destination guides.")
