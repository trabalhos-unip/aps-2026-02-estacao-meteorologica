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

test("o ícone segue o código do tempo e a chance de chuva", () => {
  assert.equal(weather.iconFor({ clock: 22, code: 0, rainChance: 0 }), "clear-night");
  assert.equal(weather.iconFor({ clock: 12, code: 3, rainChance: 10 }), "overcast-day");
  assert.equal(weather.iconFor({ clock: 12, code: 95, rainChance: 10 }), "thunderstorms-day-rain");
  assert.equal(weather.iconFor({ clock: 12, code: null, rainChance: 60 }), "overcast-day-rain");
});

const summaryDay = (date, values = {}) => day(date, clock => ({ date, clock, ...(typeof values === "function" ? values(clock) : values) }));
const say = (values, offset, start) => weather.daySummary(summaryDay("2026-12-24", values), offset, start).map(part => part.text ?? part).join("");

test("a frase resume o dia e leva às horas citadas", () => {
  const values = clock => ({ temperature: clock === 14 ? 31 : 20, rainChance: clock >= 16 && clock < 19 ? 70 : 5 });
  assert.equal(say(values), "Sol e calor hoje, até 31° à tarde. Depois, chuva das 16h às 19h.");
  assert.deepEqual(weather.daySummary(summaryDay("2026-12-24", values)).filter(part => part.text).map(({ clock, kind }) => [clock, kind]), [[14, "heat"], [16, "rain"]]);
});

test("a frase de hoje não conta horas que já passaram", () => {
  const values = clock => ({ temperature: clock === 14 ? 31 : 30 - clock / 2, rainChance: clock === 16 ? 70 : 0 });
  assert.equal(say(values, 0, 20), "Céu limpo esta noite, com mínima de 19°.");
  assert.equal(say(values, 0, 23), "Céu limpo esta noite, com mínima de 19°.");
});

test("a frase diz o dia certo e varia com a chuva", () => {
  const rain = (start, end, code = 61) => clock => ({ temperature: clock === 13 ? 25 : 18, code: clock >= start && clock < end ? code : 2 });
  assert.equal(say(rain(0, 0), 1), "Sol entre nuvens amanhã, até 25° à tarde.");
  assert.equal(weather.daySummary(summaryDay("2026-12-26"), 2)[0], "Sol no sábado");
  assert.equal(weather.daySummary(summaryDay("2026-12-28"), 4)[0], "Sol na segunda");
  assert.equal(say(rain(0, 8)), "Sol entre nuvens hoje, até 25° à tarde. Chuva até as 8h.");
  assert.equal(say(rain(9, 11)), "Sol entre nuvens hoje, até 25° à tarde. Chuva das 9h às 11h.");
  assert.equal(say(rain(15, 16, 95)), "Sol entre nuvens hoje, até 25° à tarde. Depois, trovoada por volta das 15h.");
  assert.equal(say(rain(20, 24)), "Sol entre nuvens hoje, até 25° à tarde. Depois, chuva a partir das 20h.");
  assert.equal(say(rain(6, 19), 1), "Chuva amanhã, quase o dia todo, até 25° à tarde.");
  assert.equal(say(clock => ({ rainChance: clock === 8 || clock === 15 ? 60 : 0 })), "Sol hoje, até 20° de madrugada. Pancadas de chuva entre 8h e 16h.");
  assert.equal(say(clock => ({ temperature: clock === 13 ? 25 : 18, rainChance: clock === 15 ? 30 : 0 })), "Sol hoje, até 25° à tarde. Talvez garoa por volta das 15h.");
});

test("dia sem temperatura não inventa resumo", () => {
  assert.equal(say({ temperature: null }), "Sem dados para este dia.");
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
