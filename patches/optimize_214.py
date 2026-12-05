#!/usr/bin/env python3
"""2.1.4: AR airport squares, labels, true bearing and explicit off-screen direction guide."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def rep(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:150])
    return s.replace(old,new,1)
shutil.copyfile("patches/ArAirportGuide.java",java/"ArAirportGuide.java")
shutil.copyfile("patches/ArAirportGuideTest.java",root/"tests/ArAirportGuideTest.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=rep(s,'initExplore();buildUI();requestAccess();','initExplore();buildUI();loadArAirportCatalog();requestAccess();')
s=rep(s,'    private void showNearby(){','''    private GlobeAirports arAirportCatalog=GlobeAirports.empty();
    private void loadArAirportCatalog(){
        exploration.execute(()->{
            GlobeAirports data;
            try{data=GlobeAirports.read(getAssets().open("globe_airports.tsv"));}
            catch(Exception e){data=GlobeAirports.empty();}
            final GlobeAirports result=data;
            main.post(()->{if(!isDestroyed()){arAirportCatalog=result;if(sky!=null)sky.invalidate();}});
        });
    }
    private void showNearby(){''')
s=rep(s,'        private final Paint destinationPaint=new Paint(Paint.ANTI_ALIAS_FLAG);',Path("patches/ar_airport_methods_214.txt").read_text(encoding="utf-8")+'        private final Paint destinationPaint=new Paint(Paint.ANTI_ALIAS_FLAG);')
s=rep(s,'hits.clear();labelBounds.clear();float w=','hits.clear();labelBounds.clear();arAirportHits.clear();float w=')
s=rep(s,'VisionChoice visual=drawVision(c,w,top,bottom,cx,aimY);','VisionChoice visual=drawVision(c,w,top,bottom,cx,aimY);\n                drawArAirports(c,w,top,bottom,cx,cy);')
# Preserve the visual-detection region so airport names do not cover recognized planes.
s=rep(s,'p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(dp(2));c.drawRect(cl,ct,cr,cb,p);','labelBounds.add(new RectF(cl,Math.max(top,ct-dp(18)),cr,cb));p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(dp(2));c.drawRect(cl,ct,cr,cb,p);')
s=rep(s,'if(best!=null)select(best.plane,true);performClick();','if(best!=null)select(best.plane,true);else tapArAirport(e.getX(),e.getY());performClick();')
# Add independent AR toggle and distance setting, default enabled at 250 km.
s=rep(s,'CheckBox destination=new CheckBox(this);','''CheckBox arAirports=new CheckBox(this);arAirports.setText("AR 鏡頭顯示機場方塊、中文名稱與距離");arAirports.setChecked(prefs.getBoolean("arAirports",true));l.addView(arAirports);
        l.addView(text("AR 機場顯示範圍（公里）",14,WHITE,true));Spinner airportRange=new Spinner(this);String[] airportOptions={"50 km","100 km","250 km","500 km"};int[] airportKm={50,100,250,500};airportRange.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,airportOptions));airportRange.setSelection(2);for(int j=0;j<airportKm.length;j++)if(airportKm[j]==prefs.getInt("arAirportRadius",250))airportRange.setSelection(j);l.addView(airportRange);
        l.addView(text("機場位置為公開座標與標高近似投影，畫面下方方位提示不是實際可見位置。",12,MUTED,false));
        CheckBox destination=new CheckBox(this);''')
s=rep(s,'prefs.edit().putBoolean("destinationLine",destination.isChecked())','prefs.edit().putBoolean("arAirports",arAirports.isChecked()).putInt("arAirportRadius",airportKm[airportRange.getSelectedItemPosition()]).putBoolean("destinationLine",destination.isChecked())')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=rep(s,"versionCode 13","versionCode 14")
s=rep(s,"versionName '2.1.3'","versionName '2.1.4'")
p.write_text(s)
s=(java/"MainActivity.java").read_text(encoding="utf-8")
assert "drawArAirports(c,w,top,bottom,cx,cy);" in s and "arAirportHits.clear()" in s
assert "c.drawRect(marker,p)" in s and "機場方位提示（非鏡頭可見位置）" in s
assert "else tapArAirport(e.getX(),e.getY());" in s
print("AR airport square, name, settings and touch integration checks passed.")
