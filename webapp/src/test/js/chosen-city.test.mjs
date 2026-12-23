import assert from "node:assert/strict";
import test from "node:test";
import { readChosenCity, saveChosenCity } from "../../main/webapp/js/sundial/chosen-city.js";
import { loadReal, loadStation } from "../../main/webapp/js/sundial/source.js";

const browser = (value = null) => ({ value, getItem() { return this.value; }, setItem(key, next) { this.value = next; } });
function using(storage, run) {
  globalThis.localStorage = storage;
  try { return run(); } finally { delete globalThis.localStorage; }
}

test("cada navegador lembra a própria cidade", () => {
  const phone = browser(), computer = browser();
  using(phone, () => saveChosenCity({ city: "Campinas", uf: "SP" }));
  using(computer, () => saveChosenCity({ city: "Recife", uf: "PE" }));
  assert.deepEqual(using(phone, readChosenCity), { city: "Campinas", uf: "SP" });
  assert.deepEqual(using(computer, readChosenCity), { city: "Recife", uf: "PE" });
});

test("sem escolha, com dado estragado ou armazenamento bloqueado, usa a cidade padrão", () => {
  for (const value of [null, "{", "[]", '{"city":"Campinas"}', '{"city":"","uf":"SP"}']) assert.equal(using(browser(value), readChosenCity), null);
  const blocked = () => { throw new Error("bloqueado"); };
  using({ getItem: blocked, setItem: blocked }, () => { saveChosenCity({ city: "Santos", uf: "SP" }); assert.equal(readChosenCity(), null); });
});

const station = { cidade: "São Paulo", estado: "SP", fusoHorario: "America/Sao_Paulo", latitude: -23.5, longitude: -46.6 };
const answer = (status, body) => ({ ok: status < 400, status, json: async () => body });

test("todo pedido de dados leva a cidade do visitante", async t => {
  const urls = [];
  t.mock.method(globalThis, "fetch", async url => { urls.push(new URL(url, "http://site")); return answer(200, url.startsWith("/api/estacao") ? station : []); });
  await loadReal(await loadStation({ city: "São Paulo", uf: "SP" }));
  assert.ok(urls.length >= 4);
  for (const { searchParams } of urls) assert.deepEqual([searchParams.get("cidade"), searchParams.get("estado")], ["São Paulo", "SP"]);
});

test("cidade guardada que o banco não conhece é cadastrada de novo", async t => {
  const methods = [];
  t.mock.method(globalThis, "fetch", async (url, { method = "GET" }) => { methods.push(method); return method === "POST" ? answer(200, station) : answer(404, { erro: "x" }); });
  assert.equal((await loadStation({ city: "São Paulo", uf: "SP" })).city, "São Paulo");
  assert.deepEqual(methods, ["GET", "POST"]);
});
