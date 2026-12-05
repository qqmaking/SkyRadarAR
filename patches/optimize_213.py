#!/usr/bin/env python3
"""2.1.3: small airport squares with Chinese name/code labels restored."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def rep(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:140])
    return s.replace(old,new,1)
shutil.copyfile("patches/FlightGlobeView_213.java",java/"FlightGlobeView.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=rep(s,"金色小方塊：機場；藍色小方塊：選定航班目的地。點選可查看名稱（OurAirports）。","金色小方塊：機場；藍色小方塊：目的地。顯示機場名稱及代碼，放大可看更多（OurAirports）。")
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=rep(s,"versionCode 12","versionCode 13")
s=rep(s,"versionName '2.1.2'","versionName '2.1.3'")
p.write_text(s)
s=(java/"FlightGlobeView.java").read_text(encoding="utf-8")
marker=s.split("private void drawAirportSymbol(",1)[1].split("private void drawAirports(",1)[0]
assert marker.count("c.drawRect(")==1
assert "Paint.Style.FILL" in marker and "drawCircle(" not in marker and "drawLine(" not in marker and "drawText(" not in marker
assert "drawAirportName(c,a.display()" in s
assert "drawAirportName(c,h.airport.display()" in s
assert "drawAirportName(canvas,AirportNames.display(d.destination,d.to)" in s
assert "RectF.intersects(bounds,old)" in s and "airportLabelBounds.clear()" in s
assert "void chooseAirport()" in s and "void airportInfo(" in s
print("Square marker and restored collision-aware airport name regression checks passed.")
