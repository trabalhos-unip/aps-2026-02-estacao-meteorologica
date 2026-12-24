// Alertas do tempo neste aparelho: permissão, inscrição no navegador e cadastro no servidor. Quem envia é o coletor.
import { isAppleMobile } from "./install.js";

const KEY = "meteora-alerts", WORKER = "/sw.js";
export const ALERT_KINDS = [
  ["TEMPESTADE", "Tempestade"], ["CHUVA_FORTE", "Chuva forte"], ["VENTO_FORTE", "Vento forte"],
  ["CALOR_FORTE", "Calor forte"], ["FRIO_FORTE", "Frio forte"], ["AR_SECO", "Ar seco"],
];
const DEFAULT_KINDS = ["TEMPESTADE", "CHUVA_FORTE", "VENTO_FORTE"]; // perigo imediato; os outros a pessoa marca se quiser

/** O que mostrar em Ajustes: "on", "off", "blocked", "guide" (iPhone fora da Tela de Início) ou null (sem alertas aqui). */
export function alertStatus({ serverReady, supported, apple, standalone, permission, enabled }) {
  if (!serverReady) return null;
  if (!supported) return apple && !standalone ? "guide" : null;
  if (permission === "denied") return "blocked";
  return enabled && permission === "granted" ? "on" : "off";
}

/** Marca ou desmarca um tipo, sempre na mesma ordem. */
export const toggleKind = (kinds, kind) => ALERT_KINDS.map(([id]) => id).filter(id => (id === kind ? !kinds.includes(id) : kinds.includes(id)));

export function decodeKey(text) {
  const padded = text.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(text.length / 4) * 4, "=");
  return Uint8Array.from(atob(padded), char => char.charCodeAt(0));
}

const sameKey = (subscription, key) => {
  const current = subscription.options?.applicationServerKey;
  return !current || (current.byteLength === key.length && new Uint8Array(current).every((byte, index) => byte === key[index]));
};

function readSaved() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) || "null");
    return Array.isArray(saved?.kinds) && saved.kinds.length ? saved : null;
  } catch { return null; }
}
function writeSaved(saved) {
  try {
    if (saved) localStorage.setItem(KEY, JSON.stringify(saved)); else localStorage.removeItem(KEY);
  } catch { /* sem armazenamento, o aparelho continua inscrito, mas a página não lembra disso na próxima visita */ }
}

/**
 * @param api alertasApi; @param getPlace cidade na tela, { city, uf } ou null; @param notify mostra uma mensagem curta;
 * @param showGuide abre o passo a passo de instalação do iPhone
 */
export function setupAlerts({ api, getPlace, onChange, notify, showGuide }) {
  const supported = "serviceWorker" in navigator && "PushManager" in window && "Notification" in window;
  const standalone = matchMedia("(display-mode: standalone)").matches || navigator.standalone === true;
  const apple = isAppleMobile(navigator);
  let publicKey = null, saved = readSaved(), queue = Promise.resolve();

  const status = () => alertStatus({
    serverReady: Boolean(publicKey), supported, apple, standalone, permission: supported ? Notification.permission : "default", enabled: Boolean(saved),
  });

  async function subscribe() {
    const registration = await navigator.serviceWorker.register(WORKER);
    await navigator.serviceWorker.ready;
    const key = decodeKey(publicKey), current = await registration.pushManager.getSubscription();
    if (current && sameKey(current, key)) return current;
    if (current) await current.unsubscribe(); // o servidor trocou de chave: a inscrição antiga não recebe mais nada
    return registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: key });
  }

  /** Deixa navegador e servidor iguais ao escolhido. Não faz pedido quando nada mudou desde a última vez. */
  async function register(kinds) {
    const place = getPlace();
    if (!place) throw new Error("Escolha uma cidade antes de ligar os alertas.");
    const subscription = await subscribe(), { endpoint, keys } = subscription.toJSON();
    const signature = [endpoint, place.city, place.uf, ...kinds].join("|");
    if (saved?.signature !== signature) await api.inscrever({ endpoint, p256dh: keys.p256dh, auth: keys.auth, cidade: place.city, estado: place.uf, tipos: kinds });
    saved = { kinds, signature };
    writeSaved(saved);
    return endpoint;
  }

  async function unregister() {
    const registration = supported ? await navigator.serviceWorker.getRegistration(WORKER) : null;
    const subscription = await registration?.pushManager.getSubscription();
    // quem bloqueou as notificações já não tem inscrição no navegador, mas o servidor ainda guarda o endereço
    const endpoint = subscription?.endpoint ?? saved?.signature?.split("|")[0];
    if (endpoint) await api.cancelar(endpoint); // primeiro o servidor: se falhar, a pessoa ainda vê os alertas ligados
    await subscription?.unsubscribe();
    saved = null;
    writeSaved(null);
  }

  // uma mudança por vez, na ordem em que a pessoa tocou
  const run = task => {
    queue = queue.then(task).catch(error => notify(error?.name === "AbortError" || error?.name === "NotAllowedError"
      ? "Este navegador não permitiu ligar os alertas." : error.message)).finally(onChange);
    return queue;
  };

  return {
    get status() { return status(); },
    get kinds() { return saved?.kinds ?? []; },

    async load() {
      if (!supported && !apple) return;
      publicKey = (await api.configuracao().catch(() => null))?.chavePublica ?? null;
      onChange();
    },

    turnOn() {
      if (status() === "guide") { showGuide(); return queue; }
      const permission = Notification.requestPermission(); // no iPhone, precisa sair direto do toque
      return run(async () => {
        if (await permission !== "granted") { notify("Sem a permissão do aparelho, os alertas ficam desligados."); return; }
        await register(DEFAULT_KINDS);
        notify(`Alertas ligados para ${getPlace().city}`);
      });
    },

    turnOff: () => run(async () => { await unregister(); notify("Alertas desligados"); }),

    /** Apaga o cadastro no servidor e no navegador. Devolve false se não conseguiu; o motivo já foi mostrado. */
    async erase() {
      let erased = false;
      await run(async () => { await unregister(); erased = true; });
      return erased;
    },

    toggle: kind => run(async () => {
      if (!saved) return;
      const kinds = toggleKind(saved.kinds, kind);
      if (kinds.length) { await register(kinds); return; }
      await unregister();
      notify("Alertas desligados");
    }),

    /** Pede um aviso só para este aparelho. Se o servidor não o conhece mais, refaz o cadastro e pede de novo. */
    sendTest: () => run(async () => {
      if (!saved) return;
      const endpoint = await register(saved.kinds);
      try {
        await api.testar(endpoint);
      } catch (error) {
        if (error.status !== 404) throw error;
        saved = { ...saved, signature: null };
        await api.testar(await register(saved.kinds));
      }
      notify("Aviso de teste a caminho. Deve chegar em alguns segundos.");
    }),

    /** Depois de abrir o site ou trocar de cidade: os alertas acompanham, sem avisar a pessoa. */
    sync: () => run(async () => { if (status() === "on" && getPlace()) await register(saved.kinds); }),
  };
}
