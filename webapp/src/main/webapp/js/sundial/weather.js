// Regras do tempo usadas pela tela: datas da estação, junção das séries, textos, ícones e níveis de vento.
// Tudo aqui é puro (sem DOM e sem rede), para poder ser testado com `node --test`.

export const MEASURES = {
  temperature: { field: "temperature", label: "Temperatura", title: "Temperatura", icon: "thermometer", unit: "°", digits: 1 },
  humidity: { field: "humidity", label: "Umidade", title: "Umidade do ar", icon: "humidity", unit: "%", digits: 0 },
  rain: { field: "rainChance", label: "Chuva", title: "Chance de chuva", icon: "raindrops", unit: "%", digits: 0 },
  wind: { field: "wind", label: "Vento", title: "Vento", icon: "windsock", unit: "\u00a0km/h", digits: 1 },
};

export const RANGES = { "24h": 24, "7d": 7, "30d": 30 };
export const FORECAST_DAYS = 8;

const WEEKDAYS = ["Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado"];
const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
const FIELDS = ["temperature", "humidity", "rainChance", "rainMm", "wind", "code"];
const pad = value => String(value).padStart(2, "0");
const isNumber = value => value !== null && value !== undefined && value !== "" && Number.isFinite(Number(value));
const toNumber = value => (isNumber(value) ? Number(value) : null);

export function formatNumber(value, digits = 1) {
  return isNumber(value) ? Number(value).toFixed(digits).replace(".", ",") : "—";
}

export function formatMeasure(value, measure) {
  const { digits, unit } = MEASURES[measure];
  return isNumber(value) ? formatNumber(value, digits) + unit : "—";
}

// ---- datas: sempre no fuso da estação, nunca no do navegador ----

export function stationNow(timeZone, instant = new Date()) {
  const parts = Object.fromEntries(new Intl.DateTimeFormat("en-CA", {
    timeZone: timeZone || "America/Sao_Paulo", hourCycle: "h23",
    year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit",
  }).formatToParts(instant).map(part => [part.type, part.value]));
  return { date: `${parts.year}-${parts.month}-${parts.day}`, clock: Number(parts.hour), minute: Number(parts.minute) };
}

const utcDay = date => new Date(`${date}T00:00:00Z`);

export function addDays(date, days) {
  const day = utcDay(date);
  day.setUTCDate(day.getUTCDate() + days);
  return day.toISOString().slice(0, 10);
}

export const hourKey = (date, clock) => `${date}T${pad(clock)}`;
export const shortDate = date => `${date.slice(8, 10)}/${date.slice(5, 7)}`;
export const longDate = date => `${Number(date.slice(8, 10))} de ${MONTHS[Number(date.slice(5, 7)) - 1]}`;
export const weekday = date => WEEKDAYS[utcDay(date).getUTCDay()];
export const isNight = clock => clock !== undefined && (clock < 6 || clock >= 19);

// ---- entrada: respostas da API viram horas com os mesmos campos ----

export function fromHourlySummary(summary) {
  return {
    key: String(summary.dataHora || "").slice(0, 13),
    temperature: toNumber(summary.temperatura),
    humidity: toNumber(summary.umidadeRelativa),
    rainChance: toNumber(summary.probabilidadeChuva),
    rainMm: toNumber(summary.precipitacao ?? summary.chuva),
    wind: toNumber(summary.velocidadeVento),
    code: toNumber(summary.codigoClima),
  };
}

export function fromReading(reading) {
  if (!reading) return null;
  // dataHoraFonte está no fuso da estação; dataHoraColeta é o relógio do servidor
  const moment = String(reading.dataHoraFonte || reading.dataHoraColeta || "");
  return { ...fromHourlySummary({ ...reading, dataHora: moment }), moment };
}

const SYNC_MAX_AGE = 6 * 36e5; // o coletor renova a cidade ativa a cada seis horas

/** Diz se o coletor já gravou a série desta cidade: histórico e previsão, os dois atualizados há pouco. */
export function isSynced(history, forecast, instant = new Date()) {
  // atualizadoEm é o relógio do servidor, sempre no horário de São Paulo
  const now = stationNow("America/Sao_Paulo", instant), current = Date.parse(`${now.date}T${pad(now.clock)}:${pad(now.minute)}:00Z`);
  return [history, forecast].every(list => list.some(({ atualizadoEm }) => atualizadoEm && current - Date.parse(`${atualizadoEm.slice(0, 16)}:00Z`) < SYNC_MAX_AGE));
}

/** Junta séries por hora. A última lista tem prioridade, mas um campo vazio nunca apaga um valor. */
export function mergeHours(...lists) {
  const hours = new Map();
  for (const hour of lists.flat()) {
    if (!hour || hour.key.length !== 13) continue;
    const merged = { ...hours.get(hour.key), key: hour.key };
    for (const field of FIELDS) merged[field] = hour[field] ?? merged[field] ?? null;
    hours.set(hour.key, merged);
  }
  return hours;
}

function isFresh(reading, now) {
  if (!reading?.moment) return false;
  const age = Date.parse(`${now.date}T${pad(now.clock)}:${pad(now.minute)}:00Z`) - Date.parse(`${reading.moment.slice(0, 16)}:00Z`);
  return age > -36e5 && age < 72e5;
}

// ---- previsão: oito dias seguidos, de hora em hora ----

function dayName(date, index) {
  return index === 0 ? "Hoje" : index === 1 ? "Amanhã" : `${weekday(date)}, ${shortDate(date)}`;
}

export function buildForecast(hours, now, reading = null) {
  const items = [];
  for (let day = 0; day < FORECAST_DAYS; day++) {
    const date = addDays(now.date, day);
    for (let clock = 0; clock < 24; clock++) {
      const current = day === 0 && clock === now.clock;
      const base = mergeHours([{ key: hourKey(date, clock) }], hours.get(hourKey(date, clock)) || [],
        current && isFresh(reading, now) ? [{ ...reading, key: hourKey(date, clock) }] : []).get(hourKey(date, clock));
      const name = dayName(date, day);
      items.push({
        ...base, date, clock, label: `${pad(clock)}h`,
        title: current ? `Agora, ${pad(now.clock)}h${pad(now.minute)}` : `${name}${day > 1 ? ", " : ", às "}${pad(clock)}h`,
      });
    }
  }
  // só oferece os dias que a previsão realmente cobre
  let days = FORECAST_DAYS;
  while (days > 1 && !items.slice((days - 1) * 24, days * 24).some(hour => hour.temperature !== null)) days--;
  return items.slice(0, days * 24);
}

export function forecastDays(items) {
  return Array.from({ length: items.length / 24 }, (_, index) => {
    const { date } = items[index * 24];
    return index === 0 ? "Hoje" : index === 1 ? "Amanhã" : `${weekday(date).slice(0, 3)} ${date.slice(8, 10)}`;
  });
}

// ---- histórico: últimas 24 horas, ou um resumo por dia ----

const average = values => (values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : null);

function summarizeDay(date, hours) {
  const values = field => hours.map(hour => hour[field]).filter(value => value !== null);
  const range = field => { const list = values(field); return list.length ? [Math.min(...list), Math.max(...list)] : null; };
  const chance = values("rainChance"), rain = values("rainMm"), humidity = average(values("humidity"));
  return {
    date, label: shortDate(date), title: longDate(date), code: null,
    temperature: average(values("temperature")),
    humidity: humidity === null ? null : Math.round(humidity),
    rainChance: chance.length ? Math.max(...chance) : null,
    rainMm: rain.length ? rain.reduce((sum, value) => sum + value, 0) : null,
    wind: average(values("wind")),
    limits: { temperature: range("temperature"), humidity: range("humidity"), wind: range("wind") },
  };
}

export function buildHistory(hours, now, range) {
  if (range === "24h") {
    return Array.from({ length: 24 }, (_, index) => {
      const offset = now.clock - 23 + index, clock = (offset + 24) % 24, date = offset < 0 ? addDays(now.date, -1) : now.date;
      return { ...hours.get(hourKey(date, clock)), date, clock, label: `${pad(clock)}h`, title: `${offset < 0 ? "Ontem" : "Hoje"}, às ${pad(clock)}h` };
    }).filter(hour => isNumber(hour.temperature));
  }
  const limit = hourKey(now.date, now.clock), days = [];
  for (let index = RANGES[range] - 1; index >= 0; index--) {
    const date = addDays(now.date, -index), list = [];
    for (let clock = 0; clock < 24; clock++) {
      const hour = hours.get(hourKey(date, clock));
      if (hour && hour.key <= limit) list.push(hour);
    }
    if (list.some(hour => hour.temperature !== null)) days.push(summarizeDay(date, list));
  }
  return days;
}

export function summarize(items, measure) {
  const values = items.map(item => item[MEASURES[measure].field]).filter(isNumber);
  return values.length ? { average: average(values), min: Math.min(...values), max: Math.max(...values) } : { average: null, min: null, max: null };
}

// ---- textos e ícones ----

const RAIN = [61, 63, 65, 66, 67, 80, 81, 82], DRIZZLE = [51, 53, 55, 56, 57], STORM = [95, 96, 99], FOG = [45, 48];

export function iconFor(hour) {
  const time = isNight(hour.clock) ? "night" : "day", chance = hour.rainChance ?? 0, { code } = hour;
  if (STORM.includes(code)) return `thunderstorms-${time}-rain`;
  if (chance >= 50 || RAIN.includes(code)) return `overcast-${time}-rain`;
  if (chance >= 25 || DRIZZLE.includes(code)) return `mostly-clear-${time}-drizzle`;
  if (FOG.includes(code)) return `fog-${time}`;
  if (code === 3) return `overcast-${time}`;
  if (code === 2 || (code !== 0 && code !== 1 && chance >= 10)) return `partly-cloudy-${time}`;
  return `clear-${time}`;
}

export function humidityText(value) {
  if (!isNumber(value)) return "Sem leitura de umidade";
  return value >= 80 ? "Ar bem úmido" : value > 30 ? "Ar confortável" : value > 20 ? "Ar seco" : "Ar muito seco";
}

// ---- resumo do dia: a frase da tela Agora ----

const HOT = 29, COLD = 15, EVENING = 18;
const isWet = hour => (hour.rainChance ?? 0) >= 50 || RAIN.includes(hour.code) || STORM.includes(hour.code);
const isDrizzly = hour => (hour.rainChance ?? 0) >= 25 || DRIZZLE.includes(hour.code);
const from = clock => `${clock > 1 ? "das" : "da"} ${clock}h`;
const until = clock => `${clock > 1 ? "às" : "à"} ${clock}h`;
const since = clock => `a partir ${from(clock)}`;
const around = clock => `por volta ${from(clock)}`;
const dayPart = clock => (clock < 6 ? "de madrugada" : clock < 12 ? "de manhã" : clock < EVENING ? "à tarde" : "à noite");
const pick = (hours, better) => hours.reduce((found, hour) => (better(hour, found) ? hour : found));

/** "hoje", "amanhã", "na sexta", "no sábado". */
function whenText(date, offset) {
  if (offset < 2) return offset ? "amanhã" : "hoje";
  const name = weekday(date).toLowerCase();
  return `${name === "sábado" || name === "domingo" ? "no" : "na"} ${name}`;
}

/** O céu que mais se repete nas horas sem chuva. */
function skyOf(hours) {
  const count = { clear: 0, clouds: 0, overcast: 0, fog: 0 };
  for (const { code } of hours) count[FOG.includes(code) ? "fog" : code === 3 ? "overcast" : code === 2 ? "clouds" : "clear"]++;
  return Object.keys(count).reduce((found, name) => (count[name] > count[found] ? name : found));
}

const DAY_SKY = { clear: "Sol", clouds: "Sol entre nuvens", overcast: "Céu nublado", fog: "Neblina" };
const NIGHT_SKY = { clear: "Céu limpo", clouds: "Céu entre nuvens", overcast: "Céu nublado", fog: "Neblina" };

function dayLead(sky, max) {
  if (max >= HOT) return sky === "clear" ? "Sol e calor" : `Calor e ${DAY_SKY[sky].toLowerCase()}`;
  return max <= COLD ? `Frio e ${DAY_SKY[sky].toLowerCase()}` : DAY_SKY[sky];
}

/** Trechos seguidos de chuva; uma hora seca no meio não separa dois trechos. */
function wetSpells(hours) {
  const spells = [];
  for (const hour of hours.filter(isWet)) {
    const last = spells.at(-1);
    if (last && hour.clock - last.end <= 1) last.end = hour.clock + 1;
    else spells.push({ start: hour.clock, end: hour.clock + 1 });
  }
  return spells;
}

function rainParts(hours, warmest) {
  const spells = wetSpells(hours);
  if (!spells.length) {
    const drizzly = hours.filter(isDrizzly);
    if (!drizzly.length) return [];
    const { clock } = pick(drizzly, (hour, found) => (hour.rainChance ?? 0) > (found.rainChance ?? 0));
    return [" Talvez ", { text: "garoa", clock, kind: "rain" }, ` ${around(clock)}.`];
  }
  const { start } = spells[0], { end } = spells.at(-1), storm = hours.some(hour => STORM.includes(hour.code));
  const name = storm ? "trovoada" : "chuva", rain = text => ({ text, clock: start, kind: "rain" });
  const title = name[0].toUpperCase() + name.slice(1);
  if (spells.length > 1) return [" ", rain(storm ? "Trovoadas" : "Pancadas de chuva"), ` entre ${start}h e ${end === 24 ? "meia-noite" : `${end}h`}.`];
  if (start === hours[0].clock) return [" ", rain(title), end === 24 ? " até o fim do dia." : ` até ${end > 1 ? "as" : "a"} ${end}h.`];
  const time = end === 24 ? since(start) : end - start === 1 ? around(start) : `${from(start)} ${until(end)}`;
  return start > warmest ? [" Depois, ", rain(name), ` ${time}.`] : [" ", rain(title), ` ${time}.`];
}

/**
 * Resume um dia da previsão em até duas frases, contando só as horas que ainda faltam.
 * Devolve pedaços: texto puro, ou { text, clock, kind } para o trecho que leva à hora citada.
 */
export function daySummary(hours, offset = 0, startClock = 0) {
  const left = hours.slice(startClock).filter(hour => isNumber(hour.temperature));
  if (!left.length) return ["Sem dados para este dia."];
  const evening = left[0].clock >= EVENING, when = evening && offset === 0 ? "esta noite" : whenText(left[0].date, offset);
  const daytime = left.filter(hour => evening || !isNight(hour.clock)), dry = daytime.filter(hour => !isWet(hour));
  const warmest = pick(left, (hour, found) => hour.temperature > found.temperature), coldest = pick(left, (hour, found) => hour.temperature < found.temperature);
  const degrees = (hour, kind) => ({ text: `${formatNumber(hour.temperature, 0)}°`, clock: hour.clock, kind });
  const temperature = evening ? [", com mínima de ", degrees(coldest, "cold"), "."] : [", até ", degrees(warmest, "heat"), ` ${dayPart(warmest.clock)}.`];

  if (dry.length <= daytime.length * .4) {
    const wet = left.find(isWet), storm = left.some(hour => STORM.includes(hour.code));
    return [{ text: storm ? "Trovoadas" : "Chuva", clock: wet.clock, kind: "rain" }, evening ? ` ${when}` : ` ${when}, quase o dia todo`, ...temperature];
  }
  const sky = skyOf(dry), lead = evening ? NIGHT_SKY[sky] : dayLead(sky, warmest.temperature);
  return [`${lead} ${when}`, ...temperature, ...rainParts(left, evening ? 24 : warmest.clock)];
}

// Faixas dos avisos de vendaval do INMET. Abaixo de 40 km/h não há aviso: o azul é escolha nossa.
export const WIND_LEVELS = [
  { from: 0, color: null, label: "até 39 km/h", note: "sem aviso", sample: 18 },
  { from: 40, color: "#f5b81f", label: "40 a 60 km/h", note: "perigo potencial", sample: 50 },
  { from: 60.5, color: "#f07f1f", label: "61 a 100 km/h", note: "perigo", sample: 80 },
  { from: 100.5, color: "#d8322f", label: "acima de 100", note: "grande perigo", sample: 120 },
];
export const windLevel = speed => WIND_LEVELS.reduce((found, level) => (speed >= level.from ? level : found));

const BEAUFORT = [[0, "Calmaria"], [1.5, "Aragem"], [5.5, "Brisa leve"], [11.5, "Brisa fraca"], [19.5, "Brisa moderada"], [28.5, "Brisa forte"], [38.5, "Vento fresco"], [49.5, "Vento forte"], [61.5, "Ventania"], [74.5, "Ventania forte"], [88.5, "Tempestade"]];

export function windText(speed) {
  if (!isNumber(speed)) return "Sem leitura de vento";
  const name = BEAUFORT.reduce((found, step) => (speed >= step[0] ? step : found))[1];
  return speed >= 40 ? `${name}, ${windLevel(speed).note}` : name;
}

/** Fase da Lua de 0 a 1 (0 = nova, 0,5 = cheia), contada da lua nova de 6 de janeiro de 2000. */
export function moonPhase(date, clock = 21) {
  const elapsed = Date.parse(`${date}T00:00:00Z`) + (clock + 3) * 36e5 - Date.UTC(2000, 0, 6, 18, 14);
  const cycle = elapsed / (29.530588 * 864e5);
  return cycle - Math.floor(cycle);
}
