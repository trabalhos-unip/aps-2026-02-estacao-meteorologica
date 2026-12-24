// Instalar o Meteora como app: o Chrome entrega um pedido de instalação; no iPhone, só a própria pessoa instala, pelo Safari.

/** Devolve "prompt" (botão instala na hora), "guide" (botão mostra o passo a passo) ou null (nada a oferecer). */
export function installMode({ standalone, hasPrompt, apple }) {
  if (standalone) return null;
  if (hasPrompt) return "prompt";
  return apple ? "guide" : null;
}

/** O iPad se apresenta como Mac, mas é o único "Mac" com tela de toque. */
export function isAppleMobile({ userAgent = "", maxTouchPoints = 0 }) {
  return /iPhone|iPad|iPod/.test(userAgent) || (/Macintosh/.test(userAgent) && maxTouchPoints > 1);
}

export const isAndroid = ({ userAgent = "" }) => /Android/.test(userAgent);

export function setupInstall({ onChange, onInstalled, showGuide }) {
  let prompt = null;
  const apple = isAppleMobile(navigator), display = matchMedia("(display-mode: standalone)");
  const mode = () => installMode({ standalone: display.matches || navigator.standalone === true, hasPrompt: Boolean(prompt), apple });

  window.addEventListener("beforeinstallprompt", event => {
    event.preventDefault(); // sem o aviso automático do Chrome: quem oferece é o botão em Ajustes
    prompt = event;
    onChange();
  });
  window.addEventListener("appinstalled", () => { prompt = null; onChange(); onInstalled(); });
  display.addEventListener("change", onChange);

  return {
    get available() { return mode() !== null; },
    async start() {
      if (mode() === "guide") { showGuide(); return; }
      const current = prompt;
      if (!current) return;
      prompt = null; // cada pedido só pode ser usado uma vez; o Chrome manda outro se a pessoa desistir
      await current.prompt();
      onChange();
    },
  };
}
