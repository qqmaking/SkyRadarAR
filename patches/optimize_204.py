#!/usr/bin/env python3
"""2.0.4: Replace only the AR aircraft dot/ring with type-aware vector icons."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def replace(s,old,new):
    if s.count(old)!=1: raise RuntimeError("Patch mismatch: "+old[:160])
    return s.replace(old,new,1)
for f in ("AircraftIconType.java","AircraftIcons.java"):
    shutil.copyfile("patches/"+f,java/f)
shutil.copyfile("patches/AircraftIconTest.java",root/"tests/AircraftIconTest.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=replace(s,"private final ArrayList<RectF> labelBounds=new ArrayList<>();","""private final ArrayList<RectF> labelBounds=new ArrayList<>();
        private final Map<String,AircraftIconType> aircraftIconCache=new HashMap<>();
        private AircraftIconType markerType(Flights.Aircraft a){
            Flights.Info info=infoCache.get(key(a));
            String code=info!=null&&!info.type.isEmpty()?info.type:a.type;
            String description=info==null?"":info.name;
            String cacheKey=code==null?"":code;
            if(cacheKey.isEmpty()&&description!=null)cacheKey=":"+description;
            AircraftIconType kind=aircraftIconCache.get(cacheKey);
            if(kind==null||kind==AircraftIconType.GENERIC&&info!=null&&!description.isEmpty()){
                kind=AircraftIconType.resolve(code,description);
                if(aircraftIconCache.size()>=256)aircraftIconCache.clear();
                aircraftIconCache.put(cacheKey,kind);
            }
            return kind;
        }""")
s=replace(s,"float r=dp(chosen?10:6);p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(dp(1.5f));c.drawCircle(x,y,r,p);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,dp(2),p);","AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);p.setStyle(Paint.Style.FILL);")
s=replace(s,"x+dp(10))),ty=y-dp(8);","x+dp(chosen?17:13))),ty=y-dp(8);")
# Leave the separate screen-centre aiming reticle visible when it is not underneath an aircraft.
cross="line(c,cx-dp(16),aimY,cx-dp(5),aimY,MINT);line(c,cx+dp(5),aimY,cx+dp(16),aimY,MINT);line(c,cx,aimY-dp(16),cx,aimY-dp(5),MINT);line(c,cx,aimY+dp(5),cx,aimY+dp(16),MINT);"
s=replace(s,cross,"boolean aimCovered=false;")
s=replace(s,"AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);","if(Math.hypot(x-cx,y-aimY)<dp(27))aimCovered=true;AircraftIcons.draw(c,x,y,dp(chosen?28:20),markerType(a),color);")
s=replace(s,"VisionChoice visual=drawVision(c,w,top,bottom,cx,aimY);","if(!aimCovered){"+cross+"}VisionChoice visual=drawVision(c,w,top,bottom,cx,aimY);")
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 5","versionCode 6")
s=replace(s,"versionName '2.0.3'","versionName '2.0.4'")
p.write_text(s)
print("Applied 2.0.4 aircraft type markers. Radar and AI recognition unchanged.")
