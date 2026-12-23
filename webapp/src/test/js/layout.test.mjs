import assert from "node:assert/strict";
import test from "node:test";
import { isPhone, screenLayout, screenScale } from "../../main/webapp/js/sundial/layout.js";
import { hourAtPoint } from "../../main/webapp/js/sundial/dial.js";

const PHONES = [[320, 568], [375, 553], [360, 640], [390, 664], [412, 839], [430, 932], [768, 1024]];
const base = ([width, height]) => { const scale = screenScale(width, height); return [width / scale, height / scale]; };

test("celular e tablet em pé usam o desenho de celular; computador e tela deitada, não", () => {
  for (const [w, h] of PHONES) assert.equal(isPhone(w, h), true);
  for (const [w, h] of [[1280, 820], [1366, 650], [1920, 1080], [844, 390]]) assert.equal(isPhone(w, h), false);
});

test("no computador, o relógio continua com as medidas aprovadas", () => {
  const { dial, ruler } = screenLayout(1280, 820, { tab: "now", measure: "temperature" });
  assert.deepEqual([dial.cx, dial.inner, dial.outer, ruler.y, ruler.step], [640, 184, 260, 758, 82]);
  assert.ok(dial.cy - dial.outer - dial.labels[1] - 8 >= 88, "a 00h fica abaixo da barra de navegação");
});

test("no celular, o relógio cabe entre os dias, a régua e as bordas", () => {
  for (const phone of PHONES) {
    const [w, h] = base(phone), { dial, ruler } = screenLayout(w, h, { tab: "now", measure: "temperature" });
    const reach = dial.outer + dial.labels[0];
    assert.ok(dial.cx - reach >= 12, `lados em ${phone}`);
    assert.ok(dial.cy - dial.outer - dial.labels[1] >= 170, `topo em ${phone}`);
    assert.ok(dial.cy + dial.outer + dial.labels[1] <= (ruler.visible ? ruler.y - 24 : h - 86), `base em ${phone}`);
    assert.ok(dial.inner >= 88, `centro em ${phone}`);
  }
});

test("no celular, tocar no anel escolhe a hora", () => {
  const { dial } = screenLayout(390, 664, { tab: "now", measure: "rain" }), middle = (dial.inner + dial.outer) / 2;
  assert.equal(hourAtPoint(dial, dial.cx + 4, dial.cy - middle), 0);
  assert.equal(hourAtPoint(dial, dial.cx + middle, dial.cy + 4), 6);
  assert.equal(hourAtPoint(dial, dial.cx, dial.cy), null);
});

test("no celular, vento e gráfico ficam abaixo dos textos e acima das medidas", () => {
  for (const phone of PHONES) {
    const [w, h] = base(phone), wind = screenLayout(w, h, { tab: "now", measure: "wind" }), history = screenLayout(w, h, { tab: "history", measure: "temperature" });
    assert.ok(wind.center.y - 75 >= 170 && wind.center.y + 75 <= wind.legend.y, `vento em ${phone}`);
    assert.ok(wind.legend.noteY < (wind.ruler.visible ? wind.ruler.y - 24 : h - 86), `legenda em ${phone}`);
    assert.ok(history.chart.top > history.center.y + 80 && history.chart.base - history.chart.top >= 90, `gráfico em ${phone}`);
  }
});
