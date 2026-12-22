// Junta as peças em uma cena: decide o que cada aba desenha e traduz cliques em horas ou dias.
import { palette, streakLegend } from "./paint.js";
import { Dial, Ruler, dialGeometry, hourAtPoint } from "./dial.js";
import { HistoryChart } from "./history-chart.js";
import { WindField } from "./wind-field.js";
import { Light, sunHeight } from "./light.js";

const CALM = 8; // km/h do vento de fundo nos Ajustes
const rainStrength = chance => (chance >= 25 ? Math.min(1, .35 + (chance - 25) / 60) : 0);

export class Scene {
  dial = new Dial();
  ruler = new Ruler();
  chart = new HistoryChart();
  field = new WindField();
  #rain = undefined;
  #skip = false;

  constructor(front, back, { moonUrl, onShadow, onReady }) {
    this.front = front;
    this.back = back;
    this.light = new Light(moonUrl, onReady);
    this.light.onShadow = onShadow;
  }

  get size() { return { w: this.front.clientWidth, h: this.front.clientHeight }; }

  /** @param t segundos de animação; 0 = quadro parado (movimento reduzido) */
  draw(t, model) {
    const { w, h } = this.size, ratio = Math.min(2, window.devicePixelRatio || 1);
    if (!w || !h) return;
    const width = Math.round(w * ratio), height = Math.round(h * ratio);
    if (this.front.width !== width || this.front.height !== height) { this.front.width = width; this.front.height = height; }
    if (this.back.width !== w || this.back.height !== h) { this.back.width = w; this.back.height = h; }
    const g = this.front.getContext("2d"), colors = palette(model.dark), hour = model.forecast[model.forecastIndex];
    g.setTransform(ratio, 0, 0, ratio, 0, 0); g.clearRect(0, 0, w, h);
    const current = model.tab === "history" ? model.history[model.historyIndex] : hour;
    const rain = rainStrength(current?.rainChance ?? 0);
    this.#rain = this.#rain === undefined || !t ? rain : this.#rain + (rain - this.#rain) * .07;

    const light = { dark: model.dark, rain: this.#rain, clock: current?.clock ?? 14, moonlight: 0, plain: false, clip: null, ...this[`_${model.tab}`](g, w, h, t, model, colors, hour) };
    // a mesa muda devagar: metade dos quadros basta
    this.#skip = Boolean(t) && !this.#skip;
    if (!this.#skip) this.light.drawTable(this.back.getContext("2d"), this.front, w, h, t, light);
    if (model.tab === "now" && model.measure !== "wind") {
      this.light.drawMarker(g, t, { ...this.dial.marker(dialGeometry(w, h)), angle: this.dial.angle, night: this.dial.night, clock: hour.clock, date: hour.date, rain: this.#rain });
    }
  }

  _now(g, w, h, t, model, colors, hour) {
    const geometry = dialGeometry(w, h), day = Math.floor(model.forecastIndex / 24), isNow = model.forecastIndex === model.nowIndex;
    const pointer = isNow ? hour.clock + model.minute / 60 : hour.clock + .5;
    if (model.measure === "wind") {
      // o vento ocupa a tela no lugar do anel; a luz continua seguindo a hora
      this.dial.follow(pointer, hour.clock, t);
      this.#wind(g, w, h, t, model.forecast, model.forecastIndex, model.nowIndex, colors);
      return { ...this.#fromDial(geometry, hour.clock), moonlight: this.dial.night };
    }
    this.dial.draw(g, geometry, {
      hours: model.forecast.slice(day * 24, day * 24 + 24), selected: hour.clock, measure: model.measure,
      pointer, pastUntil: day === 0 ? model.nowIndex : 0,
    }, t, colors);
    this.ruler.draw(g, w, h, { items: model.forecast, index: model.forecastIndex, nowIndex: model.nowIndex, measure: model.measure }, t, colors);
    return { ...this.#fromDial(geometry, hour.clock), moonlight: this.dial.night, clip: { x: geometry.cx, y: geometry.cy, radius: geometry.outer + 11 } };
  }

  _history(g, w, h, t, model, colors) {
    const { history: items, historyIndex: index, measure } = model;
    if (!items.length) return { source: { x: w / 2, y: h * .36 }, shadow: { dx: 0, dy: 34 } };
    const axis = this.chart.axis(w, h, items.length), x = axis.x(index), light = { source: { x, y: h * .36 }, shadow: { dx: (w / 2 - x) / (w / 2) * 92, dy: 34 } };
    if (measure === "wind") {
      this.#wind(g, w, h, t, items, index, -1, colors);
      return light;
    }
    this.chart.draw(g, w, h, { items, index, measure }, t, colors);
    return { ...light, clip: { x: 0, y: h * .52, width: w, height: h * .35 } };
  }

  #wind(g, w, h, t, items, index, nowIndex, colors) {
    this.field.draw(g, w, h, t, items[index].wind ?? 0, w / 2, h * .446, colors.blue, 1);
    this.ruler.draw(g, w, h, { items, index, nowIndex, measure: "wind" }, t, colors);
    streakLegend(g, w, h, t, colors);
  }

  _settings(g, w, h, t, model, colors, hour) {
    this.field.draw(g, w, h, t, CALM, w * .68, h * .42, colors.blue, .4);
    return { ...this.#fromDial(dialGeometry(w, h), hour.clock), moonlight: this.dial.night ?? 0, plain: true };
  }

  // sombra comprida perto do horizonte, curta com o sol ou a lua no alto
  #fromDial(geometry, clock) {
    const angle = this.dial.angle ?? -Math.PI / 2 + (clock + .5) * Math.PI / 12, length = 26 + 84 * Math.pow(1 - sunHeight(clock), 1.2);
    const x = Math.cos(angle), y = Math.sin(angle), reach = geometry.inner - 8;
    return { source: { x: geometry.cx + x * reach, y: geometry.cy + y * reach }, shadow: { dx: -x * length, dy: -y * length } };
  }

  /** Índice da hora ou do dia sob o cursor; null quando não há nada ali. */
  pick(x, y, clicked, model) {
    const { w, h } = this.size, history = model.tab === "history";
    if (history && model.measure !== "wind") return this.chart.indexAt(w, h, model.history.length, x, y);
    if (!history && model.measure !== "wind") {
      const clock = hourAtPoint(dialGeometry(w, h), x, y);
      if (clock !== null) return Math.floor(model.forecastIndex / 24) * 24 + clock;
    }
    const step = clicked ? this.ruler.stepAt(w, h, x, y) : null;
    return step === null ? null : (history ? model.historyIndex : model.forecastIndex) + step;
  }
}
