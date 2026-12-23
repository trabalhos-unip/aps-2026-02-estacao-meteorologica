// O que o tempo muda na cena: nuvens carregadas, raio, chão molhado, vento, neblina e sol.
import { Scenery } from "./scenery.js";

export class WeatherEffects extends Scenery {
  readSky(x, a) {
    const dia = x.clock >= 6 && x.clock < 18,
      mo = x.wet,
      raio = !!x.storm,
      capa = mo && (raio || a < 2),
      frio = !mo && x.temperature <= 19.6,
      calor = !mo && dia && x.feels >= 31;
    this.sky = {
      raincoat: capa,
      cold: frio,
      longSleeves: mo || frio,
      boots: mo && a > 1,
      sunny: calor,
      headwear: capa ? "hood" : calor ? "cap" : "",
      windy: this.ease("ven", Math.max(0, Math.min(1, (x.wind - 18) / 16)), 0.05),
      wet: this.ease("mol", mo ? 1 : 0, 0.04),
      foggy: this.ease("nev", !mo && x.humidity >= 84 && x.clock >= 4 && x.clock <= 8 ? 1 : 0, 0.04),
      cloudy: this.ease("nub", Math.max(0, Math.min(1, (x.rainChance - 12) / 40)), 0.05),
      storm: raio,
    };
  }

  stormClouds(g, V, k) {
    if (k < 0.02) return;
    this.layer(
      g,
      V,
      "carrega",
      1300,
      220,
      V[1] - 26,
      0.03,
      (q, r) => {
        for (const [c, b, s] of [
          ["#8c9ab3", 96, 0.9],
          ["#75849f", 52, 1.1],
        ]) {
          q.fillStyle = c;
          q.fillRect(0, 0, 1300, b - 30);
          for (let x = 0; x < 1300; x += 62) {
            const R = (34 + r() * 34) * s;
            for (const o of [-1300, 0, 1300]) {
              q.beginPath();
              q.ellipse(x + o, b - 22, R * 1.5, R, 0, 0, 7);
              q.fill();
            }
          }
        }
      },
      k * 0.62,
    );
  }

  flash(t) {
    if (!this.sky.storm || this.still) return 0;
    const u = t % 6.5;
    return u < 0.12 ? u / 0.12 : u < 0.9 ? Math.pow(1 - (u - 0.12) / 0.78, 2) : 0;
  }

  lightning(g, V, t) {
    const k = this.flash(t);
    if (k < 0.02) return;
    const x = V[0] + [560, 300, 690][Math.floor(t / 6.5) % 3],
      P = [
        [0, 150],
        [-16, 206],
        [6, 212],
        [-20, 268],
        [0, 274],
        [-26, 344],
      ];
    g.save();
    g.fillStyle = "rgba(214,226,255," + 0.38 * k + ")";
    g.fillRect(...V);
    g.lineJoin = g.lineCap = "round";
    for (const [w, c] of [
      [9, "rgba(190,208,255," + 0.35 * k + ")"],
      [2.6, "rgba(255,255,255," + k + ")"],
    ]) {
      g.strokeStyle = c;
      g.lineWidth = w;
      g.beginPath();
      P.forEach(([a, b]) => g.lineTo(x + a, b));
      g.stroke();
    }
    g.restore();
  }

  wetGround(g, V, a, t) {
    const k = this.sky.wet;
    if (k < 0.02) return;
    const n = this.night,
      y0 = [496, 520, 488, 494, 500][a];
    g.save();
    const G = g.createLinearGradient(0, y0, 0, 606);
    G.addColorStop(0, "rgba(30,48,86,0)");
    G.addColorStop(0.35, "rgba(30,48,86," + 0.2 * k + ")");
    G.addColorStop(1, "rgba(30,48,86," + 0.3 * k + ")");
    g.fillStyle = G;
    g.fillRect(V[0], y0, V[2], Math.max(606, V[1] + V[3]) - y0);
    const v = this.distance || 0,
      W = 1240;
    [
      [60, 597, 96],
      [330, 556, 66],
      [560, 600, 74],
      [800, 566, 104],
      [1050, 594, 84],
    ].forEach(([X, y, w], i) => {
      const p = this.depth(y),
        u = ((((X - v) % W) + W) % W) - W / 2,
        x = this.center + u * p;
      if (x < V[0] - 140 || x > V[0] + V[2] + 140) return;
      const h = w * 0.1,
        H = g.createLinearGradient(0, y - h, 0, y + h);
      H.addColorStop(0, this.mixColors("#8fa6c6", "#2a3b66", n));
      H.addColorStop(1, this.mixColors("#c9d8ea", "#4a5f92", n));
      g.globalAlpha = 0.78 * k;
      g.fillStyle = H;
      g.beginPath();
      g.ellipse(x, y, w, h, 0, 0, 7);
      g.ellipse(x + w * 0.62, y + h * 0.5, w * 0.5, h * 0.62, 0, 0, 7);
      g.fill();
      if (!this.still)
        for (let j = 0; j < 3; j++) {
          const z = (t * 0.9 + j * 0.37 + i * 0.21) % 1;
          g.globalAlpha = 0.6 * k * (1 - z);
          g.strokeStyle = "#fff";
          g.lineWidth = 1;
          g.beginPath();
          g.ellipse(x + [-0.45, 0.1, 0.6][j] * w, y + [0.1, -0.2, 0.4][j] * h, 2 + z * 17, 0.6 + z * 3.2, 0, 0, 7);
          g.stroke();
        }
    });
    g.restore();
  }

  leaves(g, V, t) {
    const k = this.sky.windy;
    if (k < 0.04 || this.still) return;
    g.save();
    for (let i = 0; i < 22; i++) {
      const z = 0.6 + ((i * 37) % 10) / 12,
        x = V[0] + ((i * 131 + t * (190 + ((i * 23) % 140)) * (0.6 + k * 0.6)) % (V[2] + 80)) - 40,
        y = 250 + ((i * 83) % 330) + Math.sin(t * 2.2 + i) * 20;
      g.save();
      g.translate(x, y);
      g.rotate(t * 3 + i * 1.7);
      g.scale(z, z * (0.35 + 0.65 * Math.abs(Math.sin(t * 2.6 + i))));
      g.globalAlpha = k * 0.95;
      g.fillStyle = this.mixColors(["#7fae8d", "#d9a441", "#5f9270"][i % 3], ["#3f6250", "#7d6438", "#33513f"][i % 3], this.night);
      g.beginPath();
      g.moveTo(-9, 0);
      g.quadraticCurveTo(0, -7, 9, 0);
      g.quadraticCurveTo(0, 7, -9, 0);
      g.fill();
      g.restore();
    }
    g.restore();
  }

  fog(g, V, t) {
    const k = this.sky.foggy;
    if (k < 0.02) return;
    const o = this.still ? 0 : t * 7;
    g.save();
    for (let i = 0; i < 7; i++) {
      const w = 300 + ((i * 37) % 120),
        x = V[0] + ((i * 170 + o * (1 + (i % 3) * 0.4)) % (V[2] + 500)) - 250,
        y = 440 + (i % 3) * 34;
      g.save();
      g.translate(x, y);
      g.scale(1, 0.17);
      const G = g.createRadialGradient(0, 0, 0, 0, 0, w);
      G.addColorStop(0, "rgba(240,244,252," + 0.62 * k * (1 - this.night * 0.6) + ")");
      G.addColorStop(1, "rgba(240,244,252,0)");
      g.fillStyle = G;
      g.beginPath();
      g.arc(0, 0, w, 0, 7);
      g.fill();
      g.restore();
    }
    g.restore();
  }

  sun(g, x, y, r, a) {
    if (a < 0.02) return;
    g.save();
    g.globalAlpha = a;
    const im = this.sunImage,
      H = (R, p) => {
        const G = g.createRadialGradient(x, y, r * 0.7, x, y, R);
        p.forEach((c) => G.addColorStop(...c));
        g.fillStyle = G;
        g.beginPath();
        g.arc(x, y, R, 0, 7);
        g.fill();
      };
    g.globalCompositeOperation = "screen";
    H(r * 6.4, [
      [0, "rgba(255,214,130,.5)"],
      [0.18, "rgba(255,206,120,.24)"],
      [0.5, "rgba(255,214,150,.07)"],
      [1, "rgba(255,220,160,0)"],
    ]);
    H(r * 2.1, [
      [0, "rgba(255,240,196,.95)"],
      [0.3, "rgba(255,222,140,.42)"],
      [1, "rgba(255,210,120,0)"],
    ]);
    g.globalCompositeOperation = "source-over";
    if (im) g.drawImage(im, x - r, y - r, r * 2, r * 2);
    g.restore();
  }
}
