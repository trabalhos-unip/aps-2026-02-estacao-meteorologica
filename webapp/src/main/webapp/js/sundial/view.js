// Textos e botões por cima do desenho. A estrutura nasce uma vez; depois só o conteúdo muda.
import { isPhone, isRoomy, screenLayout, screenScale } from "./layout.js";
import { ALERT_KINDS } from "./alerts.js";
import { ICONS } from "./activities/icons.js";

// sol com nuvem, relógio que volta e engrenagem: Lucide Icons, licença ISC
const TABS = [
  ["now", "/", "Agora", "M12 2v2M4.93 4.93l1.41 1.41M20 12h2M19.07 4.93l-1.41 1.41M15.947 12.65a4 4 0 0 0-5.925-4.128M13 22H7a5 5 0 1 1 4.9-6H13a3 3 0 0 1 0 6Z"],
  ["activities", "/atividades", "Atividades", ICONS.run],
  ["history", "/historico", "Histórico", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8M3 3v5h5M12 7v5l4 2"],
  ["settings", "/configuracoes", "Ajustes", "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2zM12 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6"],
];
const SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 0 0 0-14M16 16l4.5 4.5";
const SHARE = "M12 3v12M8 7l4-4 4 4M7 11H5v10h14V11h-2";
const PIN = "M12 21s-7-6.2-7-11a7 7 0 0 1 14 0c0 4.8-7 11-7 11M12 7.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 0 0 0-5";
const CANVAS_LABEL = {
  now: "Relógio de 24 horas. Toque, role, deslize ou use as setas para trocar a hora",
  activities: "Cena da atividade com régua de horas. Toque na régua, role, deslize ou use as setas para trocar a hora",
  history: "Gráfico do histórico. Toque, role, deslize ou use as setas para trocar o dia ou a hora",
};
export const routeOf = tab => TABS.find(([id]) => id === tab)[1];
export const tabOf = path => (TABS.find(([, route]) => route === (path.replace(/\/$/, "") || "/")) || TABS[0])[0];

const chips = (name, label, options = []) => `<div class="chips" data-chips="${name}" role="group" aria-label="${label}">${options.map(([value, text]) =>
  `<button type="button" data-value="${value}" aria-pressed="false">${text}</button>`).join("")}</div>`;

const field = (label, content) => `<div><p class="muted field-label">${label}</p>${content}</div>`;

const strokeIcon = (path, size = 20) => `<svg viewBox="0 0 24 24" width="${size}" height="${size}" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${path}"/></svg>`;

const TEMPLATE = `
  <canvas class="layer back" aria-hidden="true"></canvas>
  <canvas class="layer front" tabindex="0" role="img" aria-label="Relógio de 24 horas. Toque, role, deslize ou use as setas para trocar a hora"></canvas>

  <header class="top">
    <strong class="brand">Meteora</strong>
    <div class="bar">
      <span class="bar-glow" aria-hidden="true"></span>
      <nav class="dock" aria-label="Navegação">
        <span class="dock-mark" aria-hidden="true"></span>
        ${TABS.map(([id, route, label, path]) => `<a href="${route}" data-tab="${id}"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${path}"/></svg><span>${label}</span></a>`).join("")}
      </nav>
      <button type="button" class="place" data-action="city" aria-haspopup="dialog">${strokeIcon(PIN, 18)}<span class="place-name"><span data-text="city">Carregando…</span><span data-text="uf"></span></span></button>
    </div>
  </header>

  <div class="center" data-show="data" role="status">
    <img data-src="icon" alt="" width="84" height="84">
    <p class="muted" data-text="measure"></p>
    <p class="value"><span data-text="value"></span><span class="unit" data-text="unit"></span></p>
    <p class="moment" data-text="moment"></p>
    <p class="muted detail" data-text="detail"></p>
  </div>

  <div class="measures" data-chips="measure" data-show="data" role="group" aria-label="Medida"></div>

  <section class="side" data-show="now">
    <h1 class="phrase" data-chips="hour"></h1>
    ${chips("day", "Dia")}
    <button type="button" class="ghost" data-action="now" data-show="away">Voltar para agora</button>
  </section>

  <section class="activity" data-show="activities" hidden>
    <div class="activity-text" role="status">
      <p data-text="activityMoment"></p>
      <h1 data-text="activityTitle"></h1>
      <p data-text="activityDetail"></p>
      <p class="facts"><span>Sensação <b data-text="feels"></b></span><span>Umidade <b data-text="humidity"></b></span><span data-show="rainFact">Chuva <b data-text="rainChance"></b></span><span data-show="windFact">Vento <b data-text="wind"></b></span></p>
      <p class="sr-only" data-text="activityGauges"></p>
    </div>
    <div class="activity-list" data-chips="activity" role="group" aria-label="Atividade e melhor horário"></div>
    <div class="activity-day">
      <div class="stepper" role="group" aria-label="Dia">
        <button type="button" data-action="previousDay" aria-label="Dia anterior">${strokeIcon(ICONS.previous)}</button>
        <b role="status"><span class="day-name" data-text="dayName"></span><span class="day-hour" data-text="activityMoment"></span></b>
        <button type="button" data-action="nextDay" aria-label="Próximo dia">${strokeIcon(ICONS.next)}</button>
      </div>
      <button type="button" class="back-now" data-action="now" data-show="away">Voltar para agora</button>
    </div>
  </section>

  <section class="side" data-show="history">
    <h1 data-text="historyTitle"></h1>
    <p class="average" data-show="hasHistory">Média de <b data-text="average"></b></p>
    <p class="muted" data-text="spread"></p>
    ${chips("range", "Período", [["24h", "24 horas"], ["7d", "7 dias"], ["30d", "30 dias"]])}
    <button type="button" class="ghost" data-action="table" data-show="hasHistory" aria-haspopup="dialog">Ver registros</button>
  </section>

  <section class="settings" data-show="settings">
    <h1>Ajustes</h1>
    <p class="muted" data-text="coordinates"></p>
    <div class="settings-grid">
      ${field("Cidade", `<div class="row"><b class="city" data-text="place"></b><button type="button" class="ghost" data-action="city" aria-haspopup="dialog">Trocar cidade</button></div>`)}
      ${field("Atualizar a tela a cada", chips("interval", "Atualizar a tela a cada", [["10", "10 s"], ["60", "1 min"], ["300", "5 min"], ["900", "15 min"], ["1800", "30 min"]]))}
      ${field("Origem dos dados", chips("mode", "Origem dos dados", [["real", "Real (API)"], ["simulado", "Simulado"]]))}
      ${field("Aparência", chips("theme", "Aparência", [["auto", "Automático"], ["claro", "Claro"], ["escuro", "Escuro"]]))}
      <div data-show="alerts" hidden>
        <p class="muted field-label">Alertas do tempo</p>
        <div data-show="alertsOn">${chips("alertKind", "Tipos de alerta", ALERT_KINDS)}<button type="button" class="ghost" data-action="alertsTest">Enviar aviso de teste</button> <button type="button" class="ghost" data-action="alertsOff">Desligar alertas</button>
          <button type="button" class="link" data-action="alertsPopup" data-show="alertsPopup" aria-haspopup="dialog">O aviso não abre em pop-up?</button></div>
        <div data-show="alertsOff"><button type="button" class="ghost" data-action="alertsOn">Ligar alertas</button>
          <p class="muted note">Ao ligar, guardamos o endereço de notificação deste navegador, a cidade e os tipos escolhidos, só para enviar os avisos. <a href="/privacidade#alertas">Saiba mais</a></p></div>
        <p class="muted" data-show="alertsBlocked">Bloqueados neste aparelho. Libere as notificações do Meteora nos ajustes do navegador.</p>
        <p class="muted note">A previsão pode falhar. Em emergência, ligue 199, da Defesa Civil.</p>
      </div>
      <div class="stack">
        <div data-show="install" hidden><p class="muted field-label">Aplicativo</p><button type="button" class="ghost" data-action="install">Instalar Meteora</button></div>
        ${field("Privacidade", `<div class="row"><a class="ghost" href="/privacidade">Política de privacidade</a><button type="button" class="ghost" data-action="erase" aria-haspopup="dialog">Apagar dados deste aparelho</button></div>`)}
      </div>
    </div>
    <button type="button" class="primary" data-action="save">Salvar ajustes</button>
  </section>

  <div class="empty" data-show="empty" role="status">
    <h2 data-text="emptyTitle"></h2>
    <p class="muted" data-text="emptyDetail"></p>
    <button type="button" class="ghost" data-action="retry" data-show="canRetry">Tentar de novo</button>
  </div>

  <p class="credit muted" data-show="sourceCredit">Dados do tempo: <a href="https://open-meteo.com/" target="_blank" rel="noopener">Open-Meteo</a><span data-show="moonCredit">. Lua: foto do Pexels, com a fase real de cada data.</span></p>
  <p class="toast" role="status" hidden></p>

  <dialog class="panel records" aria-labelledby="records-title">
    <div class="row spread"><h2 id="records-title">Registros</h2><button type="button" class="ghost" data-close>Fechar</button></div>
    <table><thead><tr><th scope="col">Quando</th><th scope="col">Temp. °C</th><th scope="col">Umidade %</th><th scope="col">Chuva mm</th><th scope="col">Vento km/h</th></tr></thead><tbody></tbody></table>
    <div class="row end"><span class="muted" data-text="page"></span><button type="button" class="ghost" data-page="-1">Anterior</button><button type="button" class="ghost" data-page="1">Próxima</button></div>
  </dialog>

  <dialog class="panel guide" aria-labelledby="guide-title">
    <div class="row spread"><h2 id="guide-title">Como instalar</h2><button type="button" class="ghost" data-close>Fechar</button></div>
    <ol>
      <li>No Safari, toque em Compartilhar ${strokeIcon(SHARE)}<span class="muted">Se o botão não aparecer, abra o menu ao lado do endereço.</span></li>
      <li>Escolha “Adicionar à Tela de Início”<span class="muted">Se não estiver na lista, toque antes em “Ver Mais”.</span></li>
      <li>Toque em “Adicionar”<span class="muted">Se houver a opção de abrir como app, deixe ligada.</span></li>
    </ol>
  </dialog>

  <dialog class="panel guide popup-guide" aria-labelledby="popup-guide-title">
    <div class="row spread"><h2 id="popup-guide-title">Avisos em pop-up</h2><button type="button" class="ghost" data-close>Fechar</button></div>
    <ol>
      <li>Abra Configurações do celular e toque em “Notificações”</li>
      <li>No Samsung, entre em “Configurações avançadas” e ligue “Gerenciar categorias de notificações”<span class="muted">Depois, volte para “Notificações”. Em outros celulares, pule este passo.</span></li>
      <li>Em “Notificações de apps”, escolha Meteora<span class="muted">Se você não instalou o Meteora, escolha Chrome.</span></li>
      <li>Abra a categoria de avisos do Meteora<span class="muted">No Chrome, ela tem o endereço deste site.</span></li>
      <li>Escolha “Alertar” e ligue o pop-up<span class="muted">Em alguns celulares, a opção se chama “Exibir na tela”.</span></li>
    </ol>
    <p class="muted note">Os nomes mudam um pouco de um celular para outro. No fim, envie um aviso de teste para conferir.</p>
  </dialog>

  <dialog class="panel erase" aria-labelledby="erase-title">
    <h2 id="erase-title">Apagar dados deste aparelho?</h2>
    <p class="note">Os alertas são desligados e o cadastro deles sai do servidor. A cidade, as cidades recentes e os ajustes salvos neste navegador também são apagados.</p>
    <div class="row end"><button type="button" class="ghost" data-close>Cancelar</button><button type="button" class="primary" data-action="eraseConfirm">Apagar</button></div>
  </dialog>

  <dialog class="cities" aria-label="Trocar cidade">
    <label class="city-search">${strokeIcon(SEARCH, 18)}<input type="text" role="combobox" aria-label="Buscar cidade brasileira" aria-autocomplete="list" aria-expanded="true" aria-controls="city-options" placeholder="Buscar cidade" autocomplete="off" autocapitalize="words" spellcheck="false" enterkeyhint="go"></label>
    <p class="muted hint" role="status"></p>
    <div class="options"><span class="option-mark" aria-hidden="true"></span><div class="option-rows" id="city-options" role="listbox" aria-label="Cidades"></div></div>
  </dialog>`;

export class View {
  constructor(root) {
    this.root = root;
    root.innerHTML = TEMPLATE;
    this.front = root.querySelector(".front");
    this.back = root.querySelector(".back");
    this.records = root.querySelector(".records");
    this.guide = root.querySelector(".guide");
    this.popupGuide = root.querySelector(".popup-guide");
    this.erase = root.querySelector(".erase");
    this.cities = root.querySelector(".cities");
    this.toastBox = root.querySelector(".toast");
    root.querySelectorAll("dialog").forEach(dialog => {
      dialog.querySelector("[data-close]")?.addEventListener("click", () => dialog.close());
      dialog.addEventListener("click", event => { if (event.target === dialog) dialog.close(); });
    });
    const bar = root.querySelector(".bar");
    bar.addEventListener("pointermove", event => {
      const box = bar.getBoundingClientRect();
      bar.style.setProperty("--glow", `${(event.clientX - box.left) * bar.offsetWidth / box.width}px`);
    });
    this.fit();
    window.addEventListener("resize", () => this.fit());
  }

  get dialogOpen() { return this.records.open || this.cities.open || this.guide.open || this.popupGuide.open || this.erase.open; }

  /** Ajusta a tela inteira à janela, para nada ficar fora da vista. */
  fit() {
    const { innerWidth: width, innerHeight: height } = window, scale = screenScale(width, height);
    this.root.dataset.layout = isPhone(width, height) ? "phone" : "desktop";
    this.root.dataset.roomy = isRoomy(height / scale);
    this.root.style.zoom = scale;
    this.root.style.setProperty("--screen", `${height / scale}px`);
    this.place();
  }

  /** No celular, o valor do centro acompanha o lugar que o relógio, o gráfico ou o vento ocupam. */
  place() {
    const { tab, measure } = this.root.dataset;
    if (this.root.dataset.layout !== "phone" || !tab) return;
    const { center, dial } = screenLayout(this.root.clientWidth, this.root.clientHeight, { tab, measure });
    this.root.style.setProperty("--center-y", `${center.y}px`);
    this.root.style.setProperty("--center-scale", tab === "now" && measure !== "wind" ? Math.min(1.5, dial.inner / 109) : 1);
  }

  text(values) {
    for (const [name, value] of Object.entries(values)) {
      this.root.querySelectorAll(`[data-text="${name}"]`).forEach(node => { if (node.textContent !== value) node.textContent = value; });
    }
  }

  show(flags) {
    for (const [name, visible] of Object.entries(flags)) this.root.querySelectorAll(`[data-show="${name}"]`).forEach(node => { node.hidden = !visible; });
  }

  image(name, source) {
    const node = this.root.querySelector(`[data-src="${name}"]`);
    if (node.getAttribute("src") !== source) node.src = source;
  }

  options(name, list) {
    const box = this.root.querySelector(`[data-chips="${name}"]`), key = list.join("|");
    if (box.dataset.key === key) return;
    box.dataset.key = key;
    box.replaceChildren(...list.map((label, index) => {
      const button = document.createElement("button");
      button.type = "button"; button.dataset.value = index; button.textContent = label;
      return button;
    }));
  }

  /** Frase do dia: texto e, nos trechos com hora, um botão que leva o relógio até ela. */
  phrase(parts) {
    const box = this.root.querySelector(".phrase"), key = JSON.stringify(parts);
    if (box.dataset.key === key) return; // não recria os botões, para o foco do teclado continuar no lugar
    box.dataset.key = key;
    box.dataset.long = parts.reduce((length, part) => length + (part.text ?? part).length, 0) > 76; // no celular, passa de duas linhas
    box.replaceChildren(...parts.map(part => {
      if (typeof part === "string") return part;
      const button = document.createElement("button");
      button.type = "button"; button.dataset.value = part.index; button.dataset.kind = part.kind; button.textContent = part.text;
      button.setAttribute("aria-label", `${part.text}, ver ${part.clock}h no relógio`);
      return button;
    }));
  }

  measures(list) {
    const box = this.root.querySelector('[data-chips="measure"]');
    if (!box.childElementCount) {
      box.innerHTML = list.map(item => `<button type="button" data-value="${item.id}"><span><span class="muted">${item.label}</span><b></b></span><img src="${item.icon}" alt="" width="64" height="64"></button>`).join("");
    }
    list.forEach((item, index) => { const value = box.children[index].querySelector("b"); if (value.textContent !== item.value) value.textContent = item.value; });
  }

  activities(list) {
    const box = this.root.querySelector('[data-chips="activity"]');
    if (!box.childElementCount) {
      box.innerHTML = list.map(({ id, label }) => `<button type="button" data-value="${id}">${strokeIcon(ICONS[id], 25)}<span><b>${label}</b><span class="time"></span></span></button>`).join("");
    }
    list.forEach(({ time }, index) => { const node = box.children[index].querySelector(".time"); if (node.textContent !== time) node.textContent = time; });
  }

  enable(flags) {
    for (const [name, enabled] of Object.entries(flags)) this.root.querySelector(`[data-action="${name}"]`).disabled = !enabled;
  }

  /** Como choose, mas com vários botões marcados ao mesmo tempo. */
  mark(name, values) {
    this.root.querySelectorAll(`[data-chips="${name}"] button`).forEach(button => button.setAttribute("aria-pressed", String(values.includes(button.dataset.value))));
  }

  choose(name, value) {
    this.root.querySelectorAll(`[data-chips="${name}"] button`).forEach(button => {
      const chosen = button.dataset.value === String(value);
      if (chosen && button.getAttribute("aria-pressed") !== "true") this.#reveal(button);
      button.setAttribute("aria-pressed", String(chosen));
    });
  }

  // no celular os dias ficam em uma fileira que rola para o lado
  #reveal(button) {
    const row = button.parentElement;
    if (row.scrollWidth > row.clientWidth) row.scrollTo({ left: button.offsetLeft - (row.clientWidth - button.offsetWidth) / 2, behavior: "smooth" });
  }

  tab(name) {
    const index = TABS.findIndex(([id]) => id === name);
    this.root.dataset.tab = name;
    this.front.setAttribute("aria-label", CANVAS_LABEL[name] || CANVAS_LABEL.now);
    this.root.style.setProperty("--tab", index);
    this.root.querySelectorAll("[data-tab]").forEach(link => {
      if (link.dataset.tab === name) link.setAttribute("aria-current", "page"); else link.removeAttribute("aria-current");
    });
    document.title = `${TABS[index][2]} · Meteora`;
  }

  theme(dark) {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    document.querySelector('meta[name="theme-color"]')?.setAttribute("content", dark ? "#0a1226" : "#e9eff8");
  }

  shadow(x, y) {
    this.root.style.setProperty("--shadow-x", x);
    this.root.style.setProperty("--shadow-y", y);
  }

  toast(message) {
    clearTimeout(this.toastTimer);
    this.toastBox.textContent = message; this.toastBox.hidden = false;
    this.toastTimer = setTimeout(() => { this.toastBox.hidden = true; }, 3200);
  }

  table(rows, page, pages) {
    this.records.querySelector("tbody").replaceChildren(...rows.map(cells => {
      const row = document.createElement("tr");
      row.append(...cells.map(cell => Object.assign(document.createElement("td"), { textContent: cell })));
      return row;
    }));
    this.text({ page: `${page + 1} de ${pages}` });
    this.records.querySelector('[data-page="-1"]').disabled = page === 0;
    this.records.querySelector('[data-page="1"]').disabled = page >= pages - 1;
  }
}
