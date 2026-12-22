// Peças de desenho compartilhadas pelo relógio, pelo histórico e pelo vento.
import { WIND_LEVELS, windLevel } from "./weather.js";

export const TAU = Math.PI * 2;
export const YELLOW = "#ffc53d";
const FAMILY = "Sora,sans-serif";
export const font = (weight, size) => `${weight} ${size}px ${FAMILY}`;

export function palette(dark) {
  return dark
    ? { dark, ink: "#f2f6ff", muted: "#b3c1dc", blue: "110,166,236", back: "#070d1c" }
    : { dark, ink: "#10223f", muted: "#51627e", blue: "28,102,201", back: "#f4f7fc" };
}

export const windColor = (speed, blue) => windLevel(speed).color || `rgb(${blue})`;

/** Luz com queda parecida com a real: forte no centro, com uma cauda longa e suave. */
export function halo(g, x, y, radius, rgb, strength, falloff) {
  if (strength <= .002) return;
  const gradient = g.createRadialGradient(x, y, 0, x, y, radius), floor = Math.exp(-falloff);
  for (let i = 0; i <= 16; i++) {
    const alpha = strength * (Math.exp(-falloff * i / 16) - floor) / (1 - floor);
    gradient.addColorStop(i / 16, `rgba(${rgb},${alpha.toFixed(4)})`);
  }
  g.fillStyle = gradient;
  g.fillRect(x - radius, y - radius, radius * 2, radius * 2);
}

export function stars(g, w, h, t, strength) {
  for (let i = 0; i < 150; i++) {
    const x = (i * 197.3) % w, y = (i * i * 7.7 + i * 61) % h;
    const glow = .25 + .55 * Math.abs(Math.sin(t * (.4 + (i % 7) * .12) + i));
    g.fillStyle = `rgba(255,255,255,${glow * strength})`;
    g.beginPath(); g.arc(x, y, i % 9 === 0 ? 1.8 : 1, 0, TAU); g.fill();
  }
  // de vez em quando, uma estrela cadente
  const c = t % 9;
  if (c > 0 && c < 1.1) {
    const x = w * .15 + c * w * .45, y = h * .08 + c * h * .16, trail = g.createLinearGradient(x - 130, y - 46, x, y);
    trail.addColorStop(0, "rgba(255,255,255,0)");
    trail.addColorStop(1, `rgba(255,255,255,${strength * (1.1 - c)})`);
    g.strokeStyle = trail; g.lineWidth = 2;
    g.beginPath(); g.moveTo(x - 130, y - 46); g.lineTo(x, y); g.stroke();
  }
}

const HEAT = [[0, [28, 102, 201]], [.45, [150, 194, 246]], [.62, [255, 236, 184]], [1, [255, 190, 46]]];

/** Do azul (mais frio do dia) ao amarelo (mais quente do dia). */
export function heatColor(value, low, high) {
  const u = (value - low) / (high - low || 1);
  let i = 0;
  while (i < HEAT.length - 2 && HEAT[i + 1][0] < u) i++;
  const [from, a] = HEAT[i], [to, b] = HEAT[i + 1], k = (u - from) / (to - from);
  return `rgb(${a.map((channel, j) => Math.round(channel + (b[j] - channel) * k)).join(",")})`;
}

export function dropPath(g, x, y, length, half) {
  g.beginPath();
  g.moveTo(x, y - length);
  g.quadraticCurveTo(x + half * 1.2, y - 2, x + half, y);
  g.arc(x, y, half, 0, Math.PI);
  g.quadraticCurveTo(x - half * 1.2, y - 2, x, y - length);
}

/** Bandeira presa em (x, y). Com pouco vento o pano cai; com muito vento estica e bate mais rápido. */
export function flag(g, x, y, length, height, speed, t, phase, blue) {
  const tight = Math.min(1, .3 + speed / 45), droop = (1 - tight) * 1.25;
  const swing = (1.5 + Math.min(5, speed * .07)) * length / 40, rate = 1.6 + Math.min(13, speed * .13);
  const top = [], bottom = [];
  for (let k = 0; k <= 12; k++) {
    const u = k / 12, wave = Math.sin(u * (4 + speed * .02) - t * rate + phase * 1.3) * swing * u;
    const px = x + u * length * Math.cos(droop) * (.72 + .28 * tight), py = y + u * length * Math.sin(droop) + wave;
    top.push([px, py]);
    bottom.push([px, py + height * (1 - u * .28)]);
  }
  g.beginPath(); g.moveTo(x, y);
  top.forEach(point => g.lineTo(...point));
  bottom.reverse().forEach(point => g.lineTo(...point));
  g.closePath();
  g.fillStyle = windColor(speed, blue); g.fill();
  // dobras do pano
  g.save(); g.clip();
  const folds = g.createLinearGradient(x, 0, x + length, 0), shift = (t * rate * .12 + phase * .2) % 1;
  for (let k = 0; k <= 4; k++) folds.addColorStop(k / 4, `rgba(255,255,255,${.16 + .14 * Math.sin((k / 4 - shift) * TAU)})`);
  g.fillStyle = folds; g.fillRect(x - 4, y - length, length * 1.4, length * 2.4);
  g.restore();
}

/** Legenda em coluna, com bandeiras: aba Agora. */
export function flagLegend(g, x, y, t, colors) {
  g.textBaseline = "middle"; g.textAlign = "left";
  WIND_LEVELS.forEach((level, i) => {
    const top = y + i * 36;
    g.strokeStyle = colors.muted; g.lineWidth = 2;
    g.beginPath(); g.moveTo(x, top - 11); g.lineTo(x, top + 13); g.stroke();
    flag(g, x, top - 11, 24, 12, level.sample, t, i, colors.blue);
    g.font = font(600, 13); g.fillStyle = colors.ink; g.fillText(level.label, x + 36, top - 7);
    g.font = font(400, 13); g.fillStyle = colors.muted; g.fillText(level.note, x + 36, top + 9);
  });
  g.textAlign = "center";
}

/** Legenda em linha, com riscos de ar: vento no Histórico. */
export function streakLegend(g, w, h, t, colors) {
  const y = h - 128;
  g.textBaseline = "middle"; g.textAlign = "left";
  WIND_LEVELS.forEach((level, i) => {
    const x = 48 + i * 186;
    g.strokeStyle = windColor(level.sample, colors.blue); g.lineWidth = 3; g.lineCap = "round";
    for (let k = -1; k <= 1; k++) {
      g.beginPath();
      for (let d = 0; d <= 24; d += 4) g.lineTo(x + d, y + k * (3 + i * 1.5) + Math.sin(d * .25 - t * (1.5 + i * 1.5)) * 1.6);
      g.stroke();
    }
    g.font = font(600, 13); g.fillStyle = colors.ink; g.fillText(level.label, x + 36, y - 8);
    g.font = font(400, 13); g.fillStyle = colors.muted; g.fillText(level.note, x + 36, y + 9);
  });
  g.fillText("Cores dos avisos do INMET. O azul é escolha nossa.", w - 392, y);
  g.textAlign = "center";
}
