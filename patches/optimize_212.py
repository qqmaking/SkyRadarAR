#!/usr/bin/env python3
"""2.1.2: square-only airport markers on the 3D globe."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def rep(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:120])
    return s.replace(old,new,1)
shutil.copyfile("patches/FlightGlobeView_212.java",java/"FlightGlobeView.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=rep(s,"金色圓點：機場（OurAirports 公共領域，依縮放疏密顯示）。","金色小方塊：機場；藍色小方塊：選定航班目的地。點選可查看名稱（OurAirports）。")
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=rep(s,"versionCode 11","versionCode 12")
s=rep(s,"versionName '2.1.1'","versionName '2.1.2'")
p.write_text(s)
# Regression: all airport markers, including destination fallback, must use one filled square.
s=(java/"FlightGlobeView.java").read_text(encoding="utf-8")
marker=s.split("private void drawAirportSymbol(",1)[1].split("private void drawAirports(",1)[0]
assert marker.count("c.drawRect(")==1
assert "Paint.Style.FILL" in marker and "drawCircle(" not in marker and "drawLine(" not in marker and "drawText(" not in marker
assert "airportLabel(" not in s and "airportLabels" not in s
assert "drawAirportSymbol(canvas,(float)q.x,(float)q.y,BLUE)" in s
assert "void chooseAirport()" in s and "void airportInfo(" in s and "cycleAirports()" in s
print("Square-only airport marker regression checks passed.")
