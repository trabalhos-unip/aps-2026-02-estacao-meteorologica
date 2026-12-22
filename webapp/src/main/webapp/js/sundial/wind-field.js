// Vento em riscos que giram em volta do valor. A velocidade e a cor são as do momento escolhido.
import { windColor } from "./paint.js";

const COUNT = 950;

export class WindField {
  canvas = null;
  particles = null;
  speed = 0;

  /** @param strength 1 no Agora e no Histórico; menor nos Ajustes, onde o vento é só fundo */
  draw(g, w, h, t, speed, x, y, blue, strength) {
    const ratio = g.getTransform().a || 1, width = Math.round(w * ratio), height = Math.round(h * ratio);
    if (!this.canvas || this.canvas.width !== width || this.canvas.height !== height) {
      this.canvas = document.createElement("canvas");
      this.canvas.width = width; this.canvas.height = height;
      this.particles = null;
    }
    const f = this.canvas.getContext("2d"), first = !this.particles;
    f.setTransform(ratio, 0, 0, ratio, 0, 0);
    if (first) {
      this.particles = Array.from({ length: COUNT }, () => ({ x: Math.random() * w, y: Math.random() * h, age: Math.random() * 120 }));
      this.speed = speed;
    }
    this.speed += (speed - this.speed) * (t ? .06 : 1);
    // o rastro some aos poucos
    f.globalCompositeOperation = "destination-out"; f.fillStyle = "rgba(0,0,0,.075)"; f.fillRect(0, 0, w, h);
    f.globalCompositeOperation = "source-over"; f.lineCap = "round"; f.strokeStyle = windColor(speed, blue);
    // parado (movimento reduzido) ou no início, adianta alguns passos para o desenho já nascer completo
    for (let step = t && !first ? 1 : 50; step--;) { this.#move(f, w, h, t, x, y, false); this.#move(f, w, h, t, x, y, true); }
    f.globalAlpha = 1;
    this.#compose(g, w, h, x, y, strength);
  }

  #move(f, w, h, t, x, y, strong) {
    const pace = (.45 + Math.min(120, this.speed) * .075) * (strong ? 1.25 : .85);
    f.lineWidth = strong ? 2.2 : 1.2; f.globalAlpha = strong ? .95 : .6;
    f.beginPath();
    this.particles.forEach((p, i) => {
      if ((i % 4 === 0) !== strong) return;
      const dx = p.x - x, dy = p.y - y, distance = Math.hypot(dx, dy) + 1;
      const swirl = Math.atan2(dy, dx) + Math.PI / 2 + (distance < 230 ? -.25 : .1), flow = Math.sin(p.y * .006 + t * .08) * .5 + Math.cos(p.x * .004) * .4;
      const pull = Math.exp(-Math.pow(distance / 430, 3));
      f.moveTo(p.x, p.y);
      p.x += (Math.cos(swirl) * pull + Math.cos(flow) * (1 - pull)) * pace;
      p.y += (Math.sin(swirl) * pull + Math.sin(flow) * (1 - pull)) * pace;
      f.lineTo(p.x, p.y);
      if (++p.age > 150 || p.x < 0 || p.y < 0 || p.x > w || p.y > h) { p.x = Math.random() * w; p.y = Math.random() * h; p.age = Math.random() * 40; }
    });
    f.stroke();
  }

  // apaga os riscos atrás dos textos
  #compose(g, w, h, x, y, strength) {
    g.save();
    g.globalAlpha = strength; g.drawImage(this.canvas, 0, 0, w, h);
    g.globalAlpha = 1; g.globalCompositeOperation = "destination-out";
    const erase = (gradient, stops, ...rect) => {
      stops.forEach(([at, alpha]) => gradient.addColorStop(at, `rgba(0,0,0,${alpha})`));
      g.fillStyle = gradient; g.fillRect(...rect);
    };
    if (strength === 1) {
      erase(g.createRadialGradient(x, y, 120, x, y, 235), [[0, 1], [1, 0]], 0, 0, w, h);
      erase(g.createLinearGradient(0, h - 210, 0, h - 140), [[0, 0], [1, 1]], 0, h - 210, w, 210);
      erase(g.createLinearGradient(0, 0, 330, 0), [[0, .8], [.7, .7], [1, 0]], 0, 0, 330, h);
      erase(g.createLinearGradient(w, 0, w - 270, 0), [[0, .8], [.7, .7], [1, 0]], w - 270, 0, 270, h);
    } else {
      erase(g.createLinearGradient(0, h * .3, 0, h * .75), [[0, 0], [1, .7]], 0, 0, w, h);
    }
    g.restore();
  }
}
