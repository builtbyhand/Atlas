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
- **NASA EONET** (`https://eonet.gsfc.nasa.gov/api/v3/`) - Earth Observatory Natural Event Tracker v3 open natural events (storms, volcanoes, floods, etc.; `wildfires` excluded to avoid duplicating NASA FIRMS). Public domain (US Government / NASA).
- **NOAA Space Weather Prediction Center (SWPC)** (`https://www.swpc.noaa.gov/`) - Planetary K-index (`noaa-planetary-k-index-forecast.json`) and NOAA G/S/R scales (`noaa-scales.json`). Public domain (US Government).
- **NOAA Tsunami Warning Centers (NTWC / PTWC)** (`https://www.tsunami.gov/`) - Active tsunami Atom bulletins (`PAAQAtom.xml`, `PHEBAtom.xml`). Public domain (US Government).
- **Open-Meteo** (`https://open-meteo.com/`) - Point current weather and 3-day forecast for non-commercial use under **CC BY 4.0** (`Weather data by Open-Meteo.com`).
- **adsb.lol** (`https://www.adsb.lol/`) - Live ADS-B aircraft positions (when enabled). Contains information from adsb.lol, which is made available under the ODbL.
- **ReliefWeb** (`https://reliefweb.int/`) - Humanitarian reports under CC BY 4.0 (requires approved `appname`, if enabled).
