// Pincel das cenas: transições suaves, cores, texto e camadas prontas que rolam em velocidades diferentes.
import { ICONS } from "./icons.js";

export class Brush {
  night = undefined; // 0 de dia, 1 à noite
  still = false; // movimento reduzido
  pixelScale = 1;
  frame = 0;
  eased = {};
  layers = new Map();
  distance = 0; // quanto o personagem já andou

  LEVEL_COLORS = [
    [63, 174, 118],
    [247, 190, 60],
    [232, 99, 74],
    [190, 48, 56],
  ];

  levelColor(n, k = 1) {
    n = Math.max(0, Math.min(3, n));
    const i = Math.min(2, Math.floor(n)),
      f = n - i,
      a = this.LEVEL_COLORS[i],
      b = this.LEVEL_COLORS[i + 1];
    return "rgba(" + a.map((v, j) => Math.round(v + (b[j] - v) * f)).join(",") + "," + k + ")";
  }

  shadeLevel(n, k) {
    const m = this.levelColor(n).match(/\d+/g).slice(0, 3).map(Number),
      z = k > 0 ? 255 : 0,
      a = Math.abs(k);
    return "rgb(" + m.map((v) => Math.round(v + (z - v) * a)).join(",") + ")";
  }

  ease(k, v, r = 0.12) {
    const m = this.eased;
    if (m[k] === undefined || this.still) m[k] = v;
    m[k] += (v - m[k]) * r;
    return m[k];
  }

  dropShadow(g, b, dx, dy, c) {
    const k = this.pixelScale;
    g.shadowColor = c || (this.night > 0.5 ? "rgba(0,2,12,.55)" : "rgba(24,52,104,.28)");
    g.shadowBlur = b * k;
    g.shadowOffsetX = dx * k;
    g.shadowOffsetY = dy * k;
  }

  clearShadow(g) {
    g.shadowColor = "transparent";
    g.shadowBlur = g.shadowOffsetX = g.shadowOffsetY = 0;
  }

  mixColors(a, b, k) {
    const p = (c) => [1, 3, 5].map((i) => parseInt(c.substr(i, 2), 16)),
      A = p(a),
      Z = p(b);
    return "rgb(" + A.map((v, i) => Math.round(v + (Z[i] - v) * k)).join(",") + ")";
  }

  face(g, x, y, r, n, t, o = {}) {
    const f = o.id || 0,
      pis = (t * 0.23 + f * 0.37) % 1,
      ab = pis > 0.965 ? 0.12 : 1,
      gd = o.skin || null,
      nv = o.dark ? "#f4f7ff" : "#12233f";
    g.save();
    g.translate(x, y);
    if (!o.nu) {
      if (r > 13) this.dropShadow(g, r * 0.5, ((o.dx || 0) * r) / 60, r * 0.2 + ((o.dy || 0) * r) / 90);
      const G = g.createRadialGradient(-r * 0.3, -r * 0.4, r * 0.1, 0, 0, r * 1.05);
      G.addColorStop(0, this.shadeLevel(n, 0.34));
      G.addColorStop(0.6, this.levelColor(n));
      G.addColorStop(1, this.shadeLevel(n, -0.12));
      g.fillStyle = G;
      g.globalAlpha *= o.al === undefined ? 1 : o.al;
      g.beginPath();
      g.arc(0, 0, r, 0, 7);
      g.fill();
      this.clearShadow(g);
    }
    g.fillStyle = g.strokeStyle = nv;
    g.lineCap = "round";
    g.lineJoin = "round";
    const lw = (g.lineWidth = Math.max(1.3, r * 0.095)),
      ex = r * 0.34,
      ey = -r * 0.16,
      olho = (o.gaze || 0) * r * 0.06;
    for (const s of [-1, 1]) {
      g.beginPath();
      g.ellipse(s * ex + olho, ey, r * 0.088, r * 0.135 * ab + 0.2, 0, 0, 7);
      g.fill();
    }
    const c = n < 1 ? 0.34 - 0.34 * n : n < 2 ? -0.24 * (n - 1) : -0.24 - 0.03 * (n - 2),
      my = r * (n < 1 ? 0.24 + 0.05 * n : 0.29 + 0.09 * Math.min(1, n - 1)),
      mw = r * (0.42 - 0.08 * Math.min(1, n));
    g.beginPath();
    g.moveTo(-mw + olho, my);
    g.quadraticCurveTo(olho, my + c * r * 1.5, mw + olho, my);
    g.stroke();
    const br = Math.max(0, Math.min(1, n - 1.1));
    if (br > 0) {
      const a = n > 2 ? -0.11 + (n - 2) * 0.28 : -0.11 * br;
      g.globalAlpha *= br;
      for (const s of [-1, 1]) {
        g.beginPath();
        g.moveTo(s * r * 0.52 + olho, ey - r * 0.27 - a * r);
        g.lineTo(s * r * 0.2 + olho, ey - r * 0.27 + a * r);
        g.stroke();
      }
    }
    g.restore();
  }

  icon(g, k, x, y, s, c, lw = 1.7) {
    const P = this.iconPaths || (this.iconPaths = {});
    P[k] = P[k] || new Path2D(ICONS[k]);
    g.save();
    g.translate(x - s / 2, y - s / 2);
    g.scale(s / 24, s / 24);
    g.lineWidth = lw;
    g.strokeStyle = c;
    g.lineCap = g.lineJoin = "round";
    g.stroke(P[k]);
    g.restore();
  }

  text(g, s, x, y, f, c, al = "center") {
    g.font = f + " Sora, sans-serif";
    g.fillStyle = c;
    g.textAlign = al;
    g.textBaseline = "middle";
    g.fillText(s, x, y);
  }

  stars(g, B, t, k) {
    if (!this.starList) {
      let s = 7;
      const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
      this.starList = Array.from({ length: 110 }, () => [r(), r(), 0.4 + r() * 1, r() * 6]);
    }
    g.fillStyle = "#dfe8ff";
    for (const [x, y, r, f] of this.starList) {
      g.globalAlpha = k * (0.35 + 0.4 * Math.sin(t * 0.8 + f));
      g.beginPath();
      g.arc(B[0] + x * B[2], B[1] + y * B[3], Math.max(0.1, r), 0, 7);
      g.fill();
    }
    g.globalAlpha = 1;
  }

  layerCanvas(k, W, H, fn) {
    const P = Math.min(2, Math.max(1, Math.ceil(this.pixelScale * 2) / 2)),
      id = k + P;
    let entry = this.layers.get(id);
    if (!entry) {
      const canvas = document.createElement("canvas");
      canvas.width = W * P;
      canvas.height = H * P;
      const q = canvas.getContext("2d");
      q.scale(P, P);
      // sorteio fixo pelo nome: a mesma camada sai sempre igual
      let s = k.length * 977 + k.charCodeAt(0) * 131 + k.charCodeAt(1) * 17;
      fn(q, () => (s = (s * 16807) % 2147483647) / 2147483647);
      entry = { canvas, used: 0 };
      this.layers.set(id, entry);
    }
    entry.used = this.frame;
    return entry.canvas;
  }

  /** Solta as camadas que saíram de cena: no celular, a memória para canvas é pequena. */
  releaseLayers() {
    for (const [id, { canvas, used }] of this.layers) {
      if (this.frame - used < 240) continue;
      canvas.width = canvas.height = 0;
      this.layers.delete(id);
    }
  }

  layer(g, B, k, W, H, y, vel, fn, al = 1) {
    const o = ((this.distance || 0) * vel) % W,
      luz = (n) =>
        this.layerCanvas(k + (n ? "N" : "D"), W, H, (q, r) => {
          const L = [];
          fn(q, r, L);
          if (n) {
            q.globalCompositeOperation = "source-atop";
            q.fillStyle = "rgba(9,17,44,.7)";
            q.fillRect(0, 0, W, H);
            q.globalCompositeOperation = "source-over";
            for (const f of L) f(q);
          }
        });
    const nt = this.night,
      x0 = Math.floor((B[0] + o) / W) * W - o;
    for (let x = x0; x < B[0] + B[2]; x += W) {
      if (nt < 0.99) {
        g.globalAlpha = al;
        g.drawImage(luz(0), x, y, W + 0.5, H);
      }
      if (nt > 0.01) {
        g.globalAlpha = al * nt;
        g.drawImage(luz(1), x, y, W + 0.5, H);
      }
    }
    g.globalAlpha = 1;
  }
}
