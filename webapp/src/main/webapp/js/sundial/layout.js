// Onde cada peça fica na tela. O computador usa uma base de 1280x820; o celular, uma de 390 de largura em pé.
const DESKTOP = { width: 1280, height: 820 };
const PHONE = { width: 390, height: 760 };
const COMPACT = 630; // abaixo desta altura o celular dispensa a régua: deslizar o dedo e o texto do centro bastam

/** Tela em pé usa o desenho de celular (vale também para tablet em pé). */
export const isPhone = (width, height) => width < height * .9;

/** Quanto ampliar ou reduzir a base para ela ocupar a janela. */
export function screenScale(width, height) {
  if (!isPhone(width, height)) return Math.min(height / DESKTOP.height, width / DESKTOP.width);
  return Math.min(width / PHONE.width, Math.max(1, height / PHONE.height));
}

function desktopLayout(w, h) {
  const center = { x: w / 2, y: h * .478 }; // deixa a 00h livre embaixo da barra de navegação
  return {
    phone: false, center,
    dial: { cx: center.x, cy: center.y, inner: 184, outer: 260, scale: 1, labels: [38, 33], font: 15 },
    wind: { ...center, scale: 1, count: 950, fadeTop: null, fadeBottom: [h - 210, h - 140] },
    backdrop: { x: w * .68, y: h * .42, scale: 1 },
    ruler: { y: h - 62, step: 82, font: 14, visible: true },
    legend: { y: h - 128, x: 48, columns: 4, step: 186, noteX: w - 392, noteY: h - 128 },
    chart: { top: h * .56, base: h * .86, labels: h - 68, side: count => (count <= 7 ? 150 : 78), wide: 52, every: 1, clip: { x: 0, y: h * .52, width: w, height: h * .35 } },
    light: { x: w / 2, y: h * .36, scale: 1 },
    stage: {
      scene: { x: 278, y: 100, width: w - 326, height: h - 264, radius: 34 }, zoom: 1.08, figure: 278 + (w - 326) * .463, yard: 0, yardZoom: 1, lift: 0,
      sun: { x: Math.min(946, w - 334), y: 190, size: 34, drift: .06 }, gauges: { x: w - 256, y: 124, width: 184, height: 300, column: true },
      ruler: { y: h - 68, step: 82, font: 14, markFont: 13 },
    },
  };
}

function phoneLayout(w, h, { tab, measure }) {
  const top = 175, compact = h < COMPACT, wind = measure === "wind";
  const bottom = h - 98; // as medidas e o crédito dos dados ocupam a faixa de baixo
  const ruler = { y: bottom - 34, step: 62, font: 13, visible: !compact };
  // relógio: o maior que couber entre os dias e a régua
  const floor = tab === "now" && ruler.visible ? bottom - 69 : bottom - 6;
  const outer = Math.min(w * .395, (floor - top) / 2 - 24, 230), inner = outer * .715, scale = outer / 275;
  const dial = { cx: w / 2, cy: (top + floor) / 2, inner, outer, scale, labels: [24, 21], font: 12 };
  const legendY = bottom - (compact ? 84 : 156), windY = (top + legendY - 16) / 2;
  const spare = Math.max(0, h - 575), chartTop = 350 + spare * .22, base = bottom - 34;
  const center = wind ? { x: w / 2, y: windY } : tab === "history" ? { x: w / 2, y: top + 69 + spare * .08 } : { x: w / 2, y: dial.cy };
  return {
    phone: true, center, dial, ruler,
    wind: { x: w / 2, y: windY, scale: .66, count: 420, fadeTop: [60, top + 6], fadeBottom: [legendY - 40, legendY - 8] },
    backdrop: { x: w * .6, y: h * .3, scale: .66 },
    legend: { y: legendY, x: 20, columns: 2, step: (w - 20) / 2, noteX: 20, noteY: legendY + 64 },
    chart: { top: chartTop, base, labels: bottom - 14, side: count => (count <= 7 ? 40 : 24), wide: 26, every: 5, clip: { x: 0, y: chartTop - 14, width: w, height: base - chartTop + 24 } },
    light: { x: w / 2, y: tab === "activities" ? 60 : center.y, scale: .62 },
    stage: phoneStage(w, h),
  };
}

const ROOMY = 780; // a partir desta altura, a aba Atividades no celular usa o tamanho confortável
export const isRoomy = height => height >= ROOMY;

// Atividades no celular: a cena ocupa a tela toda, com os textos no céu e as horas sobre o chão
function phoneStage(w, h) {
  const roomy = isRoomy(h), lift = roomy ? 186 : 160;
  // o personagem encolhe até caber entre os textos e o chão, com o guarda-chuva aberto
  const zoom = Math.max(.5, Math.min(1.12, (h - lift - (roomy ? 245 : 222)) * .0027)), yardZoom = .85;
  return {
    bleed: true, scene: { x: 0, y: 0, width: w, height: h, radius: 0 }, zoom, lift, figure: w * .487,
    yard: Math.max(0, 243 - (w / zoom / yardZoom - 410) / 2), yardZoom, // o varal inteiro, no meio da tela
    sun: { x: w - 60, y: roomy ? 262 : 226, size: 24, drift: .05 }, gauges: null, ruler: { y: h - (roomy ? 120 : 104), step: 62, font: 15 },
  };
}

/** @param model { tab, measure }: no celular, cada aba distribui a altura de um jeito */
export const screenLayout = (w, h, model) => (isPhone(w, h) ? phoneLayout(w, h, model) : desktopLayout(w, h));
