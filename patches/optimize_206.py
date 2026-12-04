#!/usr/bin/env python3
"""2.0.6: localize airport names without modifying original flight/booking data."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
assets=root/"app/src/main/assets"
assets.mkdir(parents=True,exist_ok=True)
def replace(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:160])
    return s.replace(old,new,1)
shutil.copyfile("patches/AirportNames.java",java/"AirportNames.java")
shutil.copyfile("patches/AirportNamesTest.java",root/"tests/AirportNamesTest.java")
shutil.copyfile("patches/airports_zh_tw.tsv",assets/"airports_zh_tw.tsv")
(assets/"airports_wikidata_zh.tsv").write_text("# Optional additional Traditional Chinese names from Wikidata CC0\n",encoding="utf-8")
p=java/"Flights.java"
s=p.read_text(encoding="utf-8")
s=replace(s,'String route(){return origin.isEmpty()||destination.isEmpty()?"航線未查到":from+" "+origin+" → "+to+" "+destination;}','String route(){return AirportNames.route(origin,from,destination,to);}')
p.write_text(s,encoding="utf-8")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=replace(s,'super.onCreate(saved);getWindow().addFlags','super.onCreate(saved);try{AirportNames.install(getAssets().open("airports_wikidata_zh.tsv"),getAssets().open("airports_zh_tw.tsv"));}catch(java.io.IOException ignored){}getWindow().addFlags')
s=replace(s,'String place=d.to+" "+d.destination;String[] choices=','String place=AirportNames.display(d.destination,d.to);String[] choices=')
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 7","versionCode 8")
s=replace(s,"versionName '2.0.5'","versionName '2.0.6'")
p.write_text(s)
print("Applied 2.0.6 Traditional Chinese airport names, retaining IATA codes and raw API data.")
