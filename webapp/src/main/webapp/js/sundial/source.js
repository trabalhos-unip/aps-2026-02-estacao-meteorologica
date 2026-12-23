// De onde vêm os dados: API da estação (real) ou exemplo gerado no navegador (simulado).
import { estacaoApi, leiturasApi, resumosHorariosApi } from "../api.js?v=20261223-10";
import { FORECAST_DAYS, addDays, fromHourlySummary, fromReading, hourKey, isSynced, mergeHours, stationNow } from "./weather.js";

const HISTORY_DAYS = 30;

// uma segunda chance quando o banco está ocupado naquele instante
async function retry(request) {
  try { return await request(); }
  catch { await new Promise(resolve => setTimeout(resolve, 600)); return request(); }
}

// cidade guardada no navegador que o banco não conhece (banco recriado, por exemplo) é cadastrada de novo
const open = place => estacaoApi.ativa(place).catch(error => {
  if (!place || error.status !== 404) throw error;
  return estacaoApi.selecionar(place.city, place.uf);
});

/** @param place { city, uf } deste visitante, ou null para a cidade padrão */
export async function loadStation(place) {
  const station = await retry(() => open(place));
  return {
    city: station.cidade, state: station.estado, timeZone: station.fusoHorario,
    latitude: Number(station.latitude), longitude: Number(station.longitude),
  };
}

export async function loadReal(station) {
  const now = stationNow(station.timeZone), place = { city: station.city, uf: station.state };
  const start = `${addDays(now.date, -HISTORY_DAYS)}T00:00:00`, end = `${addDays(now.date, FORECAST_DAYS - 1)}T23:59:59`;
  // uma consulta por vez: o servidor tem só 5 conexões com o banco, divididas entre todos os visitantes
  const history = await retry(() => resumosHorariosApi.buscarHistorico(start, end, place));
  const forecast = await retry(() => resumosHorariosApi.buscarPrevisoes(start, end, place));
  // sem leitura gravada a API responde 404; a previsão continua útil
  const latest = await leiturasApi.buscarUltima(place).catch(() => null);
  // sem a série horária (coletor recém-iniciado), usa as leituras gravadas pela estação
  const readings = history.length ? [] : await leiturasApi.buscarPorPeriodo(`${addDays(now.date, -1)}T00:00:00`, `${now.date}T23:59:59`, place).catch(() => []);
  return {
    hours: mergeHours(readings.map(fromReading), history.map(fromHourlySummary), forecast.map(fromHourlySummary)),
    reading: fromReading(latest),
    synced: isSynced(history, forecast),
  };
}

/** Série fixa por data e hora: a mesma hora sempre mostra o mesmo exemplo. Inclui ventania, para ver as cores. */
export function loadSimulated(station) {
  const now = stationNow(station?.timeZone), hours = [];
  for (let day = -HISTORY_DAYS; day < FORECAST_DAYS; day++) {
    const date = addDays(now.date, day), seed = Date.parse(`${date}T00:00:00Z`) / 864e5;
    const front = Math.sin(seed * .63), rainy = Math.max(0, Math.sin(seed * 1.31)), storm = Math.pow(Math.max(0, Math.sin(seed * .52)), 4);
    for (let clock = 0; clock < 24; clock++) {
      const sun = Math.sin((clock - 8) * Math.PI / 12), afternoon = Math.exp(-Math.pow((clock - 16) / 4, 2));
      const rainChance = Math.round(Math.min(100, 4 + rainy * 88 * afternoon + storm * 20));
      const temperature = 23 + 5.5 * sun + 2.4 * front - rainChance * .02;
      hours.push({
        key: hourKey(date, clock), temperature: Math.round(temperature * 10) / 10,
        humidity: Math.round(Math.max(24, Math.min(98, 70 - 18 * sun + rainChance * .2 - 6 * front))),
        rainChance, rainMm: rainChance > 40 ? Math.round((rainChance - 40) * .5) / 10 : 0,
        wind: Math.round((5 + 4 * Math.abs(Math.sin(clock * .45 + seed)) + storm * 105 * afternoon) * 10) / 10,
        code: rainChance >= 80 ? 95 : rainChance >= 50 ? 61 : rainChance >= 25 ? 51 : front > .3 ? 0 : front > -.4 ? 1 : 2,
      });
    }
  }
  return { hours: mergeHours(hours), reading: null, synced: true };
}
