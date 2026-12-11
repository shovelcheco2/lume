#!/usr/bin/env python3
"""Builds the offline reverse-geocoding asset from GeoNames (CC BY 4.0).

Usage:
  tools/geo/fetch.sh <work dir>        # downloads cities15000.zip and admin1CodesASCII.txt
  python3 -I tools/geo/build_geonames.py <work dir> core/media/src/main/assets/geo/cities15000.bin.gz

Format (big-endian, gzip): "LGEO", int version=1,
  int stringCount, stringCount x (u16 length, UTF-8 bytes),
  int countryCount, countryCount x 2 ASCII bytes,
  int cityCount, cityCount x (int lat*1e5, int lon*1e5, int nameIdx, int regionIdx or -1, u16 countryIdx).
"""
import gzip
import os
import struct
import sys


def main(work, out):
    admin1 = {}
    with open(os.path.join(work, "admin1CodesASCII.txt"), encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 2:
                admin1[parts[0]] = parts[1]

    strings, string_idx = [], {}
    countries, country_idx = [], {}

    def s(v):
        if v not in string_idx:
            string_idx[v] = len(strings)
            strings.append(v)
        return string_idx[v]

    def c(v):
        if v not in country_idx:
            country_idx[v] = len(countries)
            countries.append(v)
        return country_idx[v]

    cities = []
    with open(os.path.join(work, "cities15000.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            name, lat, lon, cc, a1 = p[1], float(p[4]), float(p[5]), p[8], p[10]
            if len(cc) != 2:
                continue
            region = admin1.get(f"{cc}.{a1}")
            cities.append((round(lat * 1e5), round(lon * 1e5), s(name), s(region) if region else -1, c(cc)))
    cities.sort()

    body = bytearray(b"LGEO")
    body += struct.pack(">i", 1)
    body += struct.pack(">i", len(strings))
    for v in strings:
        b = v.encode("utf-8")
        body += struct.pack(">H", len(b)) + b
    body += struct.pack(">i", len(countries))
    for v in countries:
        body += v.encode("ascii")
    body += struct.pack(">i", len(cities))
    for lat, lon, n, r, cc in cities:
        body += struct.pack(">iiiiH", lat, lon, n, r, cc)

    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "wb") as f:
        f.write(gzip.compress(bytes(body), compresslevel=9, mtime=0))
    print(f"{len(cities)} cities, {len(strings)} strings, {len(countries)} countries, {os.path.getsize(out)} bytes")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
