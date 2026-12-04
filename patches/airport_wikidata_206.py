#!/usr/bin/env python3
"""Optionally supplement curated names from Wikidata, with bounded network timeout.
Only explicit Traditional Chinese language variants are accepted, and ambiguous
IATA codes are skipped. No mobile runtime network request is added. Wikidata
structured data is CC0: https://www.wikidata.org/wiki/Wikidata:Licensing
"""
from pathlib import Path
import csv,io,re,subprocess,unicodedata
out=Path("SkyRadarAR/app/src/main/assets/airports_wikidata_zh.tsv")
query="""SELECT ?iata ?name WHERE {
  ?airport wdt:P238 ?iata; rdfs:label ?name.
  FILTER(LANG(?name) IN ("zh-tw","zh-hant","zh-hk","zh-mo"))
}"""
try:
    p=subprocess.run(["curl","--fail","--silent","--show-error","--location","--connect-timeout","5","--max-time","18","--header","Accept: text/csv","--header","User-Agent: SkyRadarAR/2.0.6 (airport name localization; https://github.com/qqmaking/SkyRadarAR)","--get","--data-urlencode","query="+query,"https://query.wikidata.org/sparql"],capture_output=True,check=True,timeout=22)
    reader=csv.DictReader(io.StringIO(p.stdout.decode("utf-8-sig")))
    if not reader.fieldnames or not {"iata","name"}.issubset(reader.fieldnames):raise ValueError("Unexpected Wikidata response")
    entries={}
    for row in reader:
        code=row["iata"].strip().upper()
        name=" ".join(row["name"].split())
        if not re.fullmatch("[A-Z]{3}",code) or not 1<=len(name)<=64:continue
        if not any("CJK UNIFIED IDEOGRAPH" in unicodedata.name(c,"") for c in name):continue
        if not any(w in name for w in ("機場","航空站","空港","飛行場")):continue
        entries.setdefault(code,set()).add(name)
    # Skip conflicting localized labels instead of accidentally mapping to the wrong airport.
    rows={code:next(iter(values)) for code,values in entries.items() if len(values)==1}
    if len(rows)<50:raise ValueError("Insufficient reliable Traditional Chinese data")
    out.write_text("# Wikidata CC0; explicit Traditional Chinese airport labels\n"+"".join(f"{k}\t{v}\n" for k,v in sorted(rows.items())),encoding="utf-8")
    print("Wikidata supplemental names:",len(rows))
except Exception as e:
    print("Optional Wikidata supplement unavailable; retained curated offline data:",type(e).__name__,str(e)[:200])
