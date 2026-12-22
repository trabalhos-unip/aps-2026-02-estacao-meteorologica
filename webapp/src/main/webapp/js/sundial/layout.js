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
  const center = { x: w / 2, y: h * .446 };
  return {
    phone: false, center,
    dial: { cx: center.x, cy: center.y, inner: 195, outer: 275, scale: 1, labels: [38, 33], font: 15 },
    wind: { ...center, scale: 1, count: 950, fadeTop: null, fadeBottom: [h - 210, h - 140] },
    backdrop: { x: w * .68, y: h * .42, scale: 1 },
    ruler: { y: h - 62, step: 82, font: 14, visible: true },
    legend: { y: h - 128, x: 48, columns: 4, step: 186, noteX: w - 392, noteY: h - 128 },
    chart: { top: h * .56, base: h * .86, labels: h - 68, side: count => (count <= 7 ? 150 : 78), wide: 52, every: 1, clip: { x: 0, y: h * .52, width: w, height: h * .35 } },
    light: { x: w / 2, y: h * .36, scale: 1 },
  };
}

function phoneLayout(w, h, { tab, measure }) {
  const top = 175, compact = h < COMPACT, wind = measure === "wind";
  const bottom = h - 86; // as medidas ocupam a faixa de baixo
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
    light: { x: w / 2, y: center.y, scale: .62 },
  };
}

/** @param model { tab, measure }: no celular, cada aba distribui a altura de um jeito */
export const screenLayout = (w, h, model) => (isPhone(w, h) ? phoneLayout(w, h, model) : desktopLayout(w, h));
