import assert from "node:assert/strict";
import test from "node:test";
import { eraseDeviceData } from "../../main/webapp/js/sundial/device-data.js";

/** Como o localStorage: as chaves são propriedades do objeto. */
function withStorage(values, run) {
  const storage = Object.assign(Object.create({ removeItem(key) { delete this[key]; } }), values);
  globalThis.localStorage = storage;
  try { return run(storage); } finally { delete globalThis.localStorage; }
}

test("apaga tudo do Meteora e não toca no resto", () => {
  withStorage({ "meteora-chosen-city": "{}", "meteora-alerts": "{}", outra: "1" }, storage => {
    assert.equal(eraseDeviceData(), true);
    assert.deepEqual(Object.keys(storage), ["outra"]);
  });
});

test("sem acesso ao armazenamento, avisa que não apagou", () => {
  assert.equal(eraseDeviceData(), false);
});
