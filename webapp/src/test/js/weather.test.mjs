// Rode com: node --test "webapp/src/test/js/*.test.mjs"
import assert from "node:assert/strict";
import test from "node:test";
import * as weather from "../../main/webapp/js/sundial/weather.js";

const now = { date: "2026-12-21", clock: 19, minute: 55 };
const hour = (key, values = {}) => ({ key, temperature: 20, humidity: 60, rainChance: 0, rainMm: 0, wind: 5, code: 0, ...values });
const day = (date, values = {}) => Array.from({ length: 24 }, (_, clock) => hour(weather.hourKey(date, clock), typeof values === "function" ? values(clock) : values));

test("usa o fuso da estação, não o do navegador", () => {
  const instant = new Date("2026-12-22T02:30:00Z");
  assert.deepEqual(weather.stationNow("America/Sao_Paulo", instant), { date: "2026-12-21", clock: 23, minute: 30 });
  assert.deepEqual(weather.stationNow("America/Manaus", instant), { date: "2026-12-21", clock: 22, minute: 30 });
  assert.equal(weather.stationNow("America/Sao_Paulo", new Date("2026-12-22T03:05:00Z")).clock, 0);
});

test("soma dias atravessando mês e ano", () => {
  assert.equal(weather.addDays("2026-12-31", 1), "2027-01-01");
  assert.equal(weather.addDays("2026-03-01", -1), "2026-02-28");
  assert.equal(weather.weekday("2026-12-23"), "Quarta");
});

test("valor ausente na API continua ausente, nunca vira zero", () => {
  const item = weather.fromHourlySummary({ dataHora: "2026-12-21T10:00:00", temperatura: null, umidadeRelativa: 0 });
  assert.equal(item.temperature, null);
  assert.equal(item.humidity, 0);
  assert.equal(weather.formatMeasure(item.temperature, "temperature"), "—");
});

test("ao juntar séries, a última vence mas um campo vazio não apaga valor", () => {
  const merged = weather.mergeHours([hour("2026-12-21T10", { temperature: 20, rainChance: 40 })], [hour("2026-12-21T10", { temperature: 22, rainChance: null })]);
  assert.equal(merged.get("2026-12-21T10").temperature, 22);
  assert.equal(merged.get("2026-12-21T10").rainChance, 40);
});

test("a hora atual usa a leitura da estação só quando ela é recente", () => {
  const hours = weather.mergeHours(day("2026-12-21"));
  const fresh = weather.fromReading({ dataHoraFonte: "2026-12-21T19:45:00", temperatura: 25.3 });
  const old = weather.fromReading({ dataHoraFonte: "2026-12-20T19:45:00", temperatura: 25.3 });
  assert.equal(weather.buildForecast(hours, now, fresh)[19].temperature, 25.3);
  assert.equal(weather.buildForecast(hours, now, fresh)[19].title, "Agora, 19h55");
  assert.equal(weather.buildForecast(hours, now, fresh)[18].temperature, 20);
  assert.equal(weather.buildForecast(hours, now, old)[19].temperature, 20);
});

test("a previsão só oferece os dias que têm dados", () => {
  const forecast = weather.buildForecast(weather.mergeHours(day("2026-12-21"), day("2026-12-22"), day("2026-12-23")), now);
  assert.equal(forecast.length, 72);
  assert.deepEqual(weather.forecastDays(forecast), ["Hoje", "Amanhã", "Qua 23"]);
  assert.equal(forecast[50].title, "Quarta, 23/12, 02h");
});

test("o histórico por dia usa mínima, máxima, soma da chuva e ignora horas futuras", () => {
  const today = day("2026-12-21", clock => ({ temperature: clock > 19 ? 99 : clock, rainMm: .5, rainChance: clock }));
  const [yesterday, current] = weather.buildHistory(weather.mergeHours(day("2026-12-20"), today), now, "7d");
  assert.equal(yesterday.label, "20/12");
  assert.deepEqual(current.limits.temperature, [0, 19]);
  assert.equal(current.rainMm, 10);
  assert.equal(current.rainChance, 19);
});

test("as últimas 24 horas terminam agora e começam ontem", () => {
  const list = weather.buildHistory(weather.mergeHours(day("2026-12-20"), day("2026-12-21")), now, "24h");
  assert.equal(list.length, 24);
  assert.equal(list[0].title, "Ontem, às 20h");
  assert.equal(list.at(-1).title, "Hoje, às 19h");
});

test("ícone e frase seguem o código do tempo e a chance de chuva", () => {
  assert.equal(weather.iconFor({ clock: 22, code: 0, rainChance: 0 }), "clear-night");
  assert.equal(weather.iconFor({ clock: 12, code: 3, rainChance: 10 }), "overcast-day");
  assert.equal(weather.iconFor({ clock: 12, code: 95, rainChance: 10 }), "thunderstorms-day-rain");
  assert.equal(weather.iconFor({ clock: 12, code: null, rainChance: 60 }), "overcast-day-rain");
  assert.equal(weather.phraseFor(hour("", { rainChance: 60 })), "Pode chover. Leve o guarda-chuva.");
  assert.equal(weather.phraseFor(hour("", { rainMm: 1 }), true), "Teve chuva nesta hora.");
});

test("níveis de vento seguem as faixas do INMET", () => {
  assert.equal(weather.windLevel(39).color, null);
  assert.equal(weather.windLevel(40).note, "perigo potencial");
  assert.equal(weather.windLevel(61).note, "perigo");
  assert.equal(weather.windLevel(101).note, "grande perigo");
});

test("fase da lua confere com a lua cheia de 24 de dezembro de 2026", () => {
  assert.ok(Math.abs(weather.moonPhase("2026-12-23", 22) - .5) < .03);
  const phase = weather.moonPhase("2026-12-09", 12);
  assert.ok(phase < .04 || phase > .96);
});

test("cidade só está pronta com histórico e previsão atualizados há menos de seis horas", () => {
  const instant = new Date("2026-12-23T17:00:00Z"); // 14h em São Paulo
  const recent = [{ atualizadoEm: "2026-12-23T13:59:58.123" }], old = [{ atualizadoEm: "2026-12-20T10:00:00" }];
  assert.equal(weather.isSynced(recent, recent, instant), true);
  assert.equal(weather.isSynced(recent, [], instant), false);
  assert.equal(weather.isSynced([], recent, instant), false);
  assert.equal(weather.isSynced(old, recent, instant), false);
  assert.equal(weather.isSynced([...old, ...recent], recent, instant), true); // dias antigos guardados não atrapalham
});
