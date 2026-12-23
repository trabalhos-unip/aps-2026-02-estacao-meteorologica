// Aba Atividades: a janela com o lugar da atividade, o personagem, as medidas por cima e a régua com o melhor horário.
import { isNight } from "../weather.js";
import { YELLOW, font } from "../paint.js";
import { ACTIVITIES, bestWindow, evaluate, gauges, toSample } from "./rules.js";
import { Character } from "./character.js";

const PLACES = ["street", "lake", "square", "park", "yard"];
const LAUNDRY = 4, DOG = 3;
const GROUND = 606; // altura do chão nas coordenadas da cena
const YARD = { figure: 436, basket: 378, width: 902 };
const FRAME = 24; // ms entre quadros: a animação foi calibrada para cerca de 40 por segundo
const SKY = { // topo, meio e horizonte: [dia, amanhecer e pôr do sol, noite, chuva]
  0: [[44, 112, 196], [52, 82, 150], [8, 16, 42], [66, 84, 116]],
  .6: [[104, 170, 234], [176, 142, 160], [20, 36, 80], [106, 124, 154]],
  1: [[198, 228, 250], [252, 198, 140], [48, 70, 126], [152, 168, 190]],
};
const blend = (a, b, amount) => a.map((value, i) => Math.round(value + (b[i] - value) * amount));
const media = (tag, source) => Object.assign(document.createElement(tag), { src: source });

export class ActivityStage extends Character {
  activity = 0;
  #source = null; // previsão que gerou os dados abaixo
  #samples = [];
  #windows = new Map();
  #last = 0;
  #shown = undefined;
  #previous = 0;
  #reveal = 1;
  #rainVideo = null;

  /** @param drawMoon desenha a lua com a fase real (light.js) */
  constructor({ sunUrl, rainUrl, drawMoon, onReady }) {
    super();
    this.sunFile = media("img", sunUrl);
    this.sunFile.addEventListener("load", onReady);
    this.rainUrl = rainUrl;
    this.drawMoon = drawMoon;
  }

  get sunImage() { return this.sunFile.complete && this.sunFile.naturalWidth ? this.sunFile : null; }

  /** true quando já passou tempo suficiente para um novo quadro. */
  due(t) {
    const time = t * 1000;
    if (t && time - this.#last < FRAME && time >= this.#last) return false;
    this.#last = time;
    return true;
  }

  /** Para o vídeo da chuva quando a aba sai da tela. */
  pause() { if (this.#rainVideo && !this.#rainVideo.paused) this.#rainVideo.pause(); }

  #read(model) {
    if (this.#source !== model.forecast) {
      this.#source = model.forecast;
      this.#samples = model.forecast.map(toSample);
      this.#windows.clear();
    }
    return this.#samples;
  }

  #window(activity, day, nowIndex) {
    const key = `${activity}-${day}-${nowIndex}`;
    if (!this.#windows.has(key)) this.#windows.set(key, bestWindow(ACTIVITIES[activity], this.#samples.slice(day * 24, day * 24 + 24), day ? 0 : nowIndex));
    return this.#windows.get(key);
  }

  draw(g, w, h, t, ratio, layout, model, colors) {
    const samples = this.#read(model), hour = model.forecast[model.forecastIndex];
    // sem dados, a cena continua com um tempo neutro e os textos avisam
    const sample = { ...samples[model.forecastIndex] }, { known } = sample;
    if (!known) Object.assign(sample, { temperature: 22, feels: 22 });
    const weather = { ...sample, humidity: sample.humidity ?? 60, rainChance: sample.rainChance ?? 0, wind: sample.wind ?? 6 };
    this.still = !t; this.pixelScale = ratio; this.frame++;
    this.activity = ACTIVITIES.findIndex(({ id }) => id === model.activity);
    const level = evaluate(ACTIVITIES[this.activity], samples[model.forecastIndex])?.level ?? 1;
    this.night = this.ease("night", isNight(hour.clock) ? 1 : 0, .08);
    this.chrome = this.ease("chrome", model.dark ? 1 : 0, .08);
    this.readSky(weather, this.activity);
    const light = this.#light(hour.clock);
    this.#scene(g, layout, weather, level, light, hour, t, w);
    if (layout.bleed) {
      this.#shade(g, w, h);
      this.#simpleRuler(g, w, layout.ruler, model);
    } else {
      this.#gauges(g, layout.gauges, gauges(samples[model.forecastIndex]), t);
      this.#ruler(g, w, layout.ruler, model, samples, colors);
    }
    if (this.frame % 60 === 0) this.releaseLayers();
  }

  // de onde vem a luz: para os lados perto do nascer e do pôr, de cima ao meio-dia
  #light(clock) {
    const hour = this.ease("clock", clock, .09), night = hour < 6 || hour >= 19;
    const path = night ? (hour >= 19 ? hour - 19 : hour + 5) / 11 : (hour - 6) / 13;
    return { path, rise: Math.sin(Math.PI * path) * 32, dx: -(path - .5) * 70, dy: 16 + Math.abs(path - .5) * 34 };
  }

  #scene(g, layout, weather, level, light, hour, t, w) {
    const { scene } = layout, zoom = layout.zoom * this.ease("yardZoom", this.activity === LAUNDRY ? layout.yardZoom : 1, .08), dusk = this.ease("dusk", [5, 6, 17, 18].includes(hour.clock) ? 1 : 0, .07), rain = this.ease("rain", weather.wet ? 1 : 0, .06);
    const width = scene.width / zoom, height = scene.height / zoom, top = GROUND + layout.lift / zoom - height, view = [0, top, width, height], radius = scene.radius / zoom;
    const outer = this.pixelScale;
    this.center = (layout.figure - scene.x) / zoom;
    this.reach = Math.max(760, width);
    g.save();
    g.translate(scene.x, scene.y); g.scale(zoom, zoom); g.translate(0, -top);
    if (!layout.bleed) this.dropShadow(g, 40, light.dx * .6, 20, this.chrome > .5 ? "rgba(0,2,12,.55)" : "rgba(24,52,104,.28)");
    g.fillStyle = this.chrome > .5 ? "#17233f" : "#fff";
    g.beginPath(); g.roundRect(...view, radius); g.fill(); this.clearShadow(g);
    this.pixelScale = outer * zoom;
    g.beginPath(); g.roundRect(...view, radius); g.clip();

    const gradient = g.createLinearGradient(0, top, 0, 500);
    for (const [stop, [day, twilight, night, wet]] of Object.entries(SKY)) {
      gradient.addColorStop(Number(stop), `rgb(${blend(blend(blend(day, twilight, dusk), wet, rain * .8), night, this.night).join(",")})`);
    }
    const sky = () => {
      g.fillStyle = gradient; g.fillRect(...view);
      if (this.night > .3) this.stars(g, [0, top, width, 390], t, this.night * .8);
      const { sun } = layout, x = (sun.x + (light.path - .5) * 500 * sun.drift - scene.x) / zoom, y = (sun.y + (18 - light.rise) * .4 - scene.y) / zoom + top, size = sun.size / zoom;
      if (this.night < .5) this.sun(g, x, y, size, (1 - rain) * (1 - this.night * 2));
      else if (rain < .98) this.drawMoon(g, x, y, size * .92, (1 - rain) * (this.night * 2 - 1), hour);
      this.clouds(g, view, 230, (.5 + .4 * this.sky.cloudy) * (1 - rain * .5));
      this.stormClouds(g, view, Math.max(rain, this.sky.cloudy * .35));
      this.lightning(g, view, t);
      this.mountains(g, view, 484);
    };
    sky();
    this.#place(g, view, sky, width, layout.yard, t);
    this.wetGround(g, view, this.activity, t);
    this.fog(g, view, t);
    const laundry = this.activity === LAUNDRY;
    if (laundry) this.basket(g, YARD.basket - layout.yard, 584);
    this.#rain(g, view, weather);
    this.walk(g, laundry ? YARD.figure - layout.yard : this.center - (this.activity === DOG ? 50 : 0), laundry ? 574 : this.FEET, 1, light, t, weather, level);
    this.leaves(g, view, t);
    this.pixelScale = outer;
    g.restore();
  }

  // ao trocar de atividade, o lugar novo abre em círculo a partir do personagem
  #place(g, view, sky, width, yard, t) {
    if (this.#shown === undefined) this.#shown = this.activity;
    if (this.#shown !== this.activity) { this.#previous = this.#shown; this.#shown = this.activity; this.#reveal = this.still ? 1 : 0; }
    this.#reveal = Math.min(1, this.#reveal + .035);
    if (this.#reveal < 1) {
      this.#paintPlace(g, view, this.#previous, yard, t);
      g.save(); g.beginPath();
      g.arc(this.center, 470, Math.max(1, (1 - Math.pow(1 - this.#reveal, 3)) * Math.max(760, width)), 0, 7); g.clip();
      sky(); this.#paintPlace(g, view, this.activity, yard, t);
      g.restore();
    } else this.#paintPlace(g, view, this.activity, yard, t);
  }

  #paintPlace(g, view, activity, yard, t) {
    if (activity !== LAUNDRY || !yard) { this[PLACES[activity]](g, view, t); return; }
    // no celular a janela mostra só o trecho do varal
    g.save(); g.translate(-yard, 0);
    this.yard(g, [0, view[1], Math.max(YARD.width, view[2] + yard), view[3]]);
    g.restore();
  }

  // chuva de vídeo real; o arquivo só é baixado quando chove
  #rain(g, [x, y, width, height], { wet, rainChance }) {
    const strength = this.ease("drops", wet ? Math.min(.6, .3 + Math.max(0, rainChance - 50) / 120) : 0, .08);
    if (wet && !this.still) {
      if (!this.#rainVideo) {
        this.#rainVideo = media("video", this.rainUrl);
        Object.assign(this.#rainVideo, { muted: true, loop: true, playsInline: true });
      }
      if (this.#rainVideo.paused) this.#rainVideo.play().catch(() => {}); // sem permissão para tocar, a cena segue sem o vídeo
    } else this.pause();
    if (strength < .02 || !this.#rainVideo || this.#rainVideo.readyState < 2) return;
    const scale = Math.max(width / 960, height / 540);
    g.save(); g.globalCompositeOperation = "screen"; g.globalAlpha = strength;
    g.drawImage(this.#rainVideo, x, y, 960 * scale, 540 * scale);
    g.restore();
  }

  // escurece de leve o alto e o pé da cena, para os textos brancos ficarem legíveis
  #shade(g, w, h) {
    for (const [from, to, stops] of [[0, 260, [[0, .34], [1, 0]]], [h - 244, h, [[0, 0], [.42, .62], [1, .86]]]]) {
      const gradient = g.createLinearGradient(0, from, 0, to);
      for (const [stop, strength] of stops) gradient.addColorStop(stop, `rgba(9,20,48,${strength})`);
      g.fillStyle = gradient; g.fillRect(0, from, w, to - from);
    }
  }

  #gauges(g, { x, y, width, height, column }, items, t) {
    const dark = this.chrome > .5, ink = dark ? "#fff" : "#10223f", muted = dark ? "#c6d2ea" : "#4b5c78", highest = Math.max(...items.map(({ level }) => level));
    g.save();
    this.dropShadow(g, 20, 0, 7, "rgba(8,20,54,.21)");
    g.fillStyle = this.mixColors("#ffffff", "#101b38", this.chrome); g.globalAlpha = .88;
    g.beginPath(); g.roundRect(x, y, width, height, column ? 26 : 24); g.fill();
    g.restore();
    const radius = column ? 25 : height < 90 ? 19 : 25, step = column ? (height - 20) / 4 : (width - 8) / 4;
    items.forEach((item, i) => {
      const cx = column ? x + width - 44 : x + 4 + step * (i + .5), cy = column ? y + 54 + i * step : y + radius * 1.64;
      this.#arc(g, cx, cy, radius, item, i, item.level === highest && highest >= 1, dark, t);
      if (column) {
        this.text(g, item.label, x + 20, cy - 23, "400 13px", muted, "left");
        this.text(g, item.value, x + 20, cy - 1, "600 17px", ink, "left");
      } else {
        this.text(g, item.value, cx, y + height - 31, "600 16px", ink);
        this.text(g, item.label, cx, y + height - 12, "400 13px", muted);
      }
    });
  }

  // arco de verde a vermelho com a carinha no nível da hora
  #arc(g, x, y, radius, { icon, level }, id, stands, dark, t) {
    const shown = this.ease(`level${id}`, level, .1), grow = this.ease(`grow${id}`, stands ? 1 : 0, .1);
    const from = Math.PI * 1.02, sweep = Math.PI * .96 / 3, angle = value => from + sweep * value;
    g.lineCap = "round"; this.dropShadow(g, 14, 0, 8, dark ? "rgba(0,2,12,.55)" : "rgba(24,52,104,.28)");
    g.lineWidth = radius * .27; g.strokeStyle = dark ? "#1b2a4d" : "#fff";
    g.beginPath(); g.arc(x, y, radius, from, angle(3)); g.stroke(); this.clearShadow(g);
    g.lineWidth = radius * .1; g.lineCap = "butt";
    for (let i = 0; i < 30; i++) {
      g.globalAlpha = i / 10 <= shown ? 1 : .28; g.strokeStyle = this.levelColor(Math.max(0, i / 10 - .4));
      g.beginPath(); g.arc(x, y, radius, angle(i / 10), angle((i + 1.03) / 10)); g.stroke();
    }
    g.globalAlpha = 1;
    this.icon(g, icon, x, y - radius * .3, radius * .44, dark ? "#dfe7f8" : "#33455f", 1.6);
    const place = angle(Math.max(.08, Math.min(2.92, shown)));
    this.face(g, x + Math.cos(place) * radius, y + Math.sin(place) * radius, radius * (.27 + grow * .09), this.ease(`mood${id}`, Math.floor(level), .12), t, { id });
  }

  #ruler(g, w, { y, step, font: size, markFont }, { forecast, forecastIndex: index, nowIndex }, samples, { ink, muted }) {
    const center = w / 2, position = this.#follow(forecast, index), at = i => center + (i - position) * step, reach = center / step + 1;
    const fade = x => Math.max(0, 1 - Math.pow(Math.abs(x - center) / (center * 1.02), 2)), last = forecast.length - 1;
    // melhor horário de cada dia, preso às horas da régua
    for (let day = Math.max(0, Math.floor((position - reach) / 24)); day <= Math.min(last, position + reach) / 24; day++) {
      const best = this.#window(this.activity, day, nowIndex);
      if (!best) continue;
      const from = at(day * 24 + best.start), to = at(day * 24 + best.end), middle = (from + to) / 2, line = y - 43;
      if (to < 20 || from > w - 20) continue;
      const label = `${best.start}h–${best.end}h`, style = `600 ${markFont}px`;
      g.font = font(600, markFont);
      const gap = g.measureText(label).width / 2 + 7;
      g.globalAlpha = fade(Math.max(from, Math.min(to, center))) * (.35 + .65 * fade(middle));
      g.strokeStyle = this.levelColor(best.level); g.lineWidth = 2.5; g.lineCap = "round";
      g.beginPath();
      for (const [end, inner] of [[from, middle - gap], [to, middle + gap]]) { g.moveTo(end, line - 7); g.lineTo(end, line + 7); g.moveTo(end, line); g.lineTo(inner, line); }
      g.stroke();
      g.globalAlpha = fade(middle);
      this.text(g, label, middle, line + 1, style, ink);
      this.text(g, best.level > 1 ? "Menos ruim" : "Melhor horário", middle, line - 18, style, ink);
    }
    for (let i = Math.max(0, Math.floor(position - reach)); i <= Math.min(last, Math.ceil(position + reach)); i++) {
      const x = at(i), near = Math.max(0, 1 - Math.abs(i - position)), on = near > .5, visible = fade(x), { temperature } = samples[i];
      g.globalAlpha = visible * (on ? 1 : .85);
      this.text(g, i === nowIndex ? "Agora" : forecast[i].label, x, y, `${on ? 600 : 400} ${Math.round(size + near * 5)}px`, on ? ink : muted);
      this.text(g, temperature === null ? "—" : `${Math.round(temperature)}°`, x, y + 27, `600 ${Math.round(size + near * 3)}px`, ink);
      g.fillStyle = on ? YELLOW : muted;
      g.beginPath(); g.roundRect(x - (on ? 11 : 1), y - 23, on ? 22 : 2, on ? 4 : 8, 1); g.fill();
      if (i && forecast[i].clock === 0) { g.globalAlpha = visible * .4; g.fillStyle = ink; g.fillRect(x - step / 2, y - 24, 1.5, 64); }
    }
    g.globalAlpha = 1;
  }

  // posição da régua, que desliza até a hora escolhida
  #follow(forecast, index) {
    if (this.total !== forecast.length) { this.total = forecast.length; this.eased.ruler = index; }
    return this.ease("ruler", index, .2);
  }

  // régua do celular: só as horas, com o melhor horário em um traço por cima
  #simpleRuler(g, w, { y, step, font: size }, { forecast, forecastIndex: index, nowIndex }) {
    const center = w / 2, position = this.#follow(forecast, index), at = i => center + (i - position) * step, reach = center / step + 1, last = forecast.length - 1;
    for (let day = Math.max(0, Math.floor((position - reach) / 24)); day <= Math.min(last, position + reach) / 24; day++) {
      const best = this.#window(this.activity, day, nowIndex);
      if (!best) continue;
      const from = at(day * 24 + best.start), to = at(day * 24 + best.end), left = Math.max(0, from), right = Math.min(w, to), line = y - 34;
      if (right <= left) continue;
      g.strokeStyle = this.levelColor(best.level); g.lineWidth = 3; g.lineCap = "round";
      g.beginPath(); g.moveTo(from, line); g.lineTo(to, line); g.stroke();
      if (right - left > 120) this.text(g, best.level > 1 ? "Menos ruim" : "Melhor horário", Math.max(76, Math.min(w - 76, (left + right) / 2)), line - 15, "600 13px", "#fff");
    }
    for (let i = Math.max(0, Math.floor(position - reach)); i <= Math.min(last, Math.ceil(position + reach)); i++) {
      const near = Math.max(0, 1 - Math.abs(i - position)), isNow = i === nowIndex;
      g.globalAlpha = Math.max(0, 1 - Math.pow(Math.abs(at(i) - center) / (center * 1.05), 2)) * (.72 + .28 * near);
      this.text(g, isNow ? "Agora" : forecast[i].label, at(i), y, `${near > .5 ? 600 : 400} ${Math.round(size + near * (isNow ? 4 : 7))}px`, "#fff");
    }
    g.globalAlpha = 1; g.fillStyle = YELLOW;
    g.beginPath(); g.roundRect(center - 11, y + 18, 22, 4, 2); g.fill();
  }

  /** Quantas horas andar ao clicar em x, ou null se o clique não foi na régua. */
  stepAt(w, { y: line, step }, x, y) { return y > line - 34 && y < line + 46 ? Math.round((x - w / 2) / step) : null; }
}
