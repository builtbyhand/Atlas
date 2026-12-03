# Attribution and Data Sources

Atlas uses public data sources normalized through its backend. Required attributions for each active and planned source are listed below and are rendered in the in-app About screen.

## Basemap
- **OpenFreeMap** (`https://openfreemap.org/`) - Vector basemap styles (`dark`, `positron`, `liberty`) and OpenStreetMap-derived tiles.
  - Attribution: `© OpenFreeMap` / `© OpenStreetMap contributors` (`https://www.openstreetmap.org/copyright`).

## Live Layers, News, and Markets
- **USGS Earthquake Hazards Program** (`https://earthquake.usgs.gov/`) - Real-time GeoJSON earthquake feeds. Public domain (US Government).
- **NASA FIRMS** (`https://firms.modaps.eosdis.nasa.gov/`) - Active fire detections (MODIS NRT area API; requires `NASA_FIRMS_MAP_KEY`).
- **GDACS (Global Disaster Alert and Coordination System)** (`https://www.gdacs.org/`) - Global disaster alerts (RSS/events).
- **NOAA / National Weather Service (NWS)** (`https://api.weather.gov/`) - Active US weather alerts. Public domain (US Government).
- **IODA (Internet Outage Detection and Analysis)** (`https://ioda.inetintel.cc.gatech.edu/`) - Georgia Tech Internet Intelligence Lab outage alerts (`v2/outages/alerts`). Provided for research/informational use.
- **UCDP (Uppsala Conflict Data Program)** (`https://ucdp.uu.se/`) - Uppsala University Department of Peace and Conflict Research organized violence events (`gedevents`; requires `x-ucdp-access-token`).
- **GDELT DOC 2.0** (`https://www.gdeltproject.org/`) - Global news article index.
- **RSS Publishers (`feeds.json`)** - BBC News, Al Jazeera English, NPR.
- **ECB / Frankfurter** (`https://www.frankfurter.app/`) - Foreign exchange reference rates published by the European Central Bank (MIT / open-source).
- **FRED (Federal Reserve Economic Data)** (`https://fred.stlouisfed.org/`) - Federal Reserve Bank of St. Louis macro, commodity, and index series (`fredgraph.csv` public chart download endpoint; delayed daily/EOD data).
- **Open-Meteo** (`https://open-meteo.com/`) - Weather forecasts for non-commercial use under CC BY 4.0 (if enabled).
- **ReliefWeb** (`https://reliefweb.int/`) - Humanitarian reports under CC BY 4.0 (requires approved `appname`, if enabled).
