export type WeatherUnits = "metric" | "imperial";

export interface PointWeatherDaily {
  date: string;
  tempMax: number;
  tempMin: number;
  precipProbMax: number | null;
  weatherCode: number;
}

export interface PointWeatherResponse {
  latitude: number;
  longitude: number;
  units: WeatherUnits;
  source: string;
  attribution: string;
  current: {
    time: string;
    temperature: number;
    apparentTemperature: number;
    humidity: number;
    windSpeed: number;
    weatherCode: number;
    temperatureUnit: string;
    windSpeedUnit: string;
  };
  daily: PointWeatherDaily[];
}

interface RawOpenMeteoResponse {
  latitude?: unknown;
  longitude?: unknown;
  current_units?: {
    temperature_2m?: unknown;
    wind_speed_10m?: unknown;
  };
  current?: {
    time?: unknown;
    temperature_2m?: unknown;
    apparent_temperature?: unknown;
    relative_humidity_2m?: unknown;
    wind_speed_10m?: unknown;
    weather_code?: unknown;
  };
  daily?: {
    time?: unknown;
    temperature_2m_max?: unknown;
    temperature_2m_min?: unknown;
    precipitation_probability_max?: unknown;
    weather_code?: unknown;
  };
}

export function roundCoord(value: number): number {
  return Math.round(value * 10) / 10;
}

export function buildOpenMeteoUrl(lat: number, lon: number, units: WeatherUnits): string {
  const roundedLat = roundCoord(lat).toFixed(1);
  const roundedLon = roundCoord(lon).toFixed(1);
  const params = new URLSearchParams({
    latitude: roundedLat,
    longitude: roundedLon,
    current: "temperature_2m,apparent_temperature,weather_code,wind_speed_10m,relative_humidity_2m",
    daily: "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code",
    forecast_days: "3",
    timezone: "UTC",
  });
  if (units === "imperial") {
    params.set("temperature_unit", "fahrenheit");
    params.set("wind_speed_unit", "mph");
  }
  return `https://api.open-meteo.com/v1/forecast?${params.toString()}`;
}

export function normalizePointWeather(
  raw: unknown,
  roundedLat: number,
  roundedLon: number,
  units: WeatherUnits,
): PointWeatherResponse {
  const data = (raw && typeof raw === "object" ? raw : {}) as RawOpenMeteoResponse;
  const c = data.current ?? {};
  const d = data.daily ?? {};
  const dates = Array.isArray(d.time) ? (d.time as unknown[]) : [];
  const maxes = Array.isArray(d.temperature_2m_max) ? (d.temperature_2m_max as unknown[]) : [];
  const mins = Array.isArray(d.temperature_2m_min) ? (d.temperature_2m_min as unknown[]) : [];
  const probs = Array.isArray(d.precipitation_probability_max)
    ? (d.precipitation_probability_max as unknown[])
    : [];
  const codes = Array.isArray(d.weather_code) ? (d.weather_code as unknown[]) : [];

  const daily: PointWeatherDaily[] = [];
  for (let i = 0; i < dates.length; i++) {
    const date = typeof dates[i] === "string" ? (dates[i] as string) : "";
    const tempMax = Number(maxes[i]);
    const tempMin = Number(mins[i]);
    if (!date || !Number.isFinite(tempMax) || !Number.isFinite(tempMin)) continue;
    const rawProb = probs[i];
    const prob = rawProb !== null && rawProb !== undefined && Number.isFinite(Number(rawProb))
      ? Number(rawProb)
      : null;
    daily.push({
      date,
      tempMax,
      tempMin,
      precipProbMax: prob,
      weatherCode: Number.isFinite(Number(codes[i])) ? Number(codes[i]) : 0,
    });
  }

  return {
    latitude: roundedLat,
    longitude: roundedLon,
    units,
    source: "Open-Meteo",
    attribution: "Weather data by Open-Meteo.com (CC BY 4.0)",
    current: {
      time: typeof c.time === "string" ? c.time : "",
      temperature: Number.isFinite(Number(c.temperature_2m)) ? Number(c.temperature_2m) : 0,
      apparentTemperature: Number.isFinite(Number(c.apparent_temperature))
        ? Number(c.apparent_temperature)
        : 0,
      humidity: Number.isFinite(Number(c.relative_humidity_2m)) ? Number(c.relative_humidity_2m) : 0,
      windSpeed: Number.isFinite(Number(c.wind_speed_10m)) ? Number(c.wind_speed_10m) : 0,
      weatherCode: Number.isFinite(Number(c.weather_code)) ? Number(c.weather_code) : 0,
      temperatureUnit:
        typeof data.current_units?.temperature_2m === "string"
          ? data.current_units.temperature_2m
          : units === "imperial"
            ? "°F"
            : "°C",
      windSpeedUnit:
        typeof data.current_units?.wind_speed_10m === "string"
          ? data.current_units.wind_speed_10m
          : units === "imperial"
            ? "mph"
            : "km/h",
    },
    daily,
  };
}
