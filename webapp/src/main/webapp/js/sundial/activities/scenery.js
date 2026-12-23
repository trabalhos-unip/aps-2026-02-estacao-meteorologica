// Os cinco lugares: rua, lago, praça, parque e quintal. Cada um é um conjunto de camadas em perspectiva.
import { Brush } from "./brush.js";

export class Scenery extends Brush {
  center = 0; // onde o personagem fica
  reach = 760; // metade da largura coberta pelas marcas do chão

  HORIZON = 400;

  FEET = 566;

  center = 698;

  depth(y) {
    return (y - this.HORIZON) / (this.FEET - this.HORIZON);
  }

  project(X, y) {
    return this.center + (X - (this.distance || 0)) * this.depth(y);
  }

  laneDashes(g, V, ya, yb, len, gap, c) {
    g.fillStyle = c;
    const p = len + gap,
      m = this.reach / this.depth(ya),
      v = this.distance || 0;
    for (let i = Math.floor((v - m) / p); i * p < v + m; i++) {
      const a = i * p,
        z = a + len;
      g.beginPath();
      g.moveTo(this.project(a, ya), ya);
      g.lineTo(this.project(z, ya), ya);
      g.lineTo(this.project(z, yb), yb);
      g.lineTo(this.project(a, yb), yb);
      g.fill();
    }
  }

  pavingJoints(g, ya, yb, p, c, w = 1.2, o = 0) {
    g.strokeStyle = c;
    g.lineWidth = w;
    g.lineCap = "butt";
    const m = this.reach / this.depth(ya),
      v = this.distance || 0;
    g.beginPath();
    for (let i = Math.floor((v - m) / p); i * p < v + m; i++) {
      const a = (i + o) * p;
      g.moveTo(this.project(a, ya), ya);
      g.lineTo(this.project(a, yb), yb);
    }
    g.stroke();
  }

  band(g, V, ya, yb, c, c2) {
    const n = this.night;
    if (c2) {
      const G = g.createLinearGradient(0, ya, 0, yb);
      G.addColorStop(0, this.mixColors(c[0], c[1], n));
      G.addColorStop(1, this.mixColors(c2[0], c2[1], n));
      g.fillStyle = G;
    } else g.fillStyle = this.mixColors(c[0], c[1], n);
    // a última faixa vai até o fim da janela, que no celular desce um pouco além do chão
    const end = yb === 606 ? Math.max(yb, V[1] + V[3]) : yb;
    g.fillRect(V[0], ya, V[2], end - ya + 0.6);
  }

  tree(q, x, y, h, c = "#7fae8d", d = "#699a79") {
    q.fillStyle = "#8a7565";
    q.fillRect(x - h * 0.035, y - h * 0.45, h * 0.07, h * 0.45);
    q.fillStyle = d;
    for (const [a, b, r] of [
      [-0.17, -0.55, 0.2],
      [0.18, -0.52, 0.2],
      [0, -0.74, 0.25],
    ]) {
      q.beginPath();
      q.arc(x + a * h, y + b * h, r * h, 0, 7);
      q.fill();
    }
    q.fillStyle = c;
    for (const [a, b, r] of [
      [-0.2, -0.6, 0.15],
      [0.12, -0.6, 0.17],
      [-0.04, -0.8, 0.18],
    ]) {
      q.beginPath();
      q.arc(x + a * h, y + b * h, r * h, 0, 7);
      q.fill();
    }
  }

  skyline(g, B, y, al = 1) {
    this.layer(
      g,
      B,
      "fundo",
      1500,
      230,
      y - 230,
      0.12,
      (q, r, L) => {
        let x = 0;
        while (x < 1500) {
          const w = Math.min(1500 - x, 44 + r() * 62),
            h = 70 + r() * 130;
          q.fillStyle = r() > 0.5 ? "#c6d8ec" : "#d3e1f1";
          q.fillRect(x, 230 - h, w + 0.5, h);
          if (r() > 0.72) {
            q.fillRect(x + w * 0.45, 230 - h - 22, 3, 22);
          }
          for (let a = x + 8; a < x + w - 8; a += 12)
            for (let b = 230 - h + 10; b < 222; b += 15) {
              q.fillStyle = "rgba(255,255,255,.4)";
              q.fillRect(a, b, 5, 7);
              if (r() > 0.68)
                L.push((z) => {
                  z.fillStyle = "rgba(247,206,120,.75)";
                  z.fillRect(a, b, 5, 7);
                });
            }
          x += w;
        }
      },
      al,
    );
  }

  houses(g, B, y, al = 1) {
    this.layer(
      g,
      B,
      "casario",
      1680,
      230,
      y - 230,
      0.42,
      (q, r, L) => {
        const H = 230,
          W = ["#f8f5ee", "#dbe7f5", "#f5e2b6", "#e8edf4", "#c9dcf0", "#f3ece0"],
          T = ["#4f79b5", "#c67a61", "#6d87aa", "#3f66a0"];
        let x = 12,
          ult = -1;
        const jan = (a, b, w, h) => {
          q.fillStyle = "#fff";
          q.fillRect(a - 2, b - 2, w + 4, h + 4);
          q.fillStyle = "#8fb4d9";
          q.fillRect(a, b, w, h);
          q.fillStyle = "rgba(255,255,255,.35)";
          q.beginPath();
          q.moveTo(a, b + h);
          q.lineTo(a + w * 0.6, b);
          q.lineTo(a + w, b);
          q.lineTo(a + w * 0.4, b + h);
          q.fill();
          if (r() > 0.35)
            L.push((z) => {
              z.fillStyle = "#f9d383";
              z.fillRect(a, b, w, h);
              z.fillStyle = "rgba(120,80,20,.3)";
              z.fillRect(a + w / 2 - 0.7, b, 1.4, h);
            });
        };
        while (x < 1590) {
          let k = Math.floor(r() * 4);
          if (k === ult) k = (k + 1) % 4;
          ult = k;
          const c = W[Math.floor(r() * W.length)],
            t = T[Math.floor(r() * T.length)];
          if (k === 0) {
            const w = 104,
              h = 72;
            q.fillStyle = c;
            q.fillRect(x, H - h, w, h);
            q.fillStyle = t;
            q.beginPath();
            q.moveTo(x - 9, H - h + 2);
            q.lineTo(x + w / 2, H - h - 40);
            q.lineTo(x + w + 9, H - h + 2);
            q.fill();
            q.fillStyle = "rgba(16,34,63,.08)";
            q.fillRect(x, H - h + 2, w, 6);
            jan(x + 14, H - 54, 20, 22);
            jan(x + w - 34, H - 54, 20, 22);
            q.fillStyle = t;
            q.fillRect(x + w / 2 - 10, H - 42, 20, 42);
            q.fillStyle = "#f7cf72";
            q.beginPath();
            q.arc(x + w / 2 + 5, H - 20, 1.7, 0, 7);
            q.fill();
            x += w + 16;
          } else if (k === 1) {
            const w = 86,
              h = 128 + Math.floor(r() * 3) * 20;
            q.fillStyle = c;
            q.fillRect(x, H - h, w, h);
            q.fillStyle = t;
            q.fillRect(x - 3, H - h - 6, w + 6, 8);
            for (let b = H - h + 14; b < H - 44; b += 26) for (let a = x + 11; a < x + w - 14; a += 24) jan(a, b, 14, 15);
            q.fillStyle = "#53667f";
            q.fillRect(x + w / 2 - 11, H - 32, 22, 32);
            x += w + 10;
          } else if (k === 2) {
            const w = 118,
              h = 82;
            q.fillStyle = c;
            q.fillRect(x, H - h, w, h);
            q.fillStyle = t;
            q.fillRect(x, H - h - 5, w, 9);
            jan(x + 10, H - 42, 58, 34);
            q.fillStyle = "#53667f";
            q.fillRect(x + 82, H - 42, 24, 42);
            for (let j = 0; j < 7; j++) {
              q.fillStyle = j % 2 ? "#fff" : t;
              q.beginPath();
              q.moveTo(x + 2 + j * 16.4, H - 60);
              q.lineTo(x + 2 + (j + 1) * 16.4, H - 60);
              q.lineTo(x + (j + 1) * 16.4 + 3, H - 46);
              q.lineTo(x + j * 16.4 - 1, H - 46);
              q.fill();
            }
            x += w + 12;
          } else {
            this.tree(q, x + 34, H, 92 + r() * 34);
            q.fillStyle = "#88b697";
            q.beginPath();
            q.ellipse(x + 72, H - 4, 24, 15, 0, Math.PI, 0);
            q.fill();
            x += 100;
          }
        }
      },
      al,
    );
  }

  lampPost(q, L, x, B, h) {
    q.fillStyle = "#4a5c78";
    q.fillRect(x - 2.6, B - h, 5.2, h);
    q.fillRect(x - 6, B - 12, 12, 12);
    q.strokeStyle = "#4a5c78";
    q.lineWidth = 4;
    q.beginPath();
    q.moveTo(x, B - h + 2);
    q.quadraticCurveTo(x + 1, B - h - 15, x + 30, B - h - 14);
    q.stroke();
    q.fillStyle = "#eef2f8";
    q.beginPath();
    q.ellipse(x + 34, B - h - 11, 12, 4.4, 0.04, 0, 7);
    q.fill();
    L.push((z) => {
      const X = x + 34,
        Y = B - h - 9;
      z.save();
      for (let i = 0; i < 14; i++) {
        const k = (i + 1) / 14,
          G = z.createLinearGradient(0, Y, 0, B + 14);
        G.addColorStop(0, "rgba(255,220,150,.034)");
        G.addColorStop(0.6, "rgba(255,220,150,.016)");
        G.addColorStop(1, "rgba(255,220,150,0)");
        z.fillStyle = G;
        z.beginPath();
        z.moveTo(X - 5 * k, Y);
        z.lineTo(X + 5 * k, Y);
        z.lineTo(X + 84 * k, B + 14);
        z.lineTo(X - 84 * k, B + 14);
        z.fill();
      }
      z.translate(X, B + 12);
      z.scale(1, 0.2);
      let G = z.createRadialGradient(0, 0, 0, 0, 0, 112);
      G.addColorStop(0, "rgba(255,221,152,.42)");
      G.addColorStop(1, "rgba(255,221,152,0)");
      z.fillStyle = G;
      z.beginPath();
      z.arc(0, 0, 112, 0, 7);
      z.fill();
      z.restore();
      G = z.createRadialGradient(X, Y, 0, X, Y, 46);
      G.addColorStop(0, "rgba(255,240,205,.95)");
      G.addColorStop(0.16, "rgba(255,226,165,.55)");
      G.addColorStop(1, "rgba(255,222,150,0)");
      z.fillStyle = G;
      z.beginPath();
      z.arc(X, Y, 46, 0, 7);
      z.fill();
    });
  }

  hydrant(q, x, B, k = 1) {
    q.save();
    q.translate(x, B);
    q.scale(k, k);
    q.fillStyle = "rgba(16,34,63,.16)";
    q.beginPath();
    q.ellipse(3, 0, 17, 3.6, 0, 0, 7);
    q.fill();
    const G = q.createLinearGradient(-9, 0, 9, 0);
    G.addColorStop(0, "#b8382f");
    G.addColorStop(0.45, "#e0574a");
    G.addColorStop(1, "#a83028");
    q.fillStyle = G;
    q.beginPath();
    q.roundRect(-11, -5, 22, 5, 2);
    q.roundRect(-8, -32, 16, 28, 2);
    q.roundRect(-10.5, -35, 21, 5, 2);
    q.fill();
    q.beginPath();
    q.arc(0, -35, 8, Math.PI, 0);
    q.fill();
    q.fillRect(-2.5, -47, 5, 5);
    q.beginPath();
    q.roundRect(-15, -26, 30, 8, 3);
    q.fill();
    q.fillStyle = "#e9edf3";
    q.beginPath();
    q.arc(0, -20, 4, 0, 7);
    q.fill();
    q.restore();
  }

  bench(q, x, B) {
    q.fillStyle = "#4a5c78";
    q.fillRect(x + 10, B - 22, 4, 22);
    q.fillRect(x + 80, B - 22, 4, 22);
    q.fillStyle = "#a77b5a";
    for (const [a, h] of [
      [-46, 6],
      [-37, 6],
      [-24, 6],
    ]) {
      q.beginPath();
      q.roundRect(x, B + a, 94, h, 2);
      q.fill();
    }
  }

  bush(q, x, B, k = 1, c = "#79a985") {
    q.fillStyle = c;
    q.beginPath();
    q.arc(x - 16 * k, B - 8 * k, 13 * k, Math.PI, 0);
    q.arc(x, B - 10 * k, 18 * k, Math.PI, 0);
    q.arc(x + 18 * k, B - 7 * k, 13 * k, Math.PI, 0);
    q.lineTo(x + 31 * k, B);
    q.lineTo(x - 29 * k, B);
    q.fill();
  }

  flowers(q, r, x, B, n, w) {
    const C = ["#f7be3c", "#ffffff", "#6fa3e6"];
    for (let i = 0; i < n; i++) {
      const a = x + r() * w,
        h = 7 + r() * 9;
      q.strokeStyle = "#5d9069";
      q.lineWidth = 1.3;
      q.beginPath();
      q.moveTo(a, B);
      q.lineTo(a + 1, B - h);
      q.stroke();
      q.fillStyle = C[i % 3];
      q.beginPath();
      q.arc(a + 1, B - h, 2.7, 0, 7);
      q.fill();
    }
  }

  grassTufts(g, V, y, k) {
    this.layer(g, V, "tufo" + k, 1300, 30, y - 26, this.depth(y), (q, r) => {
      for (let i = 0; i < 26; i++) {
        const x = 20 + r() * 1250;
        q.strokeStyle = i % 2 ? "#6ea07c" : "#8fc09a";
        q.lineWidth = 1.8;
        q.lineCap = "round";
        for (const d of [-5, -1, 4]) {
          q.beginPath();
          q.moveTo(x + d * 0.4, 28);
          q.quadraticCurveTo(x + d * 0.6, 20, x + d, 15 + Math.abs(d));
          q.stroke();
        }
      }
      if (k === "f") (this.flowers(q, r, 60, 28, 12, 420), this.flowers(q, r, 760, 28, 10, 380));
    });
  }

  mountains(g, V, y) {
    this.layer(
      g,
      V,
      "montanha",
      2000,
      250,
      y - 250,
      0.03,
      (q, r) => {
        const R = (P, a, b) => {
          const G = q.createLinearGradient(0, 40, 0, 250);
          G.addColorStop(0, a);
          G.addColorStop(1, b);
          q.fillStyle = G;
          q.beginPath();
          q.moveTo(0, 250);
          P.forEach(([x, h], i) => {
            const [u, k] = P[i - 1] || [0, h];
            q.bezierCurveTo((u + x) / 2, 250 - k, (u + x) / 2, 250 - h, x, 250 - h);
          });
          q.lineTo(2000, 250);
          q.fill();
        };
        R(
          [
            [0, 96],
            [180, 132],
            [330, 112],
            [560, 196],
            [660, 176],
            [760, 206],
            [980, 120],
            [1180, 150],
            [1380, 112],
            [1600, 178],
            [1760, 140],
            [2000, 96],
          ],
          "#8fb0d6",
          "#c9dcf0",
        );
        R(
          [
            [0, 60],
            [240, 92],
            [460, 58],
            [720, 104],
            [930, 70],
            [1200, 112],
            [1460, 64],
            [1720, 98],
            [2000, 60],
          ],
          "#86a9c4",
          "#b9d3df",
        );
      },
      0.92,
    );
  }

  clouds(g, B, y, al) {
    this.layer(
      g,
      B,
      "nuvem",
      1500,
      150,
      y,
      0.05,
      (q, r) => {
        for (const [x, b, s] of [
          [170, 80, 1],
          [640, 48, 0.7],
          [1040, 96, 1.15],
          [1330, 40, 0.6],
        ]) {
          const G = q.createLinearGradient(0, b - 34 * s, 0, b + 16 * s);
          G.addColorStop(0, "#fff");
          G.addColorStop(1, "rgba(255,255,255,.55)");
          q.fillStyle = G;
          q.beginPath();
          q.roundRect(x - 78 * s, b - 10 * s, 156 * s, 26 * s, 13 * s);
          q.moveTo(x, b - 10 * s);
          q.arc(x - 26 * s, b - 10 * s, 26 * s, 0, Math.PI * 2);
          q.moveTo(x + 51 * s, b - 18 * s);
          q.arc(x + 18 * s, b - 18 * s, 33 * s, 0, Math.PI * 2);
          q.fill();
        }
      },
      al * (1 - 0.8 * this.night),
    );
  }

  street(g, V) {
    this.skyline(g, V, 494, 0.55);
    this.houses(g, V, 496);
    this.band(g, V, 496, 518, ["#e4e8ef", "#3a486b"], ["#d5dbe5", "#33415f"]);
    this.pavingJoints(g, 497, 518, 58, "rgba(16,34,63,.16)");
    this.band(g, V, 518, 523, ["#aeb9c9", "#2a3654"]);
    this.band(g, V, 523, 588, ["#5d6880", "#222c47"], ["#4f5a71", "#1e2740"]);
    this.layer(g, V, "graos", 900, 64, 523, 0.95, (q, r) => {
      for (let i = 0; i < 1100; i++) {
        q.fillStyle = r() > 0.5 ? "rgba(255,255,255,.08)" : "rgba(8,16,36,.16)";
        q.fillRect(r() * 900, r() * 64, 2.2, 1.1);
      }
      q.strokeStyle = "rgba(8,16,36,.16)";
      q.lineWidth = 1.2;
      for (const x of [210, 640]) {
        q.beginPath();
        q.moveTo(x, 6);
        q.lineTo(x + 16, 20);
        q.lineTo(x + 8, 34);
        q.lineTo(x + 30, 52);
        q.stroke();
      }
      q.fillStyle = "rgba(16,24,44,.35)";
      q.beginPath();
      q.ellipse(440, 22, 20, 4.5, 0, 0, 7);
      q.fill();
    });
    this.band(g, V, 526, 528.5, ["#e9edf3", "#7f8caa"]);
    this.laneDashes(g, V, 545, 549.5, 58, 62, this.mixColors("#f7cf72", "#b8954d", this.night));
    this.band(g, V, 583, 586, ["#e9edf3", "#7f8caa"]);
    this.band(g, V, 588, 593, ["#c3ccd9", "#33415f"]);
    this.band(g, V, 593, 606, ["#e6eaf1", "#3d4b70"]);
    this.pavingJoints(g, 593, 606, 58, "rgba(16,34,63,.16)");
    this.layer(g, V, "rua1", 1640, 330, 512 - 290, this.depth(512), (q, r, L) => {
      const B = 290;
      this.tree(q, 150, B, 196);
      this.tree(q, 760, B, 176);
      this.tree(q, 1240, B, 208);
      for (const x of [150, 760, 1240]) {
        q.fillStyle = "#8a94a6";
        q.fillRect(x - 17, B - 2, 34, 4);
      }
      this.lampPost(q, L, 430, B, 214);
      this.lampPost(q, L, 1010, B, 214);
      this.lampPost(q, L, 1480, B, 214);
      this.hydrant(q, 320, B, 1.12);
      this.hydrant(q, 1125, B, 1.12);
      this.bench(q, 560, B);
      q.fillStyle = "#4a78b5";
      q.beginPath();
      q.roundRect(884, B - 38, 26, 36, 3);
      q.fill();
      q.fillStyle = "#3a6098";
      q.fillRect(881, B - 42, 32, 6);
      q.fillStyle = "#4a5c78";
      q.fillRect(1358, B - 118, 4, 118);
      q.fillStyle = "#2468c8";
      q.beginPath();
      q.roundRect(1338, B - 150, 44, 40, 6);
      q.fill();
      q.fillStyle = "#fff";
      q.beginPath();
      q.roundRect(1348, B - 142, 24, 18, 3);
      q.fill();
      q.fillStyle = "#2468c8";
      q.fillRect(1351, B - 139, 18, 7);
      q.fillStyle = "#fff";
      q.beginPath();
      q.arc(1353, B - 121, 2.6, 0, 7);
      q.arc(1367, B - 121, 2.6, 0, 7);
      q.fill();
    });
  }

  lake(g, V, t) {
    this.skyline(g, V, 474, 0.4);
    this.layer(g, V, "margem", 1500, 60, 474 - 56, 0.16, (q, r) => {
      for (let x = 0; x < 1500; x += 16) {
        q.fillStyle = r() > 0.5 ? "#8bb79a" : "#7aa98b";
        q.beginPath();
        q.arc(x, 58, 10 + r() * 22, Math.PI, 0);
        q.fill();
      }
    });
    this.band(g, V, 474, 522, ["#9ccbee", "#1c3160"], ["#5fa3d8", "#152650"]);
    g.strokeStyle = this.night > 0.5 ? "rgba(200,215,245,.3)" : "rgba(255,255,255,.6)";
    g.lineCap = "round";
    for (let i = 0; i < 26; i++) {
      const y = 479 + ((i * 37) % 38),
        w = (10 + (i % 5) * 7) * this.depth(y) * 1.6,
        x = V[0] + ((((i * 173 + Math.sin(t * 0.7 + i) * 8 - (this.distance || 0) * this.depth(y) * 0.6) % 940) + 940) % 940) - 20;
      g.lineWidth = 1.1 + (y - 474) / 40;
      g.globalAlpha = 0.35 + 0.35 * Math.sin(t * 1.3 + i * 2);
      g.beginPath();
      g.moveTo(x, y);
      g.lineTo(x + w, y);
      g.stroke();
    }
    g.globalAlpha = 1;
    this.layer(g, V, "barco", 1900, 90, 492 - 84 + Math.sin(t * 0.9) * 1.2, 0.24, (q, r) => {
      for (const [x, k] of [
        [500, 1],
        [1420, 0.72],
      ]) {
        q.save();
        q.translate(x, 82);
        q.scale(k, k);
        q.fillStyle = "#fff";
        q.beginPath();
        q.moveTo(0, -68);
        q.lineTo(0, -12);
        q.lineTo(34, -12);
        q.fill();
        q.fillStyle = "#f7be3c";
        q.beginPath();
        q.moveTo(-4, -56);
        q.lineTo(-4, -12);
        q.lineTo(-24, -12);
        q.fill();
        q.fillStyle = "#4a5c78";
        q.fillRect(-3, -72, 2.4, 64);
        q.fillStyle = "#2f5fa8";
        q.beginPath();
        q.moveTo(-32, -8);
        q.lineTo(38, -8);
        q.quadraticCurveTo(28, 5, 16, 5);
        q.lineTo(-16, 5);
        q.quadraticCurveTo(-26, 4, -32, -8);
        q.fill();
        q.restore();
      }
    });
    this.band(g, V, 520, 536, ["#a5cfab", "#244440"], ["#93c09b", "#1f3b3a"]);
    this.band(g, V, 536, 590, ["#bd6d58", "#472f42"], ["#ad5f4c", "#3c283a"]);
    this.layer(g, V, "graoc", 900, 54, 536, 0.97, (q, r) => {
      for (let i = 0; i < 800; i++) {
        q.fillStyle = r() > 0.5 ? "rgba(255,255,255,.09)" : "rgba(60,16,10,.13)";
        q.fillRect(r() * 900, r() * 54, 2.2, 1.1);
      }
    });
    this.band(g, V, 538, 540.5, ["#f6efe9", "#a99bb0"]);
    this.laneDashes(g, V, 556, 559.5, 34, 40, this.mixColors("#f6efe9", "#a99bb0", this.night));
    this.band(g, V, 584, 587.5, ["#f6efe9", "#a99bb0"]);
    this.band(g, V, 590, 606, ["#93c09b", "#1f3b3a"]);
    this.layer(g, V, "lago1", 1640, 330, 530 - 290, this.depth(530), (q, r, L) => {
      const B = 290;
      this.tree(q, 190, B, 226);
      this.tree(q, 980, B, 196);
      this.tree(q, 1110, B, 150, "#8cb99a", "#74a586");
      this.lampPost(q, L, 520, B, 206);
      this.lampPost(q, L, 1330, B, 206);
      this.bench(q, 700, B);
      this.bush(q, 330, B, 1.1);
      this.bush(q, 1230, B);
      for (const x of [420, 860, 1500])
        for (let i = 0; i < 9; i++) {
          const a = x + i * 5 + r() * 4,
            h = 22 + r() * 26;
          q.strokeStyle = "#6f9c72";
          q.lineWidth = 2;
          q.beginPath();
          q.moveTo(a, B);
          q.quadraticCurveTo(a + 2, B - h * 0.6, a + 5, B - h);
          q.stroke();
          if (i % 3 === 0) {
            q.fillStyle = "#8a6246";
            q.beginPath();
            q.ellipse(a + 5, B - h - 4, 2.2, 6, 0.1, 0, 7);
            q.fill();
          }
        }
      q.fillStyle = "#4a5c78";
      q.fillRect(1428, B - 120, 4, 120);
      q.fillStyle = "#2468c8";
      q.beginPath();
      q.arc(1430, B - 134, 23, 0, 7);
      q.fill();
      q.strokeStyle = "#fff";
      q.lineWidth = 2;
      q.beginPath();
      q.arc(1421, B - 129, 5.5, 0, 7);
      q.moveTo(1444.5, B - 129);
      q.arc(1439, B - 129, 5.5, 0, 7);
      q.moveTo(1421, B - 129);
      q.lineTo(1426, B - 139);
      q.lineTo(1436, B - 139);
      q.lineTo(1430, B - 129);
      q.lineTo(1421, B - 129);
      q.moveTo(1439, B - 129);
      q.lineTo(1435, B - 143);
      q.stroke();
    });
    this.grassTufts(g, V, 601, "f");
  }

  square(g, V) {
    this.skyline(g, V, 486, 0.5);
    this.houses(g, V, 488);
    this.band(g, V, 488, 606, ["#e9e4da", "#343f60"], ["#d9d2c5", "#2c3654"]);
    const c = this.night > 0.5 ? "rgba(200,215,245,.13)" : "rgba(92,78,58,.2)",
      Y = [488, 496, 506, 519, 535, 554, 577, 606];
    Y.forEach((y, i) => {
      if (i) {
        g.fillStyle = c;
        g.fillRect(V[0], y, V[2], 1.1);
        this.pavingJoints(g, Y[i - 1], y, 92, c, 1.1, (i % 2) * 0.5);
      }
    });
    this.laneDashes(g, V, 519, 535, 46, 138, this.night > 0.5 ? "rgba(130,150,200,.16)" : "rgba(150,132,104,.26)");
    this.laneDashes(g, V, 577, 606, 46, 138, this.night > 0.5 ? "rgba(130,150,200,.16)" : "rgba(150,132,104,.26)");
    this.layer(g, V, "praca1", 1840, 330, 512 - 290, this.depth(512), (q, r, L) => {
      const B = 290,
        vaso = (x, h) => {
          this.tree(q, x, B - 22, h);
          q.fillStyle = "#c8bfae";
          q.beginPath();
          q.moveTo(x - 40, B - 26);
          q.lineTo(x + 40, B - 26);
          q.lineTo(x + 33, B);
          q.lineTo(x - 33, B);
          q.fill();
          q.fillStyle = "#b3a994";
          q.fillRect(x - 43, B - 30, 86, 6);
          this.bush(q, x - 20, B - 29, 0.6);
          this.bush(q, x + 20, B - 29, 0.6);
        };
      vaso(170, 176);
      vaso(1250, 190);
      this.lampPost(q, L, 390, B, 206);
      this.lampPost(q, L, 1050, B, 206);
      this.lampPost(q, L, 1690, B, 206);
      this.bench(q, 250, B);
      this.bench(q, 1340, B);
      // chafariz
      const X = 720;
      q.strokeStyle = "rgba(255,255,255,.85)";
      q.lineCap = "round";
      q.lineWidth = 2.4;
      for (const d of [-46, -28, -12, 12, 28, 46]) {
        q.beginPath();
        q.moveTo(X, B - 96);
        q.quadraticCurveTo(X + d * 0.7, B - 128 + Math.abs(d) * 0.5, X + d, B - 30);
        q.stroke();
      }
      q.fillStyle = "#cfc7b8";
      q.fillRect(X - 6, B - 92, 12, 70);
      q.beginPath();
      q.ellipse(X, B - 76, 27, 6, 0, 0, 7);
      q.fill();
      q.fillStyle = "#d8d1c4";
      q.beginPath();
      q.roundRect(X - 88, B - 30, 176, 30, 8);
      q.fill();
      q.fillStyle = "#bdb4a2";
      q.fillRect(X - 88, B - 8, 176, 5);
      q.fillStyle = "#7db9e4";
      q.beginPath();
      q.ellipse(X, B - 29, 80, 6.5, 0, 0, 7);
      q.fill();
      // mesa de café
      for (const x of [930, 1500]) {
        q.fillStyle = "#4a5c78";
        q.fillRect(x - 2, B - 104, 4, 104);
        q.fillRect(x - 14, B - 3, 28, 3);
        q.fillStyle = "#fff";
        q.fillRect(x - 27, B - 42, 54, 5);
        q.fillStyle = "#2f6fc4";
        q.beginPath();
        q.moveTo(x - 62, B - 92);
        q.quadraticCurveTo(x - 40, B - 126, x, B - 130);
        q.quadraticCurveTo(x + 40, B - 126, x + 62, B - 92);
        q.fill();
        q.fillStyle = "#fff";
        q.beginPath();
        q.moveTo(x - 22, B - 92);
        q.quadraticCurveTo(x - 16, B - 122, x, B - 130);
        q.quadraticCurveTo(x + 16, B - 122, x + 22, B - 92);
        q.fill();
        q.fillStyle = "#a77b5a";
        for (const d of [-46, 34]) {
          q.fillRect(x + d, B - 26, 14, 4);
          q.fillRect(x + d + (d < 0 ? 0 : 11), B - 50, 3, 50);
          q.fillRect(x + d + (d < 0 ? 11 : 0), B - 26, 3, 26);
        }
      }
    });
  }

  park(g, V) {
    this.skyline(g, V, 470, 0.4);
    this.layer(g, V, "morrop", 1600, 110, 494 - 110, 0.14, (q, r) => {
      for (const [c, b, a, w] of [
        ["#b6d6bf", 40, 20, 2],
        ["#a3cbab", 66, 14, 3],
      ]) {
        q.fillStyle = c;
        q.beginPath();
        q.moveTo(0, 110);
        for (let u = 0; u <= 1600; u += 10) q.lineTo(u, b + Math.sin((u / 1600) * Math.PI * 2 * w + w) * a);
        q.lineTo(1600, 110);
        q.fill();
      }
    });
    this.layer(g, V, "bosque", 1500, 190, 494 - 188, 0.36, (q, r) => {
      for (let u = 60; u < 1450; u += 78 + r() * 60) this.tree(q, u, 188, 96 + r() * 62, "#8dbb9b", "#76a889");
    });
    this.band(g, V, 492, 606, ["#a9d2ad", "#264740"], ["#8dbd93", "#1d3837"]);
    this.layer(g, V, "folhas", 1200, 110, 494, 0.85, (q, r) => {
      for (let i = 0; i < 420; i++) {
        const y = 4 + r() * 102;
        q.strokeStyle = i % 2 ? "rgba(70,120,84,.3)" : "rgba(255,255,255,.22)";
        q.lineWidth = 1.2;
        const x = r() * 1190;
        q.beginPath();
        q.moveTo(x, y);
        q.lineTo(x + 2, y - 4 - y * 0.03);
        q.stroke();
      }
    });
    this.layer(g, V, "trilha", 1200, 62, 538, 0.98, (q, r) => {
      const G = q.createLinearGradient(0, 0, 0, 60);
      G.addColorStop(0, "#dbc79f");
      G.addColorStop(1, "#cbb487");
      q.fillStyle = G;
      q.beginPath();
      q.moveTo(0, 5);
      for (let x = 0; x <= 1200; x += 10)
        q.lineTo(x, 5 + Math.sin((x / 1200) * Math.PI * 10) * 2.2 + Math.sin((x / 1200) * Math.PI * 26) * 1.2);
      for (let x = 1200; x >= 0; x -= 10)
        q.lineTo(x, 54 + Math.sin((x / 1200) * Math.PI * 8) * 2.6 + Math.sin((x / 1200) * Math.PI * 30) * 1.4);
      q.fill();
      for (let i = 0; i < 260; i++) {
        q.fillStyle = i % 3 ? "rgba(120,92,50,.24)" : "rgba(255,255,255,.4)";
        q.beginPath();
        q.ellipse(r() * 1200, 12 + r() * 38, 1 + r() * 2, 0.8 + r(), 0, 0, 7);
        q.fill();
      }
    });
    this.layer(g, V, "parque1", 1740, 330, 524 - 290, this.depth(524), (q, r, L) => {
      const B = 290;
      q.fillStyle = "#b98f69";
      for (let x = 0; x < 1740; x += 58) q.fillRect(x + 8, B - 44, 8, 40);
      q.fillRect(0, B - 38, 1740, 5);
      q.fillRect(0, B - 22, 1740, 5);
      this.tree(q, 220, B, 236);
      this.tree(q, 860, B, 206);
      this.tree(q, 1400, B, 226);
      this.lampPost(q, L, 560, B, 206);
      this.lampPost(q, L, 1180, B, 206);
      this.hydrant(q, 430, B + 2, 1.15);
      this.bench(q, 980, B + 2);
      this.bush(q, 700, B + 2, 1.1);
      this.bush(q, 1560, B + 2, 1.2);
      q.fillStyle = "#4a5c78";
      q.fillRect(1290, B - 104, 4, 106);
      q.fillStyle = "#fff";
      q.beginPath();
      q.roundRect(1268, B - 138, 48, 40, 7);
      q.fill();
      q.fillStyle = "#2468c8";
      q.beginPath();
      q.ellipse(1292, B - 112, 8.5, 6.8, 0, 0, 7);
      q.fill();
      for (const [a, b] of [
        [-10, -119],
        [-3.6, -125],
        [3.6, -125],
        [10, -119],
      ]) {
        q.beginPath();
        q.ellipse(1292 + a, B + b, 3, 4, 0, 0, 7);
        q.fill();
      }
    });
    this.grassTufts(g, V, 602, "f");
  }

  yard(g, V) {
    const v = this.distance;
    this.distance = 0;
    this.skyline(g, V, 452, 0.4);
    this.layer(g, V, "vizinho", 1200, 170, 470 - 168, 0, (q, r) => {
      for (let u = 30; u < 1180; u += 88 + r() * 50) this.tree(q, u, 170, 120 + r() * 56, "#8dbb9b", "#76a889");
    });
    const X0 = V[0],
      d = (q, r, L) => {
        const B = 390;
        // muro
        q.fillStyle = "#f0e7d6";
        q.fillRect(200, B - 104, 702, 104);
        q.fillStyle = "#d8c9ae";
        q.fillRect(200, B - 110, 702, 9);
        q.fillStyle = "rgba(120,96,60,.12)";
        for (let y = B - 84; y < B; y += 21) q.fillRect(200, y, 702, 1.4);
        for (let i = 0; i < 5; i++) for (let x = 214 + (i % 2) * 28; x < 902; x += 56) q.fillRect(x, B - 105 + i * 21, 1.4, 21);
        // casa
        q.save();
        q.translate(0, B);
        q.scale(0.9, 0.86);
        q.translate(0, -B);
        q.fillStyle = "#fbf8f1";
        q.fillRect(0, B - 214, 232, 214);
        q.fillStyle = "rgba(16,34,63,.07)";
        q.fillRect(0, B - 214, 232, 16);
        q.fillStyle = "#c67a61";
        q.beginPath();
        q.moveTo(0, B - 262);
        q.lineTo(176, B - 262);
        q.lineTo(256, B - 208);
        q.lineTo(0, B - 208);
        q.fill();
        q.strokeStyle = "rgba(110,46,30,.28)";
        q.lineWidth = 1.6;
        for (let x = 6; x < 250; x += 15) {
          q.beginPath();
          q.moveTo(Math.min(x, 176) * 0.98, B - 262);
          q.lineTo(x, B - 208);
          q.stroke();
        }
        q.fillStyle = "#ad654e";
        q.fillRect(0, B - 210, 258, 6);
        q.fillStyle = "#fff";
        q.fillRect(26, B - 158, 76, 68);
        q.fillStyle = "#8fb4d9";
        q.fillRect(31, B - 153, 31, 58);
        q.fillRect(66, B - 153, 31, 58);
        q.fillStyle = "rgba(255,255,255,.35)";
        q.beginPath();
        q.moveTo(31, B - 105);
        q.lineTo(56, B - 153);
        q.lineTo(62, B - 153);
        q.lineTo(37, B - 95);
        q.lineTo(31, B - 95);
        q.fill();
        q.fillStyle = "#c8bfae";
        q.fillRect(20, B - 90, 88, 6);
        q.fillStyle = "#fff";
        q.fillRect(138, B - 142, 64, 142);
        q.fillStyle = "#4f79b5";
        q.fillRect(144, B - 136, 52, 136);
        q.fillStyle = "rgba(255,255,255,.16)";
        q.fillRect(151, B - 128, 38, 48);
        q.fillRect(151, B - 70, 38, 56);
        q.fillStyle = "#f7cf72";
        q.beginPath();
        q.arc(189, B - 66, 3, 0, 7);
        q.fill();
        q.fillStyle = "#cfd6e0";
        q.fillRect(130, B - 5, 80, 9);
        q.fillStyle = "#4a5c78";
        q.fillRect(212, B - 150, 10, 6);
        q.fillStyle = "#f3e2b5";
        q.beginPath();
        q.roundRect(209, B - 146, 14, 18, 4);
        q.fill();
        q.restore();
        L.push((z) => {
          z.save();
          z.translate(0, B);
          z.scale(0.9, 0.86);
          z.translate(0, -B);
          z.fillStyle = "#f9d383";
          z.fillRect(31, B - 153, 31, 58);
          z.fillRect(66, B - 153, 31, 58);
          const G = z.createRadialGradient(216, B - 136, 0, 216, B - 136, 120);
          G.addColorStop(0, "rgba(255,226,160,.8)");
          G.addColorStop(0.15, "rgba(255,222,150,.34)");
          G.addColorStop(1, "rgba(255,222,150,0)");
          z.fillStyle = G;
          z.beginPath();
          z.arc(216, B - 136, 120, 0, 7);
          z.fill();
          z.restore();
        });
        // vasos e limoeiro
        for (const [x, k] of [
          [20, 1],
          [62, 0.8],
          [104, 1.05],
        ]) {
          this.bush(q, x, B - 18 * k, 0.72 * k, "#6fa07c");
          q.fillStyle = "#c67a61";
          q.beginPath();
          q.moveTo(x - 13 * k, B - 20 * k);
          q.lineTo(x + 13 * k, B - 20 * k);
          q.lineTo(x + 9 * k, B + 3);
          q.lineTo(x - 9 * k, B + 3);
          q.fill();
        }
        this.tree(q, 706, B + 12, 214);
        q.fillStyle = "#f7cf3c";
        for (const [a, b] of [
          [-34, -120],
          [12, -104],
          [38, -128],
          [-8, -152],
          [26, -166],
          [-40, -146],
        ]) {
          q.beginPath();
          q.ellipse(706 + a, B + 12 + b, 5, 6, 0, 0, 7);
          q.fill();
        }
        this.bush(q, 610, B + 4, 1);
        this.bush(q, 782, B + 8, 1.1);
        this.flowers(q, r, 560, B + 6, 12, 190);
      };
    this.band(g, V, 498, 606, ["#a9d2ad", "#264740"], ["#8dbd93", "#1d3837"]);
    this.layer(g, V, "folhaq", 1200, 110, 498, 0, (q, r) => {
      for (let i = 0; i < 420; i++) {
        const y = 4 + r() * 102;
        q.strokeStyle = i % 2 ? "rgba(70,120,84,.3)" : "rgba(255,255,255,.22)";
        q.lineWidth = 1.2;
        const x = r() * 1190;
        q.beginPath();
        q.moveTo(x, y);
        q.lineTo(x + 2, y - 4 - y * 0.03);
        q.stroke();
      }
    });
    g.save();
    g.translate(X0, 0);
    this.layer(g, [0, 0, 902, 0], "quintal", 902, 430, 500 - 390, 0, d);
    this.layer(g, [0, 0, 902, 0], "pedras", 902, 110, 500, 0, (q, r) => {
      for (const [x, y, w] of [
        [156, 12, 30],
        [162, 30, 37],
        [176, 52, 45],
        [196, 82, 54],
      ]) {
        q.fillStyle = "rgba(16,34,63,.14)";
        q.beginPath();
        q.ellipse(x + 2, y + 3, w, w * 0.21, 0, 0, 7);
        q.fill();
        q.fillStyle = "#d5dae2";
        q.beginPath();
        q.ellipse(x, y, w, w * 0.2, 0, 0, 7);
        q.fill();
      }
    });
    g.restore();
    this.orchard(g, V, X0);
    this.distance = v;
  }

  basket(g, x, y) {
    g.save();
    g.translate(x - 50, 0);
    this.layer(g, [0, 0, 99, 0], "cesto", 100, 70, y - 62, 0, (q, r) => {
      q.fillStyle = "rgba(16,34,63,.16)";
      q.beginPath();
      q.ellipse(52, 62, 36, 5, 0, 0, 7);
      q.fill();
      q.fillStyle = "#f4f7fb";
      q.beginPath();
      q.ellipse(40, 30, 18, 12, -0.3, 0, 7);
      q.fill();
      q.fillStyle = "#6fa3e6";
      q.beginPath();
      q.ellipse(62, 30, 16, 11, 0.3, 0, 7);
      q.fill();
      q.fillStyle = "#d2a56f";
      q.beginPath();
      q.moveTo(16, 32);
      q.lineTo(84, 32);
      q.lineTo(76, 62);
      q.lineTo(24, 62);
      q.fill();
      q.strokeStyle = "rgba(110,70,24,.35)";
      q.lineWidth = 1.5;
      for (let a = 40; a < 60; a += 7) {
        q.beginPath();
        q.moveTo(20, a);
        q.lineTo(80, a);
        q.stroke();
      }
      for (let a = 28; a < 80; a += 9) {
        q.beginPath();
        q.moveTo(a, 33);
        q.lineTo(a + (50 - a) * 0.12, 61);
        q.stroke();
      }
    });
    g.restore();
  }
  // em telas largas o quintal continua com o muro e mais limoeiros
  orchard(g, V, left) {
    const end = V[0] + V[2],
      start = left + 902;
    if (end <= start) return;
    for (let x = start - 1; x < end; x += 56) {
      g.save();
      g.beginPath();
      g.rect(x, 380, Math.min(56, end - x), 122);
      g.clip();
      g.translate(x - 846, 0);
      this.layer(g, [0, 0, 902, 0], "quintal", 902, 430, 110, 0, () => {});
      g.restore();
    }
    g.save();
    g.translate(start, 0);
    g.beginPath();
    g.rect(0, V[1], end - start, V[3]);
    g.clip();
    this.layer(g, [0, 0, end - start, 0], "pomar", 620, 260, 256, 0, (q) => {
      this.tree(q, 150, 256, 196);
      this.bush(q, 260, 250, 1.1);
      this.tree(q, 440, 256, 224);
      this.bush(q, 560, 252, 0.9);
    });
    g.restore();
  }
}
