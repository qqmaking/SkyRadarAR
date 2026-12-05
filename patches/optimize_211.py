#!/usr/bin/env python3
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def rep(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:120])
    return s.replace(old,new,1)
shutil.copyfile("patches/GlobeAirports.java",java/"GlobeAirports.java")
shutil.copyfile("patches/FlightGlobeView_211.java",java/"FlightGlobeView.java")
shutil.copyfile("patches/GlobeAirportsTest.java",root/"tests/GlobeAirportsTest.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=rep(s,'summary.setMinLines(3);summary.setMaxLines(4);','summary.setMinLines(4);summary.setMaxLines(5);')
s=rep(s,'layout.addView(text("拖曳旋轉 · 雙指縮放 · 點飛機查看航班",12,MUTED,false));','layout.addView(text("拖曳旋轉 · 雙指縮放 · 點飛機或機場",12,MUTED,false));')
s=rep(s,'layout.addView(controls);\n        layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));','''layout.addView(controls);
        LinearLayout airportControls=row();
        Button airportModeButton=button("機場：自動",()->{});
        airportModeButton.setOnClickListener(v->airportModeButton.setText(view.cycleAirports()));
        addButton(airportControls,airportModeButton);addButton(airportControls,button("搜尋機場",view::chooseAirport));
        layout.addView(airportControls);
        layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));''')
s=rep(s,'地理輪廓：Natural Earth 1:110m（公共領域）。僅顯示已載入的附近航班，不是全球航班資料庫。','金色圓點：機場（OurAirports 公共領域，依縮放疏密顯示）。全球底圖：Natural Earth；飛機僅附近 ADS-B。')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=rep(s,"versionCode 10","versionCode 11")
s=rep(s,"versionName '2.1.0'","versionName '2.1.1'")
p.write_text(s)
print("Applied 2.1.1 airport map and search.")
