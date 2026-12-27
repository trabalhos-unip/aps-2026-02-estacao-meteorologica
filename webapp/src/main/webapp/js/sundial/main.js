// Ponto de entrada: guarda o estado, busca os dados e liga os eventos ao desenho e aos textos.
import { alertasApi, estacaoApi } from "../api.js?v=20261223-10";
import {
  MEASURES, buildForecast, buildHistory, daySummary, forecastDays, formatMeasure, formatNumber, humidityText,
  iconFor, isNight, stationNow, summarize, windText,
} from "./weather.js";
import { loadReal, loadSimulated, loadStation } from "./source.js";
import { readPreferences, savePreferences } from "./preferences.js";
import { readChosenCity, saveChosenCity } from "./chosen-city.js";
import { setupCityDialog } from "./city-dialog.js";
import { isAndroid, setupInstall } from "./install.js";
import { setupAlerts } from "./alerts.js";
import { eraseDeviceData } from "./device-data.js";
import { Scene } from "./scene.js";
import { View, routeOf, tabOf } from "./view.js";
import { ACTIVITIES, bestWindow, describe, gauges, toSample, windowText } from "./activities/rules.js";

const ICONS = "/img/sundial";
const ROWS = 8;
const SCROLL_STEP = 80;
const SWIPE_STEP = 26;
const CITY_TIMEOUT = 30_000, CITY_POLL = 1000;
const PERIOD = { "24h": "nas últimas 24 horas", "7d": "nos últimos 7 dias", "30d": "nos últimos 30 dias" };
const wait = milliseconds => new Promise(resolve => setTimeout(resolve, milliseconds));

const state = {
  tab: tabOf(location.pathname), measure: "temperature", range: "7d", activity: "run",
  forecastIndex: null, historyIndex: null, // null = agora / dia mais recente
  page: 0, saved: readPreferences(), draft: readPreferences(),
  place: readChosenCity(), station: null, data: null, status: "loading",
};

const view = new View(document.querySelector("#app"));
let model = null, dirty = true, refreshTimer = 0, loading = null, citySwitch = 0;
const scene = new Scene(view.front, view.back, {
  moonUrl: `${ICONS}/moon.webp`, sunUrl: `${ICONS}/sun.webp`, rainUrl: "/video/rain.mp4", onShadow: (x, y) => view.shadow(x, y), onReady: () => { dirty = true; },
});

const install = setupInstall({
  onChange: () => render(),
  onInstalled: () => view.toast("Meteora instalado"),
  showGuide: () => view.guide.showModal(),
});

const alerts = setupAlerts({
  api: alertasApi,
  getPlace: () => state.station && { city: state.station.city, uf: state.station.state },
  onChange: () => render(),
  notify: message => view.toast(message),
  showGuide: () => view.guide.showModal(),
});

// ---- modelo: tudo que a tela mostra, calculado a partir dos dados e do estado ----

function buildModel() {
  if (!state.data) return null;
  const now = stationNow(state.station?.timeZone), { hours, reading } = state.data;
  const forecast = buildForecast(hours, now, reading), history = buildHistory(hours, now, state.range);
  return { now, forecast, history, nowIndex: now.clock, minute: now.minute, days: forecastDays(forecast) };
}

const clamp = (value, last) => Math.max(0, Math.min(last, value));
const forecastIndex = () => clamp(state.forecastIndex ?? model.nowIndex, model.forecast.length - 1);
const historyIndex = () => clamp(state.historyIndex ?? model.history.length - 1, model.history.length - 1);

function isDark(selected) {
  const { theme } = state.draft;
  // no automático, a tela escurece quando a hora escolhida é da noite
  return theme === "auto" ? isNight((selected ?? stationNow(state.station?.timeZone)).clock) : theme === "escuro";
}

function sceneModel() {
  const selected = state.tab === "history" ? model.history[historyIndex()] : model.forecast[forecastIndex()];
  return { ...model, tab: state.tab, measure: state.measure, activity: state.activity, dark: isDark(selected), forecastIndex: forecastIndex(), historyIndex: model.history.length ? historyIndex() : 0 };
}

// ---- textos ----

function detailText(item, history) {
  const { measure } = state, value = item[MEASURES[measure].field];
  if (measure === "rain") return `${formatNumber(item.rainMm)} mm de chuva`;
  const limits = item.limits?.[measure];
  if (limits) return `Mín. ${formatMeasure(limits[0], measure)}   Máx. ${formatMeasure(limits[1], measure)}`;
  if (history) return `Média de ${formatMeasure(summarize(model.history, measure).average, measure)}`;
  return measure === "temperature" ? `Umidade de ${formatMeasure(item.humidity, "humidity")}` : measure === "humidity" ? humidityText(value) : windText(value);
}

function render() {
  dirty = true;
  const { tab, measure, station } = state, now = tab === "now", history = tab === "history", settings = tab === "settings", activities = tab === "activities";
  model = buildModel();
  const list = history ? model?.history : model?.forecast, item = list?.length ? list[history ? historyIndex() : forecastIndex()] : null;
  const hasData = Boolean(model?.forecast.some(hour => hour.temperature !== null) || model?.history.length), ready = Boolean(item) && hasData;
  view.root.dataset.measure = measure;
  view.tab(tab);
  view.place();
  view.theme(isDark(item));
  view.show({
    data: ready && !settings && !activities, now: ready && now, activities: ready && activities, history, settings, install: install.available, ...alertFlags(),
    away: state.forecastIndex !== null, hasHistory: Boolean(model?.history.length), 
    sourceCredit: ready && !settings && state.saved.mode === "real", moonCredit: now && measure !== "wind",
    empty: !ready && !settings, canRetry: state.status !== "loading",
  });
  view.front.hidden = view.back.hidden = !ready && !settings; // sem dados, fica só a cor de fundo do tema
  view.text({
    place: station ? `${station.city}, ${station.state}` : "Escolher cidade",
    city: station ? station.city : "Escolher cidade", uf: station ? `, ${station.state}` : "",
    coordinates: station ? `Estação em ${formatNumber(station.latitude, 2)}, ${formatNumber(station.longitude, 2)}` : "Estação não encontrada",
    ...emptyText(history),
  });
  for (const name of ["interval", "mode", "theme"]) view.choose(name, state.draft[name]);
  view.choose("range", state.range);
  view.mark("alertKind", alerts.kinds);
  const { title, field, unit, digits } = MEASURES[measure];
  view.text({ historyTitle: `${title} ${PERIOD[state.range]}` });
  if (!ready) { view.text({ spread: "" }); return; }
  if (activities) { renderActivities(item); return; }

  const value = item[field] ?? null, wholeDegrees = measure === "temperature" && !history;
  view.image("icon", `${ICONS}/${measure === "humidity" ? "humidity" : measure === "wind" ? "wind" : iconFor(item)}.svg`);
  view.text({ measure: title, value: value === null ? "—" : formatNumber(value, wholeDegrees ? 0 : digits), unit: value === null ? "" : unit.trim(), moment: item.title, detail: detailText(item, history) });
  view.measures(Object.entries(MEASURES).map(([id, entry]) => ({ id, label: entry.label, icon: `${ICONS}/${entry.icon}.svg`, value: formatMeasure(item[entry.field], id) })));
  view.choose("measure", measure);

  if (now) {
    const day = Math.floor(forecastIndex() / 24), first = day * 24;
    view.phrase(daySummary(model.forecast.slice(first, first + 24), day, day ? 0 : model.nowIndex).map(part => (part.text ? { ...part, index: first + part.clock } : part)));
    view.choose("hour", forecastIndex());
    view.options("day", model.days);
    view.choose("day", day);
  }
  if (history) {
    const { average, min, max } = summarize(model.history, measure);
    view.text({ average: formatMeasure(average, measure), spread: average === null ? "" : `De ${formatMeasure(min, measure)} a ${formatMeasure(max, measure)}` });
  }
}

function alertFlags() {
  const { status } = alerts;
  return { alerts: status !== null, alertsOn: status === "on", alertsOff: status === "off" || status === "guide", alertsBlocked: status === "blocked", alertsPopup: status === "on" && isAndroid(navigator) };
}

function renderActivities(item) {
  const index = forecastIndex(), day = Math.floor(index / 24), isNow = index === model.nowIndex, sample = toSample(item);
  const best = (activity, offset) => bestWindow(activity, model.forecast.slice(offset * 24, offset * 24 + 24).map(toSample), offset ? 0 : model.nowIndex);
  const readings = gauges(sample), [feels, humidity, rain, wind] = readings;
  const { title, detail } = describe(ACTIVITIES.find(({ id }) => id === state.activity), sample, isNow);
  view.text({
    activityMoment: isNow ? `Agora, ${item.clock}h` : `${model.days[day]}, ${item.clock}h`, activityTitle: title, activityDetail: detail,
    activityGauges: readings.map(({ label, value }) => `${label} ${value}`).join(", "), dayName: model.days[day],
    feels: feels.value, humidity: humidity.value, rainChance: rain.value, wind: wind.value,
  });
  view.show({ rainFact: rain.level >= 1, windFact: wind.level >= 1 }); // no celular, só aparecem quando pesam na decisão
  view.activities(ACTIVITIES.map(activity => ({ id: activity.id, label: activity.label, time: windowText(best(activity, day), day === 0 && model.days.length > 1 ? best(activity, 1) : null) })));
  view.choose("activity", state.activity);
  view.enable({ previousDay: day > 0, nextDay: day < model.days.length - 1 });
}

function emptyText(history) {
  if (state.status === "loading") return { emptyTitle: "Buscando os dados da estação…", emptyDetail: "" };
  if (state.status === "error") return { emptyTitle: "Não foi possível carregar os dados", emptyDetail: state.error };
  return {
    emptyTitle: history ? "Ainda não há histórico para este período" : "Ainda não há dados desta cidade",
    emptyDetail: "Os dados aparecem aqui assim que o coletor gravar a primeira consulta.",
  };
}

function renderTable() {
  const rows = [...model.history].reverse(), pages = Math.max(1, Math.ceil(rows.length / ROWS));
  state.page = clamp(state.page, pages - 1);
  view.table(rows.slice(state.page * ROWS, (state.page + 1) * ROWS).map(item => [
    item.clock === undefined ? item.label : item.title, formatNumber(item.temperature), formatNumber(item.humidity, 0), formatNumber(item.rainMm), formatNumber(item.wind),
  ]), state.page, pages);
}

// ---- dados ----

/** Devolve true quando os dados na tela são os que acabaram de chegar. */
async function load() {
  // uma busca por vez: quem pedir durante a busca recebe a mesma resposta
  loading ??= (async () => {
    const { mode } = state.saved;
    try {
      const station = await loadStation(state.place).catch(error => { if (mode === "real") throw error; return state.station; });
      const data = mode === "simulado" ? loadSimulated(station) : await loadReal(station);
      if (mode !== state.saved.mode) return false;
      state.station = station; state.data = data; state.status = "ready";
      return true;
    } catch (error) {
      // mantém na tela os últimos dados bons
      if (state.data) view.toast("Não foi possível atualizar. Mostrando os últimos dados.");
      else { state.status = "error"; state.error = error.message; }
      return false;
    }
  })().finally(() => { loading = null; render(); });
  return loading;
}

async function reload() {
  await loading;
  return load();
}

function scheduleRefresh() {
  clearInterval(refreshTimer);
  refreshTimer = setInterval(() => { if (!document.hidden) void load(); }, Number(state.saved.interval) * 1000);
}

/**
 * O coletor percebe em alguns segundos que a cidade foi aberta; insiste até histórico e previsão chegarem atualizados.
 * Cidade já usada aparece na hora com o que está salvo, e os dias que faltam entram em seguida.
 */
async function loadUntilSynced() {
  const current = citySwitch, limit = Date.now() + CITY_TIMEOUT;
  do {
    const loaded = await load();
    if (current !== citySwitch) return;
    if (!loaded || state.data.synced) break;
    if (!state.data.hours.size) { state.status = "loading"; render(); }
    await wait(CITY_POLL);
    if (current !== citySwitch) return;
  } while (Date.now() < limit);
  if (state.status === "loading") { state.status = "ready"; render(); }
}

async function changeCity(city, uf) {
  const current = ++citySwitch; // se a pessoa escolher outra cidade no meio, esta troca para de insistir
  view.toast(`Buscando os dados de ${city}…`);
  let station;
  try {
    station = await estacaoApi.selecionar(city, uf);
  } catch (error) { view.toast(error.message); return; }
  await loading;
  if (current !== citySwitch) return;
  const place = { city: station.cidade, uf: station.estado };
  saveChosenCity(place); // só neste navegador
  Object.assign(state, { place, forecastIndex: null, historyIndex: null, page: 0, data: null, status: "loading" });
  render();
  await loadUntilSynced();
  if (current !== citySwitch) return;
  void alerts.sync();
  if (state.data?.hours.size) view.toast(`Agora mostrando ${city}.`);
}

// ---- interação ----

function select(index) {
  if (!model || index === null) return;
  const history = state.tab === "history", last = (history ? model.history : model.forecast).length - 1;
  if (last < 0) return;
  const next = clamp(index, last);
  if (next === (history ? historyIndex() : forecastIndex())) return;
  if (history) state.historyIndex = next === last ? null : next;
  else state.forecastIndex = next === model.nowIndex ? null : next;
  render();
}
const step = amount => { if (model) select((state.tab === "history" ? historyIndex() : forecastIndex()) + amount); };
const canScroll = () => state.tab !== "settings" && !view.dialogOpen;

function goTo(tab, push = true) {
  if (tab === state.tab) return;
  if (push) history.pushState({}, "", routeOf(tab));
  if (state.tab === "settings") state.draft = { ...state.saved }; // saiu sem salvar
  Object.assign(state, { tab, historyIndex: null, page: 0 });
  render();
}

/** Se o servidor não apagar o cadastro dos alertas, nada é apagado aqui: sem o endereço, não daria para tentar de novo. */
async function eraseEverything() {
  view.erase.close();
  if (!await alerts.erase()) return; // o próprio módulo já mostrou o motivo
  if (!eraseDeviceData()) { view.toast("Este navegador não permitiu apagar os dados."); return; }
  view.toast("Dados apagados deste aparelho");
  setTimeout(() => location.reload(), 1500); // recomeça sem nada na memória da página
}

const openCities = setupCityDialog(view.cities, changeCity, () => state.station && { city: state.station.city, uf: state.station.state });
const actions = {
  city: openCities,
  install: () => void install.start(),
  alertsOn: () => void alerts.turnOn(),
  alertsTest: () => void alerts.sendTest(),
  alertsOff: () => void alerts.turnOff(),
  alertsPopup: () => view.popupGuide.showModal(),
  erase: () => view.erase.showModal(),
  eraseConfirm: () => void eraseEverything(),
  now: () => { state.forecastIndex = null; render(); },
  previousDay: () => step(-24),
  nextDay: () => step(24),
  table: () => { state.page = 0; renderTable(); view.records.showModal(); },
  retry: () => { state.status = "loading"; render(); void load(); },
  save: () => {
    const changedMode = state.saved.mode !== state.draft.mode;
    if (!savePreferences(state.draft)) { view.toast("Este navegador não permitiu guardar os ajustes."); return; }
    state.saved = { ...state.draft };
    scheduleRefresh();
    if (changedMode) void reload();
    view.toast("Ajustes salvos");
  },
};
const choices = {
  alertKind: value => void alerts.toggle(value),
  measure: value => { state.measure = value; },
  activity: value => { state.activity = value; },
  day: value => { const day = Number(value); state.forecastIndex = day === 0 ? null : day * 24 + forecastIndex() % 24; },
  hour: value => { state.forecastIndex = Number(value) === model.nowIndex ? null : Number(value); }, // trecho da frase do dia
  range: value => { Object.assign(state, { range: value, historyIndex: null, page: 0 }); },
  interval: value => { state.draft.interval = value; },
  mode: value => { state.draft.mode = value; },
  theme: value => { state.draft.theme = value; },
};

view.root.addEventListener("click", event => {
  const target = event.target.closest("button, a");
  if (!target) return;
  if (target.dataset.tab) {
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.button !== 0) return;
    event.preventDefault(); goTo(target.dataset.tab);
  } else if (target.dataset.action) actions[target.dataset.action]();
  else if (target.dataset.page) { state.page += Number(target.dataset.page); renderTable(); }
  else if (target.dataset.value !== undefined) { choices[target.closest("[data-chips]").dataset.chips](target.dataset.value); render(); }
});

function point(event, clicked) {
  if (!model || !canScroll()) return;
  const box = view.front.getBoundingClientRect(), scale = view.front.clientWidth / box.width;
  select(scene.pick((event.clientX - box.left) * scale, (event.clientY - box.top) * scale, clicked, sceneModel()));
}
view.front.addEventListener("mousemove", event => point(event, false));
view.front.addEventListener("click", event => point(event, true));
view.front.addEventListener("keydown", event => {
  const amount = { ArrowLeft: -1, ArrowUp: -1, ArrowRight: 1, ArrowDown: 1, PageUp: -3, PageDown: 3 }[event.key];
  if (amount && canScroll()) { event.preventDefault(); step(amount); }
});

let scrolled = 0, touch = null;
view.root.addEventListener("wheel", event => {
  if (event.ctrlKey || !canScroll()) return; // Ctrl + rolagem continua sendo o zoom do navegador
  event.preventDefault();
  const delta = Math.abs(event.deltaY) >= Math.abs(event.deltaX) ? event.deltaY : event.deltaX;
  scrolled += delta * (event.deltaMode === 1 ? 33 : 1);
  const amount = Math.trunc(scrolled / SCROLL_STEP);
  if (amount) { scrolled = 0; step(Math.max(-3, Math.min(3, amount))); }
}, { passive: false });
view.front.addEventListener("touchstart", event => { touch = [event.touches[0].clientX, event.touches[0].clientY]; }, { passive: true });
view.front.addEventListener("touchmove", event => {
  if (!touch || !canScroll() || event.touches.length > 1) return;
  event.preventDefault();
  const { clientX, clientY } = event.touches[0], dx = touch[0] - clientX, dy = touch[1] - clientY, delta = Math.abs(dx) > Math.abs(dy) ? dx : dy;
  const amount = Math.trunc(delta / SWIPE_STEP);
  if (amount) { touch = [clientX, clientY]; step(amount); }
}, { passive: false });

window.addEventListener("popstate", () => goTo(tabOf(location.pathname), false));
window.addEventListener("resize", () => { dirty = true; });
document.addEventListener("visibilitychange", () => { if (!document.hidden) void loadUntilSynced(); });
// o relógio anda sozinho, mesmo quando a atualização dos dados é mais espaçada
setInterval(() => { if (state.data && !document.hidden) render(); }, 30_000);

// ---- animação ----

const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");
function frame(time) {
  requestAnimationFrame(frame);
  if (!model || view.front.hidden) return;
  if (reducedMotion.matches) {
    // sem animação: só redesenha quando algo muda
    if (dirty) { dirty = false; scene.draw(0, sceneModel()); }
    return;
  }
  scene.draw(time / 1000, sceneModel());
}

render();
scheduleRefresh();
requestAnimationFrame(frame);
void Promise.all([alerts.load(), loadUntilSynced()]).then(() => alerts.sync());
