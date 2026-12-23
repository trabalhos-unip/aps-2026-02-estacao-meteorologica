// Regras das atividades: o que é boa hora para cada uma, o melhor horário do dia e os textos.
// Tudo aqui é puro (sem DOM e sem rede), para poder ser testado com `node --test`.

const RAIN_CODES = [61, 63, 65, 66, 67, 80, 81, 82], STORM_CODES = [95, 96, 99];
const isNumber = value => typeof value === "number" && Number.isFinite(value);

// Cada limite é [a partir daqui pede cuidado, a partir daqui é melhor evitar].
// `hours`: primeira e última hora em que a atividade costuma acontecer. São escolhas nossas, a partir da pesquisa do projeto.
export const ACTIVITIES = [
  { id: "run", label: "Corrida", verb: "correr", hours: [5, 22], feels: [27, 32], dryAir: [30, 20], rain: [30, 70] },
  { id: "bike", label: "Bicicleta", verb: "pedalar", hours: [5, 21], feels: [27, 32], dryAir: [30, 20], rain: [30, 60], wind: [25, 40] },
  { id: "walk", label: "Caminhada", verb: "caminhar", hours: [5, 22], feels: [32, 41], dryAir: [30, 12], rain: [50, 80] },
  { id: "dog", label: "Cachorro", verb: "passear", hours: [5, 22], feels: [27, 32], rain: [50, 80] },
  { id: "laundry", label: "Roupa", verb: "estender roupa", hours: [7, 17], rain: [20, 50], wind: [25, 40], dampAir: [80, 95] },
];

// Vento que pede cuidado em qualquer atividade ao ar livre: faixas dos avisos de vendaval do INMET.
const GALE = [40, 61], STORM_WIND = 100;

/** Sensação térmica pelo índice de calor da NOAA; abaixo de 26,7 °C é a própria temperatura. */
export function heatIndex(temperature, humidity) {
  if (temperature < 26.7 || !isNumber(humidity)) return temperature;
  const F = temperature * 1.8 + 32, H = humidity;
  const index = -42.379 + 2.04901523 * F + 10.14333127 * H - .22475541 * F * H - .00683783 * F * F - .05481717 * H * H
    + .00122874 * F * F * H + .00085282 * F * H * H - .00000199 * F * F * H * H;
  return Math.max(temperature - 1, (index - 32) / 1.8);
}

/** Hora da previsão pronta para as regras e para o desenho. Um valor ausente continua ausente (null). */
export function toSample(hour) {
  const known = isNumber(hour.temperature), chance = hour.rainChance ?? null, storm = STORM_CODES.includes(hour.code);
  return {
    known, clock: hour.clock, storm, temperature: hour.temperature ?? null, humidity: isNumber(hour.humidity) ? Math.round(hour.humidity) : null,
    rainChance: chance === null ? null : Math.round(chance), wind: isNumber(hour.wind) ? Math.round(hour.wind) : null,
    wet: storm || (chance ?? 0) >= 50 || RAIN_CODES.includes(hour.code), feels: known ? heatIndex(hour.temperature, hour.humidity) : null,
  };
}

// nota contínua de um fator: 0 a 1 boa, 1 a 2 com cuidado, 2 a 3 evite
function grade(value, [care, avoid], ideal) {
  const side = care > avoid ? -1 : 1, distance = (value - ideal) * side, first = (care - ideal) * side, second = (avoid - ideal) * side;
  if (distance < first) return Math.max(0, distance / first);
  if (distance < second) return 1 + (distance - first) / (second - first);
  return Math.min(2.95, 2 + (distance - second) / Math.max(6, second - first));
}

/** Nível de 0 (boa) a 3 (perigo). O pior fator decide. null = sem dados. */
export function evaluate(activity, sample) {
  if (!sample?.known) return null;
  if (sample.storm) return { level: 3, score: 3, reason: "Risco de trovoada" };
  if (sample.wind > STORM_WIND) return { level: 3, score: 3, reason: `Vento de ${sample.wind} km/h` };
  const factors = [
    [activity.feels, sample.feels, 14, `Sensação de ${Math.round(sample.feels)}°`],
    [activity.dryAir, sample.humidity, 100, `Ar seco, ${sample.humidity}%`],
    [activity.rain, sample.rainChance, 0, `Chuva de ${sample.rainChance}%`],
    [activity.wind || GALE, sample.wind, 0, `Vento de ${sample.wind} km/h`],
    [activity.dampAir, sample.humidity, 30, `Ar úmido, ${sample.humidity}%`],
  ].filter(([limits, value]) => limits && value !== null).map(([limits, value, ideal, reason]) => ({ score: grade(value, limits, ideal), reason }));
  const worst = factors.reduce((found, factor) => (factor.score > found.score ? factor : found), { score: 0, reason: "" });
  // já está chovendo nessa hora, mesmo com a chance baixa: nunca é "boa hora"
  if (sample.wet && worst.score < 1) return { level: 1, score: 1, reason: "Chuva prevista" };
  return { level: Math.min(2, Math.floor(worst.score)), ...worst };
}

/**
 * Melhor janela do dia, de 2 a 4 horas seguidas.
 * @param day as 24 horas do dia; @param from primeira hora que ainda vale (hoje, a hora atual)
 * @returns {{start, end, level}} ou null quando o dia não tem mais horário
 */
export function bestWindow(activity, day, from = 0) {
  const scores = day.map(sample => evaluate(activity, sample)), [open, close] = activity.hours, first = Math.max(open, from);
  let best = null;
  for (let hour = first; hour + 1 <= close; hour++) {
    const a = scores[hour], b = scores[hour + 1];
    if (!a || !b) continue;
    const cost = a.score + b.score + (a.level + b.level) * 4;
    if (!best || cost < best.cost - .02) best = { cost, start: hour, end: hour + 2 };
  }
  if (!best) return null;
  let { start, end } = best;
  const level = Math.max(scores[start].level, scores[start + 1].level);
  const fits = (hour, near) => scores[hour] && scores[hour].level <= level && scores[hour].score < scores[near].score + .25;
  while (end - start < 4 && end <= close && fits(end, start)) end++;
  while (end - start < 4 && start > first && fits(start - 1, end - 1)) start--;
  return { start, end, level };
}

/** @param tomorrow janela do dia seguinte, usada quando o dia não tem mais horário */
export const windowText = (window, tomorrow) => (window ? `${window.start}h às ${window.end}h` : tomorrow ? `Amanhã, ${tomorrow.start}h` : "Sem horário");

// ---- textos ----

/** Conselho mais importante da hora. Os cortes seguem avisos do INMET e recomendações da Defesa Civil. */
function advice({ storm, feels, wind, rainChance, wet, humidity, clock }, current) {
  if (storm) return [3, "Fique em lugar fechado e espere 30 minutos depois do último trovão."];
  if (feels >= 41) return [3, "Evite esforço e beba um copo de água por hora."];
  if (wind >= 40) return [2, "Cuidado com galhos e objetos soltos na rua."];
  if (feels >= 32) return [2, "Fique na sombra e deixe o exercício para mais tarde."];
  if (rainChance >= 60 || wet) return [2, "Saia de guarda-chuva ou espere a chuva passar."];
  if (humidity !== null && humidity <= 30) return [1, "Beba bastante água e evite exercício na rua das 11h às 15h."];
  if (rainChance >= 30) return [1, "Leve o guarda-chuva."];
  if (feels >= 27) return [1, "Leve água se for se exercitar."];
  return [0, clock < 6 || clock >= 19 ? "Noite tranquila para sair." : current ? "Aproveite para sair agora." : "Bom momento para sair."];
}

function laundryAdvice({ rainChance, wet, wind }, level, current) {
  if (wet) return "Espere a chuva passar.";
  if (wind >= 40) return "Prenda bem as roupas ou espere o vento passar.";
  if (rainChance >= 20) return "Pode chover, fique de olho no céu.";
  return level ? "" : current ? "Pode estender agora." : "Pode estender.";
}

/** Título e conselho da hora. O conselho sempre traz um dado do momento. */
export function describe(activity, sample, current = false) {
  const result = evaluate(activity, sample);
  if (!result) return { level: null, title: "Sem dados para esta hora", detail: "A previsão ainda não chegou para este horário." };
  const { level, reason } = result, title = [`Boa hora para ${activity.verb}`, "Dá, mas com cuidado", `Melhor não ${activity.verb}`, "Perigo: fique em casa"][level];
  let [weight, text] = advice(sample, current);
  if (activity.id === "laundry" && !sample.storm) text = laundryAdvice(sample, level, current);
  let detail = level === 0 ? text : weight && text ? `${reason}. ${text}` : `${reason}.`;
  if (!/\d/.test(detail)) detail = `Sensação de ${Math.round(sample.feels)}°. ${detail}`;
  return { level, title, detail };
}

// ---- medidas do painel: nota de 0 (confortável) a 3 (perigo) ----

function gauge(value, limits, ideal) {
  if (value === null) return 0;
  const marks = [ideal, ...limits], index = limits.findIndex(limit => value < limit);
  return index < 0 ? 2.95 : Math.max(0, index + (value - marks[index]) / (marks[index + 1] - marks[index]));
}

export function gauges(sample) {
  const { feels, humidity, rainChance, wind, storm } = sample, show = (value, unit) => (value === null ? "—" : `${Math.round(value)}${unit}`);
  return [
    { icon: "feels", label: "Sensação", value: show(feels, "°"), level: gauge(feels, [27, 32, 41], 14) },
    { icon: "humidity", label: "Umidade", value: show(humidity, "%"), level: gauge(humidity === null ? null : 100 - humidity, [70, 80, 88], 0) },
    { icon: "rain", label: "Chuva", value: show(rainChance, "%"), level: storm ? 3 : Math.min(2.6, gauge(rainChance, [30, 60, 100], 0)) },
    { icon: "wind", label: "Vento", value: show(wind, " km/h"), level: gauge(wind, [25, 40, 61], 0) },
  ];
}
