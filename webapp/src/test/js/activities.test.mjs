import assert from "node:assert/strict";
import test from "node:test";
import { ACTIVITIES, bestWindow, describe, evaluate, gauges, heatIndex, toSample, windowText } from "../../main/webapp/js/sundial/activities/rules.js";
import { screenLayout, screenScale } from "../../main/webapp/js/sundial/layout.js";
import { routeOf, tabOf } from "../../main/webapp/js/sundial/view.js";

const activity = id => ACTIVITIES.find(item => item.id === id);
const sample = (values = {}) => toSample({ clock: 9, temperature: 22, humidity: 60, rainChance: 0, wind: 5, code: 0, ...values });
const day = values => Array.from({ length: 24 }, (_, clock) => sample({ clock, ...values(clock) }));

test("sensação térmica segue o índice de calor da NOAA e só vale no calor", () => {
  assert.equal(heatIndex(20, 90), 20);
  assert.ok(Math.abs(heatIndex(32.2, 70) - 41) < 1); // tabela da NOAA: 90 °F com 70% = 106 °F
});

test("tempo ameno é boa hora para todas as atividades", () => {
  for (const item of ACTIVITIES) assert.equal(evaluate(item, sample()).level, 0, item.id);
});

test("o pior fator decide o nível", () => {
  assert.equal(evaluate(activity("run"), sample({ humidity: 28 })).level, 1);
  assert.match(evaluate(activity("run"), sample({ humidity: 28, rainChance: 90 })).reason, /Chuva de 90%/);
  assert.equal(evaluate(activity("bike"), sample({ wind: 45 })).level, 2);
});

test("trovoada e vento acima de 100 km/h são perigo em qualquer atividade", () => {
  for (const item of ACTIVITIES) {
    assert.equal(evaluate(item, sample({ code: 95 })).level, 3, item.id);
    assert.equal(evaluate(item, sample({ wind: 113 })).level, 3, item.id);
    assert.ok(evaluate(item, sample({ wind: 70 })).level >= 2, item.id);
  }
});

test("chovendo nunca é boa hora, mesmo com chance baixa ou ausente", () => {
  for (const item of ACTIVITIES) assert.ok(evaluate(item, sample({ code: 63, rainChance: null })).level >= 1, item.id);
});

test("sem temperatura não inventa avaliação", () => {
  const empty = sample({ temperature: null, humidity: null, rainChance: null, wind: null });
  assert.equal(evaluate(activity("run"), empty), null);
  assert.equal(describe(activity("run"), empty).title, "Sem dados para esta hora");
  assert.deepEqual(gauges(empty).map(item => item.value), ["—", "—", "—", "—"]);
});

test("melhor horário tem de 2 a 4 horas e foge do calor", () => {
  const hot = day(clock => ({ temperature: clock >= 10 && clock <= 18 ? 36 : 21 })), window = bestWindow(activity("run"), hot);
  assert.ok(window.end - window.start >= 2 && window.end - window.start <= 4);
  assert.ok(window.end <= 10 || window.start > 18);
  assert.equal(window.level, 0);
});

test("hoje só vale a partir da hora atual; sem horário, mostra o de amanhã", () => {
  const mild = day(() => ({}));
  assert.ok(bestWindow(activity("walk"), mild, 15).start >= 15);
  assert.equal(bestWindow(activity("walk"), mild, 23), null);
  assert.equal(windowText(null, { start: 5, end: 8 }), "Amanhã, 5h");
  assert.equal(windowText(null, null), "Sem horário");
});

test("dia sem dados não tem melhor horário", () => {
  assert.equal(bestWindow(activity("run"), day(() => ({ temperature: null }))), null);
});

test("o conselho sempre traz um número do momento e só diz agora na hora atual", () => {
  for (const item of ACTIVITIES) {
    const now = describe(item, sample(), true), later = describe(item, sample());
    assert.match(now.detail, /\d/);
    assert.match(now.detail, /agora/);
    assert.doesNotMatch(later.detail, /agora/);
  }
  assert.doesNotMatch(describe(activity("laundry"), sample({ rainChance: 80 })).detail, /guarda-chuva/);
});

test("a aba tem endereço próprio", () => {
  assert.equal(routeOf("activities"), "/atividades");
  assert.equal(tabOf("/atividades"), "activities");
});

test("no computador, a cena mantém as medidas aprovadas", () => {
  const { stage } = screenLayout(1280, 820, { tab: "activities", measure: "temperature" });
  assert.deepEqual([stage.scene.x, stage.scene.y, stage.scene.width, stage.scene.height, stage.ruler.y], [278, 100, 954, 556, 752]);
});

test("no celular, a cena ocupa a tela toda e o personagem cabe entre os textos e a régua", () => {
  for (const [w, h] of [[360, 640], [375, 667], [390, 664], [390, 844], [412, 839], [430, 932], [768, 1024]]) {
    const scale = screenScale(w, h), width = w / scale, height = h / scale, { stage } = screenLayout(width, height, { tab: "activities", measure: "temperature" });
    assert.deepEqual([stage.scene.width, stage.scene.height], [width, height]);
    const ground = height - stage.lift, head = ground - 345 * stage.zoom;
    assert.ok(head > 170, `guarda-chuva sobre os textos em ${w}x${h}`);
    assert.ok(stage.ruler.y - 50 > ground, `régua sobre os pés em ${w}x${h}`);
    assert.ok(stage.yard >= 0);
  }
});
