// Histórico: peças em pé sobre a mesa, uma por hora ou por dia. A luz vem da peça escolhida.
import { MEASURES } from "./weather.js";
import { TAU, YELLOW, font } from "./paint.js";
import { shortValue } from "./dial.js";

export class HistoryChart {
  levels = null;

  /** @param place faixa do gráfico na tela (layout.js) */
  axis(w, place, count) {
    const margin = place.side(count), gap = count > 1 ? (w - 2 * margin) / (count - 1) : 0;
    return { top: place.top, base: place.base, gap, x: i => (count > 1 ? margin + i * gap : w / 2) };
  }

  indexAt(w, place, count, x, y) {
    const axis = this.axis(w, place, count);
    if (!count || y < axis.top - 50 || y > place.labels + 30) return null;
    return Math.max(0, Math.min(count - 1, axis.gap ? Math.round((x - axis.x(0)) / axis.gap) : 0));
  }

  draw(g, w, place, { items, index, measure }, t, colors) {
    const { field } = MEASURES[measure], values = items.map(item => item[field] ?? null), known = values.filter(value => value !== null);
    if (!known.length) return;
    const warm = measure === "temperature", limits = items.map(item => item.limits?.[field] ?? null), all = warm ? [...known, ...limits.filter(Boolean).flat()] : known;
    const low = warm ? Math.min(...all) - 1 : 0, high = warm ? Math.max(...all) : 100, scale = value => (value - low) / (high - low || 1);
    const goal = values.map(value => value === null ? 0 : Math.max(.02, scale(value)));
    if (this.levels?.length !== goal.length) this.levels = goal.map(() => 0);
    this.levels = this.levels.map((level, i) => t ? level + (goal[i] - level) * .13 : goal[i]);

    const axis = this.axis(w, place, items.length), y = level => axis.base - level * (axis.base - axis.top);
    const width = items.length <= 7 ? place.wide : Math.min(22, axis.gap * .56);
    const inside = x => Math.max(28, Math.min(w - 28, x)); // o texto da ponta não sai da tela
    g.textAlign = "center"; g.textBaseline = "middle";
    items.forEach((item, i) => {
      const x = axis.x(i), on = i === index;
      g.font = font(600, on ? 16 : 14); g.fillStyle = on ? colors.ink : colors.muted;
      // com pouco espaço, só algumas datas aparecem, longe da escolhida
      const labeled = on || items.length <= 7 || place.every === 1 || (i % place.every === 0 && Math.abs(i - index) > 2);
      if (labeled) g.fillText(items.length > 24 && !on ? item.label.split("/")[0] : item.label, inside(x), place.labels);
      if (values[i] === null) return;
      g.fillStyle = on ? YELLOW : `rgb(${colors.blue})`;
      const top = this[`_${measure}`](g, { x, y: y(this.levels[i]), base: axis.base, width, on, t, i, value: values[i], limits: limits[i]?.map(value => y(scale(value))), colors });
      // com 30 barras estreitas, o valor escolhido já aparece grande acima do gráfico
      if (items.length <= 7 || (on && place.every === 1)) { g.font = font(600, on ? 19 : 15); g.fillStyle = colors.ink; g.fillText(shortValue(item, measure), inside(x), top - 20); }
    });
  }

  // cápsula da mínima à máxima, com a média marcada em branco
  _temperature(g, { x, y, base, width, on, limits, colors }) {
    if (!limits) { g.beginPath(); g.roundRect(x - width / 2, y, width, base - y, Math.min(width / 2, 6)); g.fill(); return y; }
    const [bottom, top] = limits, tall = Math.max(width, bottom - top);
    const gradient = g.createLinearGradient(0, top, 0, top + tall);
    gradient.addColorStop(0, YELLOW); gradient.addColorStop(.6, `rgb(${colors.blue})`);
    g.fillStyle = on ? YELLOW : gradient;
    g.beginPath(); g.roundRect(x - width / 2, top, width, tall, width / 2); g.fill();
    g.fillStyle = "#fff"; g.beginPath(); g.arc(x, y, width * .27, 0, TAU); g.fill();
    return top;
  }

  // coluna de água
  _humidity(g, { x, y, base, width, t, i }) {
    g.beginPath(); g.moveTo(x - width / 2, base);
    for (let d = 0; d <= width; d += 2) g.lineTo(x - width / 2 + d, y + Math.sin(d * .24 + t * 2 + i) * 2.4);
    g.lineTo(x + width / 2, base); g.fill();
    return y;
  }

  // gota: quanto maior a chance, maior e mais alta
  _rain(g, { x, y, width, value }) {
    const r = Math.max(width, 13) * (.28 + .42 * Math.sqrt(value / 100)), tip = y - r * 1.7;
    g.beginPath(); g.moveTo(x, tip);
    g.bezierCurveTo(x + r * .4, y - r * .8, x + r, y - r * .3, x + r, y + r * .2);
    g.arc(x, y + r * .2, r, 0, Math.PI);
    g.bezierCurveTo(x - r, y - r * .3, x - r * .4, y - r * .8, x, tip);
    g.fill();
    return tip;
  }
}
