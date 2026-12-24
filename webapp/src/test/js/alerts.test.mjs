import assert from "node:assert/strict";
import test from "node:test";
import { alertStatus, decodeKey, setupAlerts, toggleKind } from "../../main/webapp/js/sundial/alerts.js";

const READY = { serverReady: true, supported: true, apple: false, standalone: false, permission: "granted", enabled: true };
const KEY = "BAEC"; // 3 bytes bastam para comparar

test("mostra em Ajustes só o que a pessoa pode fazer neste aparelho", () => {
  assert.equal(alertStatus(READY), "on");
  assert.equal(alertStatus({ ...READY, enabled: false }), "off");
  assert.equal(alertStatus({ ...READY, permission: "default" }), "off");
  assert.equal(alertStatus({ ...READY, permission: "denied" }), "blocked");
  assert.equal(alertStatus({ ...READY, serverReady: false }), null);
  assert.equal(alertStatus({ ...READY, supported: false }), null);
});

test("no iPhone, ensina a instalar antes; já instalado e sem suporte, não oferece", () => {
  assert.equal(alertStatus({ ...READY, supported: false, apple: true }), "guide");
  assert.equal(alertStatus({ ...READY, supported: false, apple: true, standalone: true }), null);
});

test("marca e desmarca um tipo sem mudar a ordem", () => {
  assert.deepEqual(toggleKind(["CHUVA_FORTE"], "TEMPESTADE"), ["TEMPESTADE", "CHUVA_FORTE"]);
  assert.deepEqual(toggleKind(["TEMPESTADE", "CHUVA_FORTE"], "TEMPESTADE"), ["CHUVA_FORTE"]);
  assert.deepEqual(toggleKind(["TEMPESTADE"], "TEMPESTADE"), []);
});

test("lê a chave pública em base64 de URL", () => {
  assert.deepEqual([...decodeKey("-_8B")], [251, 255, 1]);
});

/** Navegador falso com o mínimo que o módulo usa. */
function browser({ permission = "granted", answer = "granted", failCancel = false, forgotten = false } = {}) {
  const calls = [], messages = [], storage = new Map();
  let subscription = null, place = { city: "Sorocaba", uf: "SP" }, count = 0;
  const pushManager = {
    getSubscription: async () => subscription,
    subscribe: async ({ applicationServerKey }) => {
      const endpoint = `https://push/${++count}`;
      subscription = { endpoint, options: { applicationServerKey: applicationServerKey.buffer }, toJSON: () => ({ endpoint, keys: { p256dh: "p", auth: "a" } }), unsubscribe: async () => { subscription = null; } };
      return subscription;
    },
  };
  const registration = { pushManager }, Notification = { permission, requestPermission: async () => (Notification.permission = answer) };
  const define = (name, value) => Object.defineProperty(globalThis, name, { value, configurable: true, writable: true });
  define("navigator", { userAgent: "Android", maxTouchPoints: 5, serviceWorker: { register: async () => registration, ready: Promise.resolve(registration), getRegistration: async () => registration } });
  define("window", { PushManager: class {}, Notification });
  define("Notification", Notification);
  define("matchMedia", () => ({ matches: false }));
  define("localStorage", { getItem: key => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value), removeItem: key => storage.delete(key) });
  let key = KEY;
  const start = async () => {
    const alerts = setupAlerts({
      api: {
        configuracao: async () => ({ chavePublica: key }),
        inscrever: async value => { calls.push(["put", value.endpoint, value.cidade, value.tipos.join()]); },
        cancelar: async endpoint => { if (failCancel) throw new Error("sem rede"); calls.push(["delete", endpoint]); },
        testar: async endpoint => {
          calls.push(["test", endpoint]);
          if (forgotten) { forgotten = false; throw Object.assign(new Error("não inscrito"), { status: 404 }); }
        },
      },
      getPlace: () => place, onChange() {}, notify: text => messages.push(text), showGuide() {},
    });
    await alerts.load();
    return alerts;
  };
  return { start, calls, messages, storage, move: value => { place = value; }, changeKey: value => { key = value; } };
}

test("ligar pede permissão e cadastra os três tipos de perigo imediato", async () => {
  const page = browser({ permission: "default" }), alerts = await page.start();
  await alerts.turnOn();
  assert.equal(alerts.status, "on");
  assert.deepEqual(page.calls, [["put", "https://push/1", "Sorocaba", "TEMPESTADE,CHUVA_FORTE,VENTO_FORTE"]]);
});

test("sem permissão nada é enviado ao servidor", async () => {
  const page = browser({ permission: "default", answer: "denied" }), alerts = await page.start();
  await alerts.turnOn();
  assert.equal(alerts.status, "blocked");
  assert.deepEqual(page.calls, []);
});

test("os alertas acompanham a troca de cidade e não repetem pedido igual", async () => {
  const page = browser(), alerts = await page.start();
  await alerts.turnOn();
  await alerts.sync();
  assert.equal(page.calls.length, 1);
  page.move({ city: "Natal", uf: "RN" });
  await alerts.sync();
  assert.deepEqual(page.calls.at(-1).slice(0, 3), ["put", "https://push/1", "Natal"]);
});

test("na visita seguinte lembra os tipos e refaz a inscrição se o servidor trocou de chave", async () => {
  const page = browser();
  await (await page.start()).turnOn();
  page.changeKey("BAED");
  const alerts = await page.start();
  assert.equal(alerts.status, "on");
  await alerts.sync();
  assert.equal(page.calls.at(-1)[1], "https://push/2");
});

test("desmarcar o último tipo desliga e apaga a inscrição", async () => {
  const page = browser(), alerts = await page.start();
  await alerts.turnOn();
  for (const kind of [...alerts.kinds]) await alerts.toggle(kind);
  assert.equal(alerts.status, "off");
  assert.deepEqual(page.calls.at(-1), ["delete", "https://push/1"]);
  assert.equal(page.storage.size, 0);
});

test("se o servidor não apagar, os alertas continuam aparecendo como ligados", async () => {
  const page = browser({ failCancel: true }), alerts = await page.start();
  await alerts.turnOn();
  await alerts.turnOff();
  assert.equal(alerts.status, "on");
  assert.equal(page.messages.at(-1), "sem rede");
});

test("o aviso de teste vai para este aparelho, sem repetir o cadastro", async () => {
  const page = browser(), alerts = await page.start();
  await alerts.sendTest(); // desligado: não faz nada
  assert.deepEqual(page.calls, []);
  await alerts.turnOn();
  await alerts.sendTest();
  assert.deepEqual(page.calls.map(call => call[0]), ["put", "test"]);
  assert.match(page.messages.at(-1), /a caminho/);
});

test("se o servidor esqueceu o aparelho, o teste refaz o cadastro e pede de novo", async () => {
  const page = browser({ forgotten: true }), alerts = await page.start();
  await alerts.turnOn();
  await alerts.sendTest();
  assert.deepEqual(page.calls.map(call => call[0]), ["put", "test", "put", "test"]);
  assert.match(page.messages.at(-1), /a caminho/);
});

test("apagar dados tira o cadastro do servidor mesmo com as notificações bloqueadas", async () => {
  const page = browser(), alerts = await page.start();
  await alerts.turnOn();
  (await (await navigator.serviceWorker.getRegistration()).pushManager.getSubscription()).unsubscribe(); // o navegador esquece a inscrição ao bloquear
  Notification.permission = "denied";
  assert.equal(await alerts.erase(), true);
  assert.deepEqual(page.calls.at(-1), ["delete", "https://push/1"]);
  assert.equal(page.storage.size, 0);
});

test("se o servidor não responder, apagar dados avisa e guarda o endereço para tentar de novo", async () => {
  const page = browser({ failCancel: true }), alerts = await page.start();
  await alerts.turnOn();
  assert.equal(await alerts.erase(), false);
  assert.equal(page.messages.at(-1), "sem rede");
  assert.equal(page.storage.size, 1);
});
