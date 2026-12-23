// O personagem de perfil, o cachorro e a bicicleta, com roupa conforme o tempo.
import { WeatherEffects } from "./weather-effects.js";

export class Character extends WeatherEffects {
  phase = 0; // passo da caminhada
  BUILD = { headSize: 0.9, L: 77, thigh: 61, shin: 60, upperArm: 35, forearm: 33, g: 1, w: 1 }; // proporções do corpo

  GAITS = {
    run: {
      c: [30, 16, -3, -24, -32, -10, 24, 44],
      j: [14, 36, 38, 18, 28, 96, 108, 62],
      b: [-46, -34, -8, 20, 40, 30, 4, -28],
      e: 96,
      lean: 11,
      p: 12,
    },
    walk: {
      c: [25, 17, 4, -10, -21, -8, 16, 28],
      j: [4, 15, 8, 4, 22, 58, 48, 13],
      b: [-24, -18, -5, 8, 20, 15, 3, -14],
      e: 22,
      lean: 3,
      p: 0,
    },
  };

  DOG_SCALE = 0.66;

  pose(A, p) {
    p = (((p % 1) + 1) % 1) * 8;
    const i = Math.floor(p),
      u = p - i,
      a = A[(i + 7) % 8],
      b = A[i],
      c = A[(i + 1) % 8],
      d = A[(i + 2) % 8];
    return b + 0.5 * u * (c - a + u * (2 * a - 5 * b + 4 * c - d + u * (3 * (b - c) + d - a)));
  }

  bone(g, x, y, u, v, a, b, c) {
    const d = Math.atan2(v - y, u - x) + Math.PI / 2,
      k = Math.cos(d),
      s = Math.sin(d);
    g.fillStyle = c;
    g.beginPath();
    g.moveTo(x + k * a, y + s * a);
    g.lineTo(u + k * b, v + s * b);
    g.lineTo(u - k * b, v - s * b);
    g.lineTo(x - k * a, y - s * a);
    g.fill();
    g.beginPath();
    g.arc(x, y, a, 0, 7);
    g.arc(u, v, b, 0, 7);
    g.fill();
  }

  outfit() {
    const C = this.sky || {},
      b = {
        skin: "#e6b795",
        skinShade: "#cf9c79",
        hair: "#1c1b21",
        hairLight: "#34333c",
        shirt: "#2468c8",
        shirtShade: "#1a51a3",
        pants: "#22365c",
        pantsShade: "#182846",
        shoe: "#f7be3c",
        shoeShade: "#cf9425",
        ...(this.BUILD.cor || {}),
      };
    if (C.raincoat) return { ...b, shirt: "#f7be3c", shirtShade: "#d99a1f" };
    if (C.cold) return { ...b, shirt: "#2f5798", shirtShade: "#234579" };
    return b;
  }

  fillInk(g, p, c, ln) {
    const S = this.BUILD;

    g.fillStyle = c;
    g.fill(p);
  }

  limb(A, J, B, W, ini = 0, fim = 1, cap = 3) {
    const l = (a, b, u) => [a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u],
      a = l(A, J, 0.7),
      b = l(J, B, 0.3),
      pt = (u) => {
        if (u < 0.35) return l(A, a, u / 0.35);
        if (u > 0.65) return l(b, B, (u - 0.65) / 0.35);
        const v = (u - 0.35) / 0.3,
          x = l(a, J, v),
          y = l(J, b, v);
        return l(x, y, v);
      },
      n = 18,
      P = [],
      E = [],
      D = [],
      m = W.length - 1;
    for (let i = 0; i <= n; i++) {
      const u = ini + ((fim - ini) * i) / n,
        p = pt(u),
        q = pt(Math.min(1, u + 0.01)),
        r = pt(Math.max(0, u - 0.01)),
        d = Math.atan2(q[1] - r[1], q[0] - r[0]),
        z = (i / n) * m,
        j = Math.min(m - 1, Math.floor(z)),
        f = z - j,
        e = f * f * (3 - 2 * f),
        w = W[j] + (W[j + 1] - W[j]) * e;
      P.push(p);
      E.push([p[0] + Math.sin(d) * w, p[1] - Math.cos(d) * w, d, w]);
      D.push([p[0] - Math.sin(d) * w, p[1] + Math.cos(d) * w]);
    }
    const c = new Path2D();
    c.moveTo(E[0][0], E[0][1]);
    E.forEach((e) => c.lineTo(e[0], e[1]));
    const z = E[n];
    if (cap & 2) c.arc(P[n][0], P[n][1], z[3], z[2] - Math.PI / 2, z[2] + Math.PI / 2);
    for (let i = n; i >= 0; i--) c.lineTo(D[i][0], D[i][1]);
    if (cap & 1) c.arc(P[0][0], P[0][1], E[0][3], E[0][2] + Math.PI / 2, E[0][2] + Math.PI * 1.5);
    c.closePath();
    return { c, p: P, w: Math.max(...W) };
  }

  thinLimb(g, A, J, B, W, c, ini, fim, cap) {
    const u = this.limb(A, J, B, W, ini, fim, cap);
    this.fillInk(g, u.c, c, u);
  }

  shoe(g, x, y, a, c, bota) {
    const S = this.BUILD,
      k = 1 * (0.9 + (S.g - 1) * 0.5);
    g.save();
    g.translate(x, y);
    g.rotate(a);
    g.scale(k, k);
    if (bota) this.fillInk(g, new Path2D("M-10-34L9-34L9-8C14-3 25-2 26 5L26 8L-10 8Z"), c);
    else this.fillInk(g, new Path2D("M-9.5-8C-10-3-11.5 2-10.5 7L25 7C26 2 21-1 16-2.6C11-4.4 8-7 6-10L-7-9.4C-8.4-9.4-9.4-9-9.5-8Z"), c);
    g.fillStyle = "#fff";
    g.beginPath();
    g.roundRect(-11, 5, 37.5, 4.4, 2.2);
    g.fill();
    if (!bota) {
      g.strokeStyle = "rgba(255,255,255,.75)";
      g.lineWidth = 1.3;
      g.beginPath();
      g.moveTo(8, -6.4);
      g.lineTo(11.4, -7.6);
      g.moveTo(11.4, -4);
      g.lineTo(14.6, -5.4);
      g.stroke();
    }
    g.restore();
  }

  leg(g, A, J, B, pe, fr, curta) {
    const c = this.outfit(),
      C = this.sky || {},
      w = this.BUILD.g,
      cal = fr ? c.pants : c.pantsShade,
      pel = fr ? c.skin : c.skinShade,
      t = [B[0], B[1] - 7];
    if (curta && !C.longSleeves) {
      this.thinLimb(g, A, J, t, [12 * w, 9 * w, 7.2 * w, 7.8 * w, 4.6 * w], pel);
      this.thinLimb(g, A, J, t, [4.9 * w, 5 * w], fr ? "#fff" : "#dfe6ef", 0.86, 1, 0);
      this.thinLimb(g, A, J, t, [14.6 * w, 14.2 * w, 13 * w], cal, 0, 0.4, 1);
    } else this.thinLimb(g, A, J, [B[0], B[1] - 4], [14.4 * w, 12 * w, 9.6 * w, 8.6 * w, 7.4 * w], cal, 0, 1, 1);
    this.shoe(g, B[0], B[1], pe, fr ? c.shoe : c.shoeShade, C.boots);
  }

  hand(g, x, y, a, c) {
    const k = this.BUILD.g * 0.94;
    g.save();
    g.translate(x, y);
    g.rotate(a);
    g.scale(k, k);
    this.fillInk(g, new Path2D("M-3.8-3C-5.4 3-5 9-2 11.4C1 13.4 4.6 11 4.8 6C6.4 6.6 7.6 5 7 3C6.4 .6 4.8-1.6 3.6-3Z"), c);
    g.restore();
  }

  arm(g, A, J, B, fr) {
    const c = this.outfit(),
      C = this.sky || {},
      w = this.BUILD.g,
      cm = fr ? c.shirt : c.shirtShade,
      cp = fr ? c.skin : c.skinShade,
      d = Math.atan2(B[1] - J[1], B[0] - J[0]) - Math.PI / 2;
    this.hand(g, B[0], B[1], d, cp);
    if (C.longSleeves) this.thinLimb(g, A, J, B, [9.4 * w, 8 * w, 6.8 * w, 6 * w, 5.4 * w], cm);
    else {
      this.thinLimb(g, A, J, B, [7 * w, 6.2 * w, 5.4 * w, 4.8 * w, 3.9 * w], cp);
      this.thinLimb(g, A, J, B, [9.6 * w, 9.4 * w, 8.8 * w], cm, 0, 0.33, 1);
    }
    if (fr) {
      g.strokeStyle = "rgba(12,26,66,.16)";
      g.lineWidth = 1.4;
      g.lineCap = "round";
      g.beginPath();
      const n = [-(J[1] - A[1]), J[0] - A[0]],
        m = Math.hypot(...n) || 1;
      const u = (k) => [A[0] + (J[0] - A[0]) * k + (n[0] / m) * 9 * w, A[1] + (J[1] - A[1]) * k + (n[1] / m) * 9 * w];
      g.moveTo(...u(0.12));
      g.lineTo(...u(0.6));
      g.stroke();
    }
  }

  torso(g, hx, hy, inc, L, cab, t, bal, olha) {
    const S = this.BUILD,
      c = this.outfit(),
      C = this.sky || {},
      R = (x, y) => [hx + x * Math.cos(inc) - y * Math.sin(inc), hy + x * Math.sin(inc) + y * Math.cos(inc)],
      w = S.w,
      N = R(2 * w, -L + 5),
      pa = inc * 0.55 + 0.12,
      nl = (15 + 4 * S.headSize) * 1,
      T = [N[0] + Math.sin(pa) * nl, N[1] - Math.cos(pa) * nl],
      J = [(N[0] + T[0]) / 2 + Math.sin(inc) * 2, (N[1] + T[1]) / 2],
      n = S.g * (6.6 + S.headSize * 1.2);
    const nk = this.limb(N, J, T, [n * 1.35, n, n * 0.96], 0, 1, 3);
    this.fillInk(g, nk.c, c.skin, nk);
    g.save();
    g.clip(nk.c);
    g.fillStyle = c.skinShade;
    g.globalAlpha = 0.75;
    g.beginPath();
    g.ellipse(T[0] + 5 * S.headSize, T[1] - 1, 15 * S.headSize, 10, pa, 0, 7);
    g.fill();
    g.restore();
    g.save();
    g.translate(hx, hy);
    g.rotate(inc);
    const b = C.raincoat ? 25 : 10,
      f = C.raincoat ? 4 : 0,
      p = new Path2D(
        `M${-14.5 * w - f} ${b - 1}C${-16.5 * w} ${-L * 0.3} ${-21 * w} ${-L * 0.55} ${-19 * w} ${-L + 17}C${-18 * w} ${-L + 7} ${-12 * w} ${-L + 1} ${-6 * w} ${-L - 2}Q${2 * w} ${-L + 4} ${9.6 * w} ${-L + 1}C${15 * w} ${-L + 5} ${18.6 * w} ${-L + 16} ${18 * w} ${-L + 31}C${17.4 * w} ${-L * 0.34} ${14.6 * w} ${-L * 0.16} ${15 * w + f} ${b - 1}Q0 ${b + 4} ${-14.5 * w - f} ${b - 1}Z`,
      );
    this.fillInk(g, p, c.shirt, {
      p: [
        [0, -L],
        [0, b],
      ],
      w: 19 * w,
    });
    {
      g.save();
      g.clip(p);
      const G = g.createLinearGradient(-20 * w, 0, 6 * w, 0);
      G.addColorStop(0, c.shirtShade);
      G.addColorStop(1, c.shirt);
      g.globalAlpha = 0.8;
      g.fillStyle = G;
      g.fillRect(-26 * w, -L - 6, 32 * w, L + 40);
      g.restore();
    }
    g.strokeStyle = c.shirtShade;
    g.lineWidth = 2.4;
    g.lineCap = "round";
    g.beginPath();
    g.moveTo(-6 * w, -L - 1.4);
    g.quadraticCurveTo(2 * w, -L + 4.6, 9.6 * w, -L + 1.4);
    g.stroke();
    if (C.raincoat) {
      g.strokeStyle = "rgba(120,76,4,.35)";
      g.lineWidth = 1.4;
      g.beginPath();
      g.moveTo(11 * w, -L + 6);
      g.quadraticCurveTo(14 * w, -L * 0.5, 11 * w, b);
      g.stroke();
    }
    g.restore();
    this.head(g, T[0], T[1], olha === undefined ? inc * 0.3 : olha, t, cab, bal);
    return { T, s: R(-2.5 * w, -L + 16), cy: T[1] - 16 * S.headSize };
  }

  head(g, x, y, a, t, tipo, bal) {
    const S = this.BUILD,
      c = this.outfit(),
      C = this.sky || {},
      P = (d, q) => this.fillInk(g, new Path2D(d), q),
      F = (d, q) => {
        g.fillStyle = q;
        g.fill(new Path2D(d));
      },
      T = (d, q, w) => {
        g.strokeStyle = q;
        g.lineWidth = w;
        g.stroke(new Path2D(d));
      },
      ink = "#1a1c24";
    bal += (C.windy || 0) * (1.4 + Math.sin(t * 8));
    g.save();
    g.translate(x, y);
    g.rotate(a);
    g.scale(S.headSize, S.headSize);
    g.translate(3, -15);
    g.lineCap = g.lineJoin = "round";
    // rosto
    const ro =
      "M-12-12C-8-24 11-24 13.4-11C13.9-8.4 13.6-6 14-4C14.8-1.4 17-.2 18 2.8C18.4 4.4 16.6 5 14.8 5.2C14.6 6.4 15.8 7.2 15.4 8.4C15.2 9.2 14.4 9.4 14.3 10C15.2 10.8 15 12 14.2 12.8C13.8 14 14.6 15.4 14 17.2C13 20.4 9.4 21.4 6 20.6C-2 19-9 14-12 6Z";
    P(ro, c.skin);
    g.save();
    g.clip(new Path2D(ro));
    F("M-14-14L-4-10C-6 2-3 12 6 21L-14 21Z", "rgba(160,96,60,.15)");
    const B = g.createRadialGradient(6.6, 7.4, 0, 6.6, 7.4, 5.4);
    B.addColorStop(0, "rgba(232,112,92,.36)");
    B.addColorStop(1, "rgba(232,112,92,0)");
    g.fillStyle = B;
    g.fillRect(0, 0, 14, 14);
    g.restore();
    // orelha
    P("M-6.6-2.4C-10-3.6-11.4 0-10.4 3.4C-9.6 6.4-6.4 7-5.6 4.2C-5 2-5-1.6-6.6-2.4Z", c.skin);
    T("M-8.8 .2C-7.2-.8-6.4 1.2-7.4 3", c.skinShade, 1.1);
    // olho, sobrancelha e sorriso
    const pis = (t * 0.24) % 1 > 0.965 ? 0.15 : 1;
    g.fillStyle = "#231a18";
    g.beginPath();
    g.ellipse(10, -2.2, 1.35, 1.9 * pis, 0, 0, 7);
    g.fill();
    T("M5.6-9.4C7.8-11 10.8-10.9 13-9.2", c.hair, 2.1);
    F("M14.2 9.9C11.8 10.6 9 10.2 7 8.8C7.8 12.8 11.8 13.8 14.2 9.9Z", "#fff");
    T("M14.3 9.9C11.8 10.7 8.8 10.2 6.6 8.4M7.2 9.4C8 12.9 11.8 13.7 14.1 10.4", "#9a5145", 0.95);
    // cabelo: laterais curtas e topo ondulado
    const m = bal * 1.1,
      q = (v) => (v + m).toFixed(1),
      cob = !!tipo;
    P(
      "M-3.6-13C-4.4-8-3.4-3-4 2C-5.4 1-5.4-3-7.4-4C-10.4-5-11.8-1-11 3C-10.6 5.4-9.8 6.6-10.6 8.6C-15-.4-18-4-17.4-12C-17-18-8-22-3.6-13Z",
      c.hairLight,
    );
    if (!cob) {
      P(
        `M-16.6-6C-20.6-10-20.4-16-17.4-19C-18.6-24-14-28-9.6-27.4C-7.4-32 -.6-33.4 3-30.6C7-34 14-32.4 15.4-27.8C20-27.4 ${q(21)}-21 ${q(18.4)}-17.4C${q(18.4)}-14 ${q(16)}-12.2 13.6-11.4C10.6-14.6 7-12.8 3.6-13C2-11-.6-10-3-10C-5-13-9-13.6-12-12C-14.4-11-15.4-8.6-16.6-6Z`,
        c.hair,
      );
      T("M-13.6-16C-13-21-9-24-4.6-24.6M-5-14.6C-3.4-20.4 1-24.6 6.6-25.6M5-15.6C6.4-20 10-23 14-23.6", "rgba(170,182,214,.2)", 1.2);
    }
    // óculos
    g.fillStyle = C.sunny ? "#232838" : "rgba(226,238,255,.3)";
    g.strokeStyle = ink;
    g.lineWidth = 1.35;
    g.beginPath();
    g.ellipse(9.2, -2, 4.9, 5.1, 0, 0, 7);
    g.fill();
    g.stroke();
    T("M4.3-3L-6.6-1.6M14-2.8L14.6-2.4", ink, 1.35);
    if (C.sunny) T("M7-2L9.4-4.8", "rgba(255,255,255,.5)", 1.1);
    if (tipo === "cap") {
      P("M-18-9C-20-30 8-34 14.6-12.6C4-15.4-8-14-18-9Z", "#f4f7fb");
      P("M6-14.6C18-18 26-14.6 29-10.4C21-11.6 14-11.6 7.6-11Z", "#d5deea");
    }
    if (tipo === "capa") {
      const K = "M-19-7C-22-31 9-37 17-13.4C6-16.4-8-14.6-19-7Z";
      P(K, "#f7be3c");
      g.save();
      g.clip(new Path2D(K));
      T("M-10-14.6C-10.6-20-8-25-4-28M-1-16.2C-1.4-21.4 .8-26.4 4-29M7.4-15.8C7-20 8.4-24 10.6-26", "#c98d17", 2);
      g.restore();
      T("M-6-12C-6.6 0-3 13 6 20.6", "#2a3a5c", 1.2);
    }
    if (tipo === "hood") {
      P("M15.4-14.6C14-31-7-36-18-25C-27-15-24 6-20 27L4 27C-4 19-7.4 10-5.6 0C-4-9 5-14 15.4-14.6Z", "#f7be3c");
      T("M4 27C-4 19-7.4 10-5.6 0C-4-9 5-14 15.4-14.6", "rgba(140,90,8,.4)", 1.2);
    }
    g.restore();
  }

  body(g, f, k, t, o = {}) {
    const S = this.BUILD,
      C = this.sky || {},
      R = Math.PI / 180,
      T = Math.PI * 2,
      M = o.run ? this.GAITS.run : this.GAITS.walk,
      p = f / T,
      X = o.x || 0,
      per = (q) => {
        const a = this.pose(M.c, q) * R * k,
          d = Math.max(o.standing ? 0 : 2 * R, this.pose(M.j, q) * R * k),
          kx = Math.sin(a) * S.thigh,
          ky = Math.cos(a) * S.thigh;
        return [kx, ky, kx + Math.sin(a - d) * S.shin, ky + Math.cos(a - d) * S.shin, a - d];
      },
      A = per(p),
      B = per(p + 0.5),
      pulo = o.run ? 11 * k * Math.pow(Math.max(0, Math.cos((p - 0.46) * T * 2)), 2) : 0,
      hy = -Math.max(A[3], B[3]) - 8 - pulo,
      inc = (o.run ? M.lean : 2.5) * R * (0.4 + 0.6 * k),
      pe = (P) => Math.max(-0.12, Math.min(1.25, -P[4] * 0.85)) * (P[3] + hy > -20 ? 0.7 : 1),
      des = (P, fr) => this.leg(g, [X + (fr ? 1 : -1), hy], [X + P[0], hy + P[1]], [X + P[2], hy + P[3]], pe(P), fr, !!o.run),
      om = [X - 2.5 * S.w * Math.cos(inc) + Math.sin(inc) * (S.L - 16), hy - Math.cos(inc) * (S.L - 16) - 2.5 * S.w * Math.sin(inc)],
      br = (a, b, fr) => {
        const s = fr ? om : [om[0] + 3, om[1]],
          J = [s[0] + Math.sin(a) * S.upperArm, s[1] + Math.cos(a) * S.upperArm],
          B = [J[0] + Math.sin(b) * S.forearm, J[1] + Math.cos(b) * S.forearm];
        this.arm(g, s, J, B, fr);
        return [B[0] + Math.sin(b) * 5, B[1] + Math.cos(b) * 5];
      },
      sw = (q) => {
        const a = this.pose(M.b, q) * R * k;
        return [a, a + M.e * R * (o.run ? 0.3 + 0.7 * k : 1)];
      };
    br(...(o.backArm || sw(p + 0.5)), false);
    des(B, false);
    des(A, true);
    const h = this.torso(g, X, hy, inc, S.L, o.headwear, t, Math.sin(f * 2 - 0.8) * k);
    const m = br(...(o.frontArm || sw(p)), true);
    return { m, cy: h.cy, cx: h.T[0], s: om };
  }

  umbrella(g, P, m) {
    const X = m[0],
      Y = P.cy - 50 * Math.max(0.9, this.BUILD.headSize * 0.95),
      c = this.outfit();
    g.strokeStyle = "#33455f";
    g.lineWidth = 3.6;
    g.lineCap = "round";
    g.beginPath();
    g.moveTo(X, m[1] + 16);
    g.lineTo(X, Y);
    g.stroke();
    this.hand(g, m[0] - 1, m[1] + 5, Math.PI, c.skin);
    const p = new Path2D(
        `M${X - 92} ${Y + 30}C${X - 78} ${Y - 20} ${X - 34} ${Y - 30} ${X} ${Y - 30}C${X + 34} ${Y - 30} ${X + 78} ${Y - 20} ${X + 92} ${Y + 30}Q${X + 69} ${Y + 13} ${X + 46} ${Y + 30}Q${X + 23} ${Y + 13} ${X} ${Y + 30}Q${X - 23} ${Y + 13} ${X - 46} ${Y + 30}Q${X - 69} ${Y + 13} ${X - 92} ${Y + 30}Z`,
      ),
      G = g.createLinearGradient(X - 90, 0, X + 90, 0);
    G.addColorStop(0, "#e2a324");
    G.addColorStop(0.5, "#f7be3c");
    G.addColorStop(1, "#fbd474");
    this.fillInk(g, p, G);
    g.strokeStyle = "rgba(150,96,10,.35)";
    g.lineWidth = 1.5;
    for (const o of [-46, 0, 46]) {
      g.beginPath();
      g.moveTo(X, Y - 30);
      g.quadraticCurveTo(X + o * 0.9, Y - 18, X + o, Y + 28);
      g.stroke();
    }
  }

  bicycle(g, f, k, t) {
    const S = this.BUILD,
      T = Math.PI * 2,
      r = 54,
      x1 = -96,
      x2 = 100,
      y = -r,
      cr = "#1b2a45",
      pd = [-8, y + 4],
      a = f * 0.8,
      q = [-37, -164],
      mao = [86, -171],
      pe = (o) => [pd[0] + Math.cos(a + o) * 20, pd[1] + Math.sin(a + o) * 20],
      ln = (P, w, cc) => {
        g.strokeStyle = cc;
        g.lineWidth = w;
        g.lineCap = g.lineJoin = "round";
        g.beginPath();
        P.forEach((z) => g.lineTo(z[0], z[1]));
        g.stroke();
      },
      IK = (A, B, l1, l2, s) => {
        const dx = B[0] - A[0],
          dy = B[1] - A[1],
          D = Math.hypot(dx, dy),
          u = Math.max(1, (D + 2) / (l1 + l2));
        l1 *= u;
        l2 *= u;
        const z = (l1 * l1 - l2 * l2 + D * D) / (2 * D),
          h = Math.sqrt(Math.max(0, l1 * l1 - z * z));
        return [A[0] + (dx / D) * z + (dy / D) * h * s, A[1] + (dy / D) * z - (dx / D) * h * s];
      },
      roda = (X) => {
        g.strokeStyle = cr;
        g.lineWidth = 6;
        g.beginPath();
        g.arc(X, y, r - 3, 0, 7);
        g.stroke();
        g.strokeStyle = "rgba(120,138,165,.9)";
        g.lineWidth = 2;
        g.beginPath();
        g.arc(X, y, r - 8, 0, 7);
        g.stroke();
        g.lineWidth = 1.1;
        for (let j = 0; j < 14; j++) {
          const b = f * 1.15 + (j * T) / 14;
          g.beginPath();
          g.moveTo(X, y);
          g.lineTo(X + Math.cos(b) * (r - 8), y + Math.sin(b) * (r - 8));
          g.stroke();
        }
        g.fillStyle = cr;
        g.beginPath();
        g.arc(X, y, 5, 0, 7);
        g.fill();
      },
      perna = (o, fr) => {
        const e = pe(o),
          an = [e[0] - 5, e[1] - 9],
          J = IK(q, an, Math.max(58, S.thigh), Math.max(57, S.shin), 1);
        this.leg(g, q, J, an, 0.08 + Math.sin(a + o) * 0.16, fr, true);
        ln(
          [
            [e[0] - 9, e[1] + 1],
            [e[0] + 11, e[1] + 1],
          ],
          4,
          cr,
        );
      };
    const b = Math.sin(a * 2) * 1.1 * k,
      inc = 0.74,
      L = S.L + 7;
    ln([pd, pe(Math.PI)], 5, cr);
    perna(Math.PI, false);
    roda(x1);
    roda(x2);
    const az = "#e8634a";
    ln([[x1, y], pd, [68, -140], [-31, -132], [x1, y]], 7, az);
    ln([pd, [-37, -148]], 7, az);
    ln(
      [
        [x2, y],
        [80, -114],
        [66, -156],
      ],
      7,
      az,
    );
    ln(
      [
        [66, -156],
        [70, -166],
        [86, -166],
        [92, -158],
      ],
      5,
      cr,
    );
    ln(
      [
        [-58, -150],
        [-20, -150],
      ],
      8,
      cr,
    );
    g.strokeStyle = cr;
    g.lineWidth = 4;
    g.beginPath();
    g.arc(pd[0], pd[1], 13, 0, 7);
    g.stroke();
    const sx = q[0] + Math.sin(inc) * (L - 15) + 2,
      sy = q[1] + b - Math.cos(inc) * (L - 15) + 2,
      B = (fr) => {
        const s = [sx + (fr ? 0 : 4), sy],
          J = IK(s, mao, S.upperArm, S.forearm, -1);
        this.arm(g, s, J, [mao[0] - 4, mao[1] - 4], fr);
      };
    B(false);
    ln([pd, pe(0)], 5, cr);
    perna(0, true);
    this.torso(g, q[0], q[1] + b, inc, L, "capa", t, Math.sin(f) * k, 0.06);
    B(true);
  }

  dog(g, f, k, m, t) {
    const T = Math.PI * 2,
      p = f / T,
      ox = 158,
      br = "#fdfcf9",
      so = "#d8d2cb",
      ros = "#eeb9ae",
      b = Math.abs(Math.sin(f)) * 4 * k,
      y = -72 - b,
      CO = (x0, y0, x1, y1) => {
        const G = g.createLinearGradient(x0, y0, x1, y1);
        G.addColorStop(0, br);
        G.addColorStop(0.55, "#f6f2ed");
        G.addColorStop(1, "#d3ccc5");
        return G;
      },
      perna = (X, q, c, tr) => {
        const s = Math.sin(q * T),
          a = s * 0.5 * k,
          d = Math.max(0, Math.cos(q * T)) * 0.95 * k,
          x1 = X + Math.sin(a + (tr ? 0.24 : -0.04)) * 29,
          y1 = y + 16 + Math.cos(a) * 29,
          x2 = x1 + Math.sin(a - d * (tr ? -0.6 : 1) - (tr ? 0.26 : 0)) * 30,
          y2 = Math.min(-5, y1 + Math.cos(a - d) * 30);
        this.bone(g, X, y + 12, x1, y1, tr ? 13 : 10, 6.5, c);
        this.bone(g, x1, y1, x2, y2, 6.5, 5, c);
        g.fillStyle = c;
        g.beginPath();
        g.ellipse(x2 + 4, y2 + 1, 10, 5.8, 0, 0, 7);
        g.fill();
      };
    g.strokeStyle = this.night > 0.5 ? "#b9c7e2" : "#6d7f9d";
    g.lineWidth = 3;
    g.beginPath();
    g.moveTo(m[0], m[1]);
    g.quadraticCurveTo((m[0] + ox + 44) / 2, -46 + Math.sin(f) * 4, ox + 44, y - 18);
    g.stroke();
    perna(ox - 34, p + 0.5, so, true);
    perna(ox + 36, p, so, false);
    // rabo erguido, abanando mais quando o tempo está bom
    const ra = Math.sin(t * (4 + 8 * k)) * 0.34 * (0.25 + 0.75 * k);
    g.save();
    g.translate(ox - 46, y - 8);
    g.rotate(ra);
    g.fillStyle = CO(-20, -40, 6, 0);
    g.beginPath();
    g.moveTo(-6, 8);
    g.bezierCurveTo(-30, -4, -32, -34, -20, -56);
    g.bezierCurveTo(-12, -44, -12, -22, 8, -8);
    g.fill();
    g.restore();
    g.fillStyle = CO(ox, y - 26, ox, y + 26);
    g.beginPath();
    g.moveTo(ox - 54, y - 4);
    g.bezierCurveTo(ox - 52, y - 27, ox - 22, y - 22, ox + 8, y - 23);
    g.bezierCurveTo(ox + 34, y - 30, ox + 60, y - 22, ox + 58, y + 2);
    g.bezierCurveTo(ox + 56, y + 29, ox + 28, y + 28, ox + 10, y + 18);
    g.bezierCurveTo(ox - 14, y + 11, ox - 22, y + 22, ox - 38, y + 21);
    g.bezierCurveTo(ox - 54, y + 18, ox - 54, y + 8, ox - 54, y - 4);
    g.fill();
    perna(ox - 32, p, br, true);
    perna(ox + 38, p + 0.5, br, false);
    const hx = ox + 70,
      hy = y - 54 + Math.sin(f * 2) * 2.2 * k;
    this.bone(g, ox + 42, y - 6, hx - 6, hy + 8, 20, 16, "#faf7f3");
    g.strokeStyle = "#1c66c9";
    g.lineWidth = 7;
    g.beginPath();
    g.moveTo(ox + 34, y - 28);
    g.quadraticCurveTo(ox + 52, y - 12, ox + 70, y - 20);
    g.stroke();
    g.save();
    g.translate(hx, hy);
    g.rotate(Math.sin(f) * 0.05 * k - 0.05);
    const bal = Math.sin(f * 2 - 1) * 0.2 * k;
    // orelhas dobradas, a da esquerda mostra o rosado
    g.save();
    g.translate(20, -18);
    g.rotate(-bal * 0.6);
    g.fillStyle = so;
    g.beginPath();
    g.moveTo(-8, -4);
    g.quadraticCurveTo(14, -12, 22, 6);
    g.quadraticCurveTo(16, 14, 2, 12);
    g.fill();
    g.restore();
    g.fillStyle = CO(-10, -26, 14, 30);
    g.beginPath();
    g.moveTo(-27, -2);
    g.bezierCurveTo(-28, -26, -10, -31, 2, -30);
    g.bezierCurveTo(20, -30, 29, -16, 28, 0);
    g.bezierCurveTo(28, 14, 30, 24, 16, 28);
    g.bezierCurveTo(-4, 30, -26, 18, -27, -2);
    g.fill();
    g.save();
    g.translate(-19, -18);
    g.rotate(bal);
    g.fillStyle = "#f1ece6";
    g.beginPath();
    g.moveTo(8, -8);
    g.quadraticCurveTo(-14, -10, -25, 6);
    g.quadraticCurveTo(-16, 8, -13, 20);
    g.quadraticCurveTo(2, 18, 6, 6);
    g.fill();
    g.fillStyle = ros;
    g.beginPath();
    g.moveTo(-4, 0);
    g.quadraticCurveTo(-14, 0, -18, 6);
    g.quadraticCurveTo(-12, 8, -10, 15);
    g.quadraticCurveTo(-2, 12, -4, 0);
    g.fill();
    g.restore();
    // mancha marrom em volta do olho
    g.fillStyle = "#6a4a37";
    g.beginPath();
    g.moveTo(3, -29);
    g.bezierCurveTo(16, -33, 29, -20, 28.5, -4);
    g.bezierCurveTo(28, 6, 20, 7, 13, 2);
    g.bezierCurveTo(5, -4, 3, -16, 3, -29);
    g.fill();
    g.fillStyle = "#a88468";
    g.beginPath();
    g.ellipse(10, -19, 3, 2, 0.4, 0, 7);
    g.fill();
    // focinho, boca e nariz
    const bo = 0.35 + 0.65 * k;
    g.fillStyle = "#3a2320";
    g.beginPath();
    g.moveTo(-5, 13);
    g.quadraticCurveTo(10, 18, 24, 11);
    g.quadraticCurveTo(24, 16 + 14 * bo, 12, 18 + 13 * bo);
    g.quadraticCurveTo(0, 17 + 10 * bo, -5, 13);
    g.fill();
    g.fillStyle = "#e8788a";
    g.beginPath();
    g.ellipse(11, 17 + 7 * bo, 8, 2 + 5 * bo + Math.sin(t * 9) * k, -0.08, 0, 7);
    g.fill();
    g.fillStyle = "#fff";
    g.beginPath();
    g.ellipse(10, 8, 17, 10, -0.06, 0, 7);
    g.fill();
    g.fillStyle = "#2d1f1c";
    g.beginPath();
    g.ellipse(13, 2, 7.5, 5.6, -0.05, 0, 7);
    g.fill();
    g.fillStyle = "rgba(255,255,255,.35)";
    g.beginPath();
    g.ellipse(11, 0, 2.4, 1.3, -0.3, 0, 7);
    g.fill();
    const pis = (t * 0.27) % 1 > 0.96 ? 0.15 : 1;
    for (const [X, Y] of [
      [-9, -7],
      [17, -9],
    ]) {
      g.fillStyle = "#4a2a18";
      g.beginPath();
      g.ellipse(X, Y, 4.3, 4.6 * pis, 0, 0, 7);
      g.fill();
      g.fillStyle = "#160d0a";
      g.beginPath();
      g.ellipse(X + 0.5, Y, 2.5, 2.9 * pis, 0, 0, 7);
      g.fill();
      if (pis === 1) {
        g.fillStyle = "#fff";
        g.beginPath();
        g.arc(X + 1.6, Y - 1.8, 1.2, 0, 7);
        g.fill();
      }
    }
    g.restore();
  }

  figure(g, f, i, k, n, t, x) {
    const C = this.sky || {},
      mo = x && x.wet,
      gc = mo && !x.storm && i !== 0;
    g.lineCap = g.lineJoin = "round";
    if (i === 1) return this.bicycle(g, f, k, t);
    if (i < 4) {
      const P = this.body(g, f, k, t, { run: i === 0, headwear: C.headwear, frontArm: gc ? [0.5, 2.45] : null }),
        m = P.m;
      if (gc) this.umbrella(g, P, m);
      if (i === 3) {
        const z = this.DOG_SCALE || 1,
          X = 158 - 158 * z - (1 - z) * 40,
          M = gc ? [P.s[0] + 20, P.s[1] + 62] : m;
        g.save();
        g.translate(X, 0);
        g.scale(z, z);
        this.dog(g, f * 1.6, k, [(M[0] - X) / z, M[1] / z], t);
        g.restore();
      }
      return;
    }
    const v = this.ease("vv", (x ? x.wind : 8) / 40, 0.06),
      cr = "#5b6b85";
    g.strokeStyle = cr;
    g.lineWidth = 8;
    for (const s of [-205, 205]) {
      g.beginPath();
      g.moveTo(s, 0);
      g.lineTo(s, -262);
      g.moveTo(s - 18, -248);
      g.lineTo(s + 18, -248);
      g.stroke();
    }
    const Y = (X) => -246 + (1 - (X / 205) * (X / 205)) * (15 + Math.sin(f * 0.5) * 2);
    g.lineWidth = 2.4;
    g.beginPath();
    for (let X = -205; X <= 205; X += 10) g.lineTo(X, Y(X));
    g.stroke();
    if (mo) {
      const P = this.body(g, 0, 0.05, t, { x: -140, headwear: C.headwear, frontArm: gc ? [0.5, 2.45] : null });
      if (gc) this.umbrella(g, P, P.m);
      return;
    }
    const al = Math.sin(t * 1.4) * 0.08;
    this.body(g, 0, 0.05, t, { x: -138, headwear: C.headwear, frontArm: [1.72 + al, 2.35 + al], backArm: [1.95 - al, 2.45 - al] });
    [
      ["#2468c8", -30],
      ["#f7be3c", 62],
      ["#eef3fb", 152],
    ].forEach(([q, X], j) => {
      const w = (u) => -(v * 74 * u * u + Math.sin(f * 1.1 + j * 1.4 - u * 2.2) * (3 + v * 15) * u);
      g.save();
      g.translate(X, Y(X));
      g.scale(0.86, 0.86);
      const P = (a, b) => [a + w(b / 124), b - v * v * 18 * (b / 124)];
      g.fillStyle = q;
      g.beginPath();
      [
        [-30, 0],
        [-52, 28],
        [-36, 46],
        [-29, 38],
      ].forEach((z) => g.lineTo(...P(...z)));
      for (let u = 46; u <= 122; u += 12) g.lineTo(...P(-29, u));
      for (let a = -29; a <= 29; a += 8) g.lineTo(...P(a, 122 + Math.sin(f + j + a * 0.09) * 4));
      for (let u = 122; u >= 46; u -= 12) g.lineTo(...P(29, u));
      [
        [29, 38],
        [36, 46],
        [52, 28],
        [30, 0],
      ].forEach((z) => g.lineTo(...P(...z)));
      g.quadraticCurveTo(0, 18, -30, 0);
      g.fill();
      const G = g.createLinearGradient(-30, 0, 34, 0);
      G.addColorStop(0, "rgba(16,34,63,0)");
      G.addColorStop(1, "rgba(16,34,63,.18)");
      g.fillStyle = G;
      g.fill();
      g.fillStyle = "#d99a3d";
      g.fillRect(-26, -10, 5, 16);
      g.fillRect(21, -10, 5, 16);
      g.restore();
    });
  }

  person(g, cx, cy, z, L, t, x, n) {
    const P = Math.min(2, Math.max(1, Math.ceil(this.pixelScale * z * 2) / 2)),
      W = 760,
      H = 430,
      k = this.ease("fk", this.activity === 4 ? 0.6 : [1, 0.72, 0.42, 0.06][n], 0.06);
    this.phase =
      (this.phase || 0) +
      (this.still ? 0 : (this.activity === 0 ? 0.1 : 0.035) + (this.activity === 0 ? 0.17 : this.activity === 1 ? 0.16 : 0.1) * k);
    const N = () => {
      const c = document.createElement("canvas");
      c.width = W * P;
      c.height = H * P;
      return c;
    };
    if (!this.sprite || this.spriteScale !== P) {
      this.spriteScale = P;
      this.sprite = N();
      this.spriteShadow = N();
    }
    const q = this.sprite.getContext("2d"),
      K = this.pixelScale;
    q.setTransform(1, 0, 0, 1, 0, 0);
    q.clearRect(0, 0, W * P, H * P);
    q.setTransform(P, 0, 0, P, (W / 2) * P, (H - 40) * P);
    const no = this.night;
    this.pixelScale = P;
    this.night = 0;
    this.figure(q, this.still ? 0.8 : this.phase, this.activity, k, n, t, x);
    this.night = no;
    this.pixelScale = K;
    if (no > 0.01) {
      q.globalCompositeOperation = "source-atop";
      q.fillStyle = "rgba(12,22,56," + 0.34 * no + ")";
      q.fillRect(-W / 2, -(H - 40), W, H);
      q.globalCompositeOperation = "source-over";
    }
    const m = this.sky.wet,
      al = (0.17 * (1 - this.night) + 0.05 * this.night) * (1 - m);
    g.save();
    g.translate(cx, cy);
    g.scale(z, z);
    if (m > 0.02 && this.activity < 3) {
      g.save();
      g.scale(1, -0.42);
      g.globalAlpha = 0.2 * m;
      g.drawImage(this.sprite, -W / 2, -(H - 40), W, H);
      g.restore();
    }
    if (al > 0.005) {
      g.save();
      g.transform(1, 0, -(L.dx / 40), -0.2 - Math.min(0.2, Math.abs(L.dx) / 230), 0, 0);
      g.globalAlpha = al;
      const d = this.spriteShadow.getContext("2d");
      d.setTransform(1, 0, 0, 1, 0, 0);
      d.globalCompositeOperation = "copy";
      d.drawImage(this.sprite, 0, 0);
      d.globalCompositeOperation = "source-in";
      d.fillStyle = "#10223f";
      d.fillRect(0, 0, W * P, H * P);
      g.drawImage(this.spriteShadow, -W / 2, -(H - 40), W, H);
      g.restore();
    }
    g.drawImage(this.sprite, -W / 2, -(H - 40), W, H);
    g.restore();
    return k;
  }

  walk(g, cx, cy, z, L, t, x, n) {
    const a = this.phase || 0,
      k = this.person(g, cx, cy, z, L, t, x, n);
    if (!this.still && this.activity !== 4)
      this.distance = (this.distance || 0) + (this.phase - a) * [54, 58, 33, 33][this.activity] * k * z;
  }
}
