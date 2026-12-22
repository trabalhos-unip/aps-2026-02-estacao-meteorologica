// Relógio de 24 horas (meia-noite no topo) e régua de rolagem.
import { formatNumber, isNight, MEASURES } from "./weather.js";
import { TAU, YELLOW, dropPath, flag, font, heatColor } from "./paint.js";

const RULER_STEP = 82;
const angleOf = hour => -Math.PI / 2 + hour * TAU / 24;

export const dialGeometry = (w, h) => ({ cx: w / 2, cy: h * .446, inner: 195, outer: 275 });

/** Hora do relógio sob o cursor, ou null fora do anel. */
export function hourAtPoint(geometry, x, y) {
  const { cx, cy, inner, outer } = geometry, distance = Math.hypot(x - cx, y - cy);
  if (distance <= inner - 14 || distance >= outer + 48) return null;
  return Math.floor(((Math.atan2(y - cy, x - cx) + Math.PI * 6.5) % TAU) / TAU * 24) % 24;
}

const shortValue = (item, measure) => {
  const value = item[MEASURES[measure].field] ?? null;
  if (value === null) return "—";
  return measure === "temperature" ? `${Math.round(value)}°` : measure === "wind" ? formatNumber(value) : `${Math.round(value)}%`;
};
export { shortValue };

export class Dial {
  lengths = null;
  angle = undefined;
  night = undefined;
  discNight = undefined;

  /**
   * @param hours as 24 horas do dia escolhido
   * @param selected hora escolhida (0 a 23)
   * @param pointer posição do sol/lua em horas, com fração (19,92 = 19h55)
   * @param pastUntil horas antes desta ficam apagadas (0 quando o dia não é hoje)
   */
  draw(g, geometry, { hours, selected, pointer, pastUntil, measure }, t, colors) {
    const { cx, cy, inner, outer } = geometry, width = outer - inner, still = !t;
    const values = hours.map(hour => hour[MEASURES[measure].field] ?? null), known = values.filter(value => value !== null);
    const low = measure === "temperature" ? Math.min(...known) : 0;
    const high = measure === "temperature" ? Math.max(...known) : measure === "wind" ? Math.max(...known, 8) : 100;
    // os comprimentos mudam com suavidade ao trocar de dia, cidade ou medida
    const goal = values.map(value => value === null ? 0 : measure === "temperature" ? .42 + .58 * (value - low) / (high - low || 1) : Math.max(.02, value / high));
    this.lengths ??= goal.map(() => .02);
    this.lengths = this.lengths.map((value, i) => still ? goal[i] : value + (goal[i] - value) * .14);

    this.#disc(g, cx, cy, inner - 8, colors.dark, still);
    const sector = (i, from, to, gap = .014) => {
      g.beginPath();
      g.arc(cx, cy, Math.max(from, to), angleOf(i) + gap, angleOf(i + 1) - gap);
      g.arc(cx, cy, from, angleOf(i + 1) - gap, angleOf(i) + gap, true);
      g.closePath();
    };
    const ring = { g, cx, cy, inner, outer, width, values, hours, selected, sector, t, colors, low, high, past: i => i < pastUntil };
    this[`_${measure}`](ring);
    g.globalAlpha = 1;
    this.#hourMarks(g, cx, cy, outer, colors);

    // o sol e a lua andam pelo caminho mais curto até a hora escolhida
    const target = angleOf(pointer);
    if (this.angle === undefined || still) this.angle = target;
    let delta = (target - this.angle) % TAU;
    if (delta > Math.PI) delta -= TAU;
    if (delta < -Math.PI) delta += TAU;
    this.angle += delta * .2;
    const night = isNight(selected) ? 1 : 0;
    this.night = this.night === undefined || still ? night : this.night + (night - this.night) * .042;
  }

  /** Centro do sol/lua na borda interna do anel. */
  marker({ cx, cy, inner }) {
    return { x: cx + Math.cos(this.angle) * (inner - 8), y: cy + Math.sin(this.angle) * (inner - 8) };
  }

  #disc(g, cx, cy, r, dark, still) {
    const goal = dark ? 1 : 0, angle = this.angle ?? -1.6, dx = Math.cos(angle) * r, dy = Math.sin(angle) * r;
    this.discNight = this.discNight === undefined || still ? goal : this.discNight + (goal - this.discNight) * .08;
    const shade = (lit, unlit) => {
      const gradient = g.createLinearGradient(cx + dx, cy + dy, cx - dx, cy - dy);
      gradient.addColorStop(0, lit); gradient.addColorStop(1, unlit);
      return gradient;
    };
    g.beginPath(); g.arc(cx, cy, r, 0, TAU);
    g.fillStyle = shade("#ffffff", "#e3ebf7"); g.fill();
    g.globalAlpha = this.discNight;
    g.fillStyle = shade("#2a3d68", "#0f1a35"); g.fill();
    g.globalAlpha = 1;
  }

  _temperature({ g, inner, width, values, selected, sector, past, low, high }) {
    values.forEach((value, i) => {
      if (value === null) return;
      const on = i === selected;
      g.globalAlpha = on ? 1 : past(i) ? .35 : .88;
      sector(i, inner, inner + width * this.lengths[i] + (on ? 10 : 0));
      g.fillStyle = heatColor(value, low, high); g.fill();
    });
  }

  // reservatório de água: a altura é a porcentagem
  _humidity({ g, cx, cy, inner, outer, width, selected, sector, t, colors }) {
    for (let i = 0; i < 24; i++) { sector(i, inner, outer); g.fillStyle = `rgba(${colors.blue},.1)`; g.fill(); }
    for (const [scale, alpha] of [[1, .35], [.86, .75]]) {
      g.beginPath();
      for (let d = 0; d <= 240; d++) {
        const angle = -Math.PI / 2 + d / 240 * TAU, position = (d / 10 - .5 + 24) % 24, i = Math.floor(position);
        const ease = (1 - Math.cos((position - i) * Math.PI)) / 2, level = this.lengths[i] * (1 - ease) + this.lengths[(i + 1) % 24] * ease;
        const r = inner + width * level * scale + Math.sin(angle * 14 + t * 1.8 * scale) * 2.6;
        g.lineTo(cx + Math.cos(angle) * r, cy + Math.sin(angle) * r);
      }
      g.arc(cx, cy, inner, Math.PI * 1.5, -Math.PI / 2, true);
      g.closePath();
      g.fillStyle = `rgba(${colors.blue},${alpha})`; g.fill("evenodd");
    }
    g.strokeStyle = colors.back; g.globalAlpha = .55; g.lineWidth = 1.5;
    for (let i = 0; i < 24; i++) {
      const x = Math.cos(angleOf(i)), y = Math.sin(angleOf(i));
      g.beginPath(); g.moveTo(cx + x * inner, cy + y * inner); g.lineTo(cx + x * outer, cy + y * outer); g.stroke();
    }
    g.globalAlpha = 1;
    sector(selected, inner, inner + width * this.lengths[selected]);
    g.fillStyle = YELLOW; g.fill();
  }

  // o preenchimento é a chance; as gotas aumentam com a chance e com os milímetros
  _rain({ g, cx, cy, inner, outer, width, values, hours, selected, sector, past, t, colors }) {
    values.forEach((value, i) => {
      const on = i === selected, dim = past(i) ? .45 : 1, fill = this.lengths[i], chance = value ?? 0;
      g.globalAlpha = past(i) ? .4 : 1;
      sector(i, inner, outer); g.fillStyle = `rgba(${colors.blue},.1)`; g.fill();
      sector(i, inner, inner + width * fill); g.fillStyle = on ? YELLOW : `rgba(${colors.blue},${.3 + .6 * fill})`; g.fill();
      if (chance < 25) return;
      const count = Math.min(9, Math.round(chance / 14 + (hours[i].rainMm ?? 0) * 1.2)) * 1.6;
      const middle = angleOf(i + .5), x0 = cx + Math.cos(middle) * (inner + outer) / 2, y0 = cy + Math.sin(middle) * (inner + outer) / 2, box = width * 1.25;
      const drops = color => {
        g.fillStyle = color;
        for (let d = 0; d < count; d++) {
          const fall = (t * .6 + d * .5698 + i * .173) % 1;
          dropPath(g, x0 - box / 2 + ((d * .7549 + i * .29) % 1) * box, y0 - box / 2 + fall * box, 9 + (d % 3) * 2, 1.9);
          g.fill();
        }
      };
      g.save(); sector(i, inner, outer); g.clip(); g.globalAlpha = .6 * dim; drops(`rgb(${colors.blue})`); g.restore();
      g.save(); sector(i, inner, inner + width * fill); g.clip(); g.globalAlpha = .9 * dim; drops(on ? "#10223f" : "#fff"); g.restore();
    });
  }

  // uma bandeira por hora, fincada no anel
  _wind({ g, cx, cy, inner, width, values, selected, past, t, colors }) {
    values.forEach((value, i) => {
      if (value === null) return;
      const on = i === selected, top = -inner - 28 - (width - 26) * this.lengths[i];
      g.save();
      g.translate(cx, cy); g.rotate(angleOf(i + .5) + Math.PI / 2);
      g.globalAlpha = past(i) ? .4 : 1;
      g.strokeStyle = on ? colors.ink : colors.muted; g.lineWidth = on ? 3.5 : 2; g.lineCap = "round";
      g.beginPath(); g.moveTo(-14, -inner); g.lineTo(-14, top); g.stroke();
      flag(g, -14, top, on ? 46 : 36, on ? 24 : 18, value, t, i, colors.blue);
      g.restore();
    });
  }

  #hourMarks(g, cx, cy, outer, colors) {
    g.textAlign = "center"; g.textBaseline = "middle"; g.font = font(600, 15);
    for (let i = 0; i < 24; i++) {
      const x = Math.cos(angleOf(i)), y = Math.sin(angleOf(i)), big = i % 3 === 0, end = outer + (big ? 20 : 17);
      g.strokeStyle = big ? colors.ink : colors.muted; g.globalAlpha = big ? .8 : .4; g.lineWidth = big ? 2 : 1;
      g.beginPath(); g.moveTo(cx + x * (outer + 13), cy + y * (outer + 13)); g.lineTo(cx + x * end, cy + y * end); g.stroke();
      g.globalAlpha = 1;
      if (big) { g.fillStyle = colors.ink; g.fillText(`${String(i).padStart(2, "0")}h`, cx + x * (outer + 38), cy + y * (outer + 33)); }
    }
  }
}

export class Ruler {
  position = undefined;
  total = 0;

  draw(g, w, h, { items, index, nowIndex, measure }, t, colors) {
    const y = h - 62, center = w / 2;
    if (this.position === undefined || !t || this.total !== items.length) { this.position = index; this.total = items.length; }
    this.position += (index - this.position) * .2;
    const reach = center / RULER_STEP + 1;
    const from = Math.max(0, Math.floor(this.position - reach)), to = Math.min(items.length - 1, Math.ceil(this.position + reach));
    g.textAlign = "center"; g.textBaseline = "middle";
    for (let i = from; i <= to; i++) {
      const x = center + (i - this.position) * RULER_STEP, near = Math.max(0, 1 - Math.abs(i - this.position)), on = near > .5;
      const fade = Math.max(0, 1 - Math.pow(Math.abs(x - center) / (center * .97), 2));
      g.globalAlpha = fade * (on ? 1 : .8);
      g.fillStyle = on ? colors.ink : colors.muted; g.font = font(on ? 600 : 400, Math.round(14 + near * 5));
      g.fillText(i === nowIndex ? "Agora" : items[i].label, x, y);
      g.fillStyle = colors.ink; g.font = font(600, Math.round(14 + near * 3));
      g.fillText(shortValue(items[i], measure), x, y + 27);
      g.fillStyle = on ? YELLOW : colors.muted;
      g.fillRect(x - (on ? 11 : 1), y - 24, on ? 22 : 2, on ? 4 : 8);
      if (i && items[i].date !== items[i - 1].date && items[i].clock === 0) {
        g.globalAlpha = fade * .4; g.fillStyle = colors.ink; g.fillRect(x - RULER_STEP / 2, y - 26, 1.5, 66);
      }
    }
    g.globalAlpha = 1;
  }

  /** Quantos itens andar ao clicar em x, ou null se o clique não foi na régua. */
  stepAt(w, h, x, y) {
    return Math.abs(y - (h - 62)) < 42 ? Math.round((x - w / 2) / RULER_STEP) : null;
  }
}
