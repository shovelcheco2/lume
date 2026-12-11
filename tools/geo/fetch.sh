#!/usr/bin/env bash
# Downloads the GeoNames files used by build_geonames.py into an empty work directory.
set -euo pipefail
work="${1:?work dir}"
mkdir -p "$work"
cd "$work"
curl -sSfLO https://download.geonames.org/export/dump/cities15000.zip
curl -sSfLO https://download.geonames.org/export/dump/admin1CodesASCII.txt
unzip -o -q cities15000.zip
