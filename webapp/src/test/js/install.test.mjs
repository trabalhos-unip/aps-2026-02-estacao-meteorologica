import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import { installMode, isAndroid, isAppleMobile, setupInstall } from "../../main/webapp/js/sundial/install.js";

const IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 Version/26.0 Mobile/15E148 Safari/604.1";
const MAC = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 Version/26.0 Safari/605.1.15";
const ANDROID = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 Chrome/143.0.0.0 Mobile Safari/537.36";

test("oferece instalar só quando dá para instalar", () => {
  assert.equal(installMode({ standalone: false, hasPrompt: true, apple: false }), "prompt");
  assert.equal(installMode({ standalone: false, hasPrompt: false, apple: true }), "guide");
  assert.equal(installMode({ standalone: false, hasPrompt: false, apple: false }), null);
});

test("dentro do app já instalado, não oferece de novo", () => {
  assert.equal(installMode({ standalone: true, hasPrompt: true, apple: false }), null);
  assert.equal(installMode({ standalone: true, hasPrompt: false, apple: true }), null);
});

test("reconhece iPhone e iPad, e não confunde com Mac ou Android", () => {
  assert.equal(isAppleMobile({ userAgent: IPHONE, maxTouchPoints: 5 }), true);
  assert.equal(isAppleMobile({ userAgent: MAC, maxTouchPoints: 5 }), true);
  assert.equal(isAppleMobile({ userAgent: MAC, maxTouchPoints: 0 }), false);
  assert.equal(isAppleMobile({ userAgent: ANDROID, maxTouchPoints: 5 }), false);
});

test("no Chrome, o pedido é usado uma vez e o botão some até chegar outro", async () => {
  const page = new EventTarget(), display = Object.assign(new EventTarget(), { matches: false });
  const before = Object.getOwnPropertyDescriptor(globalThis, "navigator");
  Object.defineProperty(globalThis, "navigator", { value: { userAgent: ANDROID, maxTouchPoints: 5 }, configurable: true });
  Object.assign(globalThis, { window: page, matchMedia: () => display });
  try {
    let prompts = 0, installed = 0;
    const install = setupInstall({ onChange() {}, onInstalled: () => { installed += 1; }, showGuide: () => assert.fail("o passo a passo é só do iPhone") });
    const offer = () => page.dispatchEvent(Object.assign(new Event("beforeinstallprompt", { cancelable: true }), { prompt: async () => { prompts += 1; } }));
    assert.equal(install.available, false);
    assert.equal(offer(), false, "o aviso automático do Chrome fica desligado");
    assert.equal(install.available, true);
    await install.start(); await install.start();
    assert.equal(prompts, 1);
    assert.equal(install.available, false);
    offer();
    assert.equal(install.available, true);
    page.dispatchEvent(new Event("appinstalled"));
    assert.deepEqual([install.available, installed], [false, 1]);
  } finally {
    delete globalThis.window; delete globalThis.matchMedia;
    if (before) Object.defineProperty(globalThis, "navigator", before); else delete globalThis.navigator;
  }
});

test("o manifest tem o que o Chrome exige, com ícones do tamanho anunciado", () => {
  const root = new URL("../../main/webapp/", import.meta.url);
  const manifest = JSON.parse(readFileSync(new URL("manifest.webmanifest", root), "utf8"));
  assert.ok(manifest.name && manifest.start_url && manifest.display === "standalone");
  for (const { src, sizes } of manifest.icons) {
    const png = readFileSync(new URL(`.${src}`, root));
    assert.equal(`${png.readUInt32BE(16)}x${png.readUInt32BE(20)}`, sizes, src); // largura e altura no cabeçalho do PNG
  }
  for (const purpose of ["any", "maskable"]) assert.ok(manifest.icons.some(icon => icon.purpose === purpose && icon.sizes === "512x512"));
  assert.ok(manifest.icons.some(icon => icon.sizes === "192x192"));
});

test("o passo a passo do pop-up é só para Android", () => {
  assert.equal(isAndroid({ userAgent: ANDROID }), true);
  for (const userAgent of [IPHONE, MAC, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/143.0.0.0", undefined]) assert.equal(isAndroid({ userAgent }), false);
});
