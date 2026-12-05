#!/usr/bin/env python3
import csv, hashlib, math, pathlib, re, subprocess, tempfile
SHA="21987acd95a115b5eed0238bf2a7efc07dbfd767"
URL=f"https://raw.githubusercontent.com/davidmegginson/ourairports-data/{SHA}/airports.csv"
assets=pathlib.Path("SkyRadarAR/app/src/main/assets")
assets.mkdir(parents=True,exist_ok=True)
with tempfile.TemporaryDirectory() as tmp:
    file=pathlib.Path(tmp)/"airports.csv"
    subprocess.run(["curl","--fail","--location","--retry","3","--connect-timeout","15","--max-time","120","--output",str(file),URL],check=True)
    raw_sha=hashlib.sha256(file.read_bytes()).hexdigest()
    rows=[]
    with file.open(encoding="utf-8-sig",newline="") as f:
        reader=csv.DictReader(f)
        required={"ident","type","name","latitude_deg","longitude_deg","iso_country","scheduled_service","icao_code","iata_code","elevation_ft"}
        if not required.issubset(reader.fieldnames or []):raise ValueError("Unexpected airport schema")
        for r in reader:
            kind=r["type"]
            if kind not in ("large_airport","medium_airport","small_airport"):continue
            scheduled=r["scheduled_service"]=="yes"
            iata=r["iata_code"].strip().upper()
            if not re.fullmatch("[A-Z]{3}",iata):iata=""
            if kind=="small_airport" and not scheduled and not iata:continue
            ident=r["ident"].strip().upper()
            icao=r["icao_code"].strip().upper()
            if not re.fullmatch("[A-Z]{4}",icao):icao=""
            try:lat=float(r["latitude_deg"]);lon=float(r["longitude_deg"])
            except ValueError:continue
            if not math.isfinite(lat) or not math.isfinite(lon) or not -90<=lat<=90 or not -180<=lon<=180:continue
            country=r["iso_country"].strip().upper()
            if not re.fullmatch("[A-Z]{2}",country):country="ZZ"
            name=" ".join(r["name"].split())
            if not name or not ident:continue
            rank=3 if kind=="large_airport" else 2 if kind=="medium_airport" else 1
            try:alt=float(r["elevation_ft"])*0.3048
            except (ValueError,TypeError):alt=float("nan")
            if not math.isfinite(alt) or not -500<=alt<=6000:alt=float("nan")
            rows.append((rank,scheduled,iata,icao,ident,lat,lon,country,name,alt))
    rows.sort(key=lambda r:(-r[0],-int(r[1]),r[4]))
    if len(rows)<6000 or len({r[7] for r in rows})<150 or sum(r[1] for r in rows)<3000:raise ValueError("Insufficient airport coverage")
    seen=set();lines=[];bycode={}
    for rank,scheduled,iata,icao,ident,lat,lon,country,name,alt in rows:
        if ident in seen:raise ValueError("Duplicate facility identifier: "+ident)
        seen.add(ident)
        lines.append(f"{rank}\t{int(scheduled)}\t{iata}\t{icao}\t{ident}\t{lat:.6f}\t{lon:.6f}\t{country}\t{name}\t{alt:.2f}")
    for row in rows:
        if row[2]:bycode.setdefault(row[2],row)
    for code,la,lo in [("TPE",25.08,121.23),("RMQ",24.26,120.62),("TSA",25.07,121.55),("KHH",22.58,120.35),("NRT",35.77,140.39),("ICN",37.46,126.44),("JFK",40.64,-73.78),("SYD",-33.95,151.18),("LHR",51.47,-.45),("GNI",22.67,121.47)]:
        r=bycode.get(code)
        if not r or abs(r[5]-la)>.15 or abs(r[6]-lo)>.15:raise ValueError("Airport coordinate mismatch: "+code)
    if sum(math.isfinite(r[9]) for r in rows)<5000:raise ValueError("Insufficient airport elevations")
    out=assets/"globe_airports.tsv"
    out.write_text("# OurAirports public domain "+SHA+"\n"+"\n".join(lines)+"\n",encoding="utf-8")
    print("Verified airports:",len(rows),"countries:",len({r[7] for r in rows}),"scheduled:",sum(r[1] for r in rows),"Taiwan:",sum(r[7]=="TW" for r in rows),"source sha256:",raw_sha,"asset sha256:",hashlib.sha256(out.read_bytes()).hexdigest(),flush=True)
