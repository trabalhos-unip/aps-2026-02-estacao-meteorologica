import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import test from "node:test";
import vm from "node:vm";

const site = new URL("../../main/webapp/", import.meta.url), java = new URL("../../../../compartilhado/src/main/java/br/com/aps/meteorologia/model/TipoAlerta.java", import.meta.url);

/** Entrega uma mensagem ao service worker de verdade e devolve o aviso que ele mostraria. */
async function push(json) {
  const listeners = {}, shown = [];
  const self = { addEventListener: (name, run) => { listeners[name] = run; }, registration: { showNotification: async (title, options) => shown.push({ title, ...options }) } };
  vm.runInNewContext(readFileSync(new URL("sw.js", site), "utf8"), { self });
  await new Promise((resolve, reject) => listeners.push({ data: { json }, waitUntil: promise => promise.then(resolve, reject) }));
  return shown[0];
}

test("cada tipo de alerta do servidor tem a própria imagem", async () => {
  const kinds = readFileSync(java, "utf8").match(/^ {4}[A-Z_]+/gm).map(line => line.trim().toLowerCase().replaceAll("_", "-"));
  assert.equal(kinds.length, 6);
  for (const imagem of kinds) {
    const { icon } = await push(() => ({ titulo: "t", texto: "x", marca: "m", imagem }));
    assert.equal(icon, `/img/alerts/${imagem}.png`);
    assert.ok(existsSync(new URL(`.${icon}`, site)), icon);
  }
});

test("sem imagem conhecida, ou com mensagem estragada, mostra a logo", async () => {
  assert.equal((await push(() => ({ titulo: "t", imagem: "../../x" }))).icon, "/img/app/icon-192.png");
  assert.equal((await push(() => ({ titulo: "t" }))).icon, "/img/app/icon-192.png");
  assert.equal((await push(() => { throw new Error(); })).title, "Alerta do tempo");
});
