// Luz do sol e da lua: o astro no anel, o clarão na mesa e as sombras que ele projeta.
import { moonPhase } from "./weather.js";
import { TAU, halo, stars } from "./paint.js";

const MARKER = 22;
const SMEAR = 16;

function buffer(canvas, w, h) {
  const target = canvas || document.createElement("canvas"), width = Math.round(w), height = Math.round(h);
  if (target.width !== width || target.height !== height) { target.width = width; target.height = height; }
  return target;
}

/** Grão bem leve: evita faixas visíveis no degradê da luz. */
function grainTile() {
  const tile = document.createElement("canvas");
  tile.width = tile.height = 160;
  const g = tile.getContext("2d"), image = g.createImageData(160, 160);
  for (let i = 0; i < image.data.length; i += 4) {
    image.data[i] = image.data[i + 1] = image.data[i + 2] = Math.random() * 255;
    image.data[i + 3] = 5;
  }
  g.putImageData(image, 0, 0);
  return tile;
}

export class Light {
  night = undefined;
  plain = undefined;
  beam = null;
  moon = new Image();
  onShadow = () => {};
  #lastShadow = "";
  #cut = null;
  #shade = null;
  #grain = null;

  constructor(moonUrl, onLoad) {
    this.moon.addEventListener("load", onLoad);
    this.moon.src = moonUrl;
  }

  get moonReady() { return this.moon.complete && this.moon.naturalWidth > 0; }

  /**
   * Mesa, luz e sombras. Desenhada depois da frente, porque a sombra é o próprio desenho da frente borrado.
   * @param source {x, y} de onde vem a luz; @param shadow {dx, dy} direção e tamanho da sombra
   * @param clip recorte do que projeta sombra (null = nada projeta)
   * @param scale alcance da luz: menor no celular
   * @param plain nos Ajustes, um fundo liso cobre a mesa
   */
  drawTable(b, front, w, h, t, { dark, clock, moonlight, rain, source, shadow, clip, plain, scale }) {
    const still = !t, ease = (value, goal, rate) => (value === undefined || still ? goal : value + (goal - value) * rate);
    this.night = ease(this.night, dark ? 1 : 0, .08);
    this.plain = ease(this.plain, plain ? 1 : 0, .14);
    const night = this.night, clear = 1 - .6 * rain;
    b.globalAlpha = 1;
    b.fillStyle = "#e9eff8"; b.fillRect(0, 0, w, h);
    b.fillStyle = `rgba(9,16,36,${night})`; b.fillRect(0, 0, w, h);
    if (night > .3) stars(b, w, h, t, .55 * night);

    const goal = [source.x, source.y, shadow.dx, shadow.dy];
    this.beam = this.beam && !still ? this.beam.map((value, i) => value + (goal[i] - value) * .12) : goal;
    const [x, y, dx, dy] = this.beam;
    // perto do horizonte a luz é mais laranja; ao meio-dia, quase branca
    const low = Math.pow(1 - sunHeight(clock), 2), sun = 1 - moonlight;
    halo(b, x, y, 980 * scale, `255,${Math.round(212 - 52 * low)},${Math.round(122 - 44 * low)}`, (.95 - .35 * night) * sun * clear, 2.7);
    halo(b, x, y, 420 * scale, "255,240,200", (.8 - .3 * night) * sun * clear, 3);
    halo(b, x, y, 1050 * scale, "118,146,205", .6 * moonlight * clear, 3.4);
    halo(b, x, y, 430 * scale, "186,204,238", .55 * moonlight * clear, 3.2);
    this.#grain ??= grainTile();
    b.fillStyle = b.createPattern(this.#grain, "repeat"); b.fillRect(0, 0, w, h);

    this.#announce(dx, dy);
    if (clip) this.#castShadow(b, front, w, h, dx, dy, clip, clear);
    if (this.plain > .01) this.#plainBackground(b, w, h, t);
  }

  // botões e números usam a mesma direção de sombra, por variáveis de CSS
  #announce(dx, dy) {
    const value = `${Math.round(dx)}px,${Math.round(dy)}px`;
    if (value === this.#lastShadow) return;
    this.#lastShadow = value;
    this.onShadow(...value.split(","));
  }

  #castShadow(b, front, w, h, dx, dy, clip, clear) {
    const cut = this.#cut = buffer(this.#cut, w / 2, h / 2), shade = this.#shade = buffer(this.#shade, w / 2, h / 2);
    const a = cut.getContext("2d"), s = shade.getContext("2d");
    a.clearRect(0, 0, w, h); a.save(); a.beginPath();
    if (clip.radius) a.arc(clip.x / 2, clip.y / 2, clip.radius / 2, 0, TAU);
    else a.rect(clip.x / 2, clip.y / 2, clip.width / 2, clip.height / 2);
    a.clip(); a.drawImage(front, 0, 0, w / 2, h / 2); a.restore();
    s.globalCompositeOperation = "source-over"; s.clearRect(0, 0, w, h);
    for (let k = 1; k <= SMEAR; k++) s.drawImage(cut, dx / 2 * k / SMEAR, dy / 2 * k / SMEAR);
    s.globalCompositeOperation = "source-in"; s.fillStyle = this.night > .5 ? "#00020c" : "#1b3a72"; s.fillRect(0, 0, w, h);
    b.globalAlpha = (.15 + .2 * this.night) * (.45 + .55 * clear); b.drawImage(shade, 0, 0, w, h);
    b.globalAlpha = .07 + .12 * this.night; b.drawImage(shade, dx * .14, dy * .14, w, h);
    b.globalAlpha = 1;
  }

  #plainBackground(b, w, h, t) {
    const cover = (top, bottom, alpha) => {
      const gradient = b.createLinearGradient(0, 0, 0, h);
      gradient.addColorStop(0, top); gradient.addColorStop(1, bottom);
      b.globalAlpha = alpha; b.fillStyle = gradient; b.fillRect(0, 0, w, h);
    };
    cover("#f7faff", "#eaf1fb", this.plain);
    cover("#050a17", "#0d1a38", this.plain * this.night);
    b.globalAlpha = 1;
    if (this.night > .3) stars(b, w, h, t, .55 * this.night * this.plain);
  }

  /** Sol de dia, lua à noite. Na virada, a lua passa na frente do sol, como num eclipse. */
  drawMarker(g, t, { x, y, scale, angle, night, clock, date, rain }) {
    const size = MARKER * scale, eased = night * night * (3 - 2 * night), sun = Math.max(0, 1 - eased * 1.25), dim = 1 - .45 * rain;
    if (sun > .01) {
      const low = Math.pow(Math.min(1, Math.abs(clock + .5 - 12) / 6.5), 3) > .5;
      halo(g, x, y, size * (4.6 + Math.sin(t * .9) * .12), low ? "255,176,92" : "255,214,120", .85 * sun * dim, 4);
      const disc = g.createRadialGradient(x, y, 0, x, y, size * .86);
      disc.addColorStop(0, "#fffdf2"); disc.addColorStop(.55, low ? "#ffe3a6" : "#fff0b8"); disc.addColorStop(1, low ? "#ff9d3c" : "#ffc53d");
      g.globalAlpha = Math.min(1, sun * 3); g.fillStyle = disc;
      g.beginPath(); g.arc(x, y, size * .86, 0, TAU); g.fill(); g.globalAlpha = 1;
    }
    if (eased > .01) {
      const offset = (1 - eased) * size * 2.6, path = angle - Math.PI / 2;
      halo(g, x, y, size * 5.2, "206,219,244", .85 * eased * dim, 4.2);
      this.#drawMoon(g, x + Math.cos(path) * offset, y + Math.sin(path) * offset, size, Math.min(1, eased * 2.2), moonPhase(date, clock));
    }
  }

  /** Lua solta no céu de uma cena, com a fase real da data. */
  drawMoon(g, x, y, size, alpha, { date, clock }) {
    halo(g, x, y, size * 4.4, "206,219,244", .6 * alpha, 4);
    this.#drawMoon(g, x, y, size, alpha, moonPhase(date, clock));
  }

  // foto real com a sombra da fase; vista do hemisfério sul, a crescente acende pela esquerda
  #drawMoon(g, x, y, R, alpha, phase) {
    const bend = Math.cos(phase * TAU);
    g.save(); g.globalAlpha = alpha; g.translate(x, y);
    g.fillStyle = "#0b1430"; g.beginPath(); g.arc(0, 0, R * .98, 0, TAU); g.fill();
    if (this.moonReady) g.drawImage(this.moon, -R, -R, R * 2, R * 2);
    else { g.fillStyle = "#dfe4ee"; g.beginPath(); g.arc(0, 0, R, 0, TAU); g.fill(); }
    if (phase > .5) g.scale(-1, 1);
    g.fillStyle = "rgba(6,12,30,.86)"; g.beginPath();
    g.arc(0, 0, R * 1.01, -Math.PI / 2, Math.PI / 2);
    g.ellipse(0, 0, Math.abs(bend) * R * 1.01, R * 1.01, 0, Math.PI / 2, -Math.PI / 2, bend < 0);
    g.fill(); g.restore();
  }
}

/** 0 no nascer e no pôr, 1 no alto do céu. */
export const sunHeight = clock => Math.abs(Math.sin(Math.PI * (clock + .5 - 6) / 12));
