// Menu de trocar cidade: busca cidades brasileiras e mostra as últimas usadas. Quem escolhe o que fazer com a cidade é quem chama.
import { estacaoApi } from "../api.js?v=20261223-10";
import { CAPITALS, readRecent, recentFirst, recentOptions, saveRecent, splitMatch, toCities, withRecent, without } from "./cities.js";

const DELAY = 220;
const MIN_LETTERS = 2;
const MOVES = { ArrowDown: 1, ArrowUp: -1 };

/** @param currentCity devolve { city, uf } da estação na tela, ou null */
export function setupCityDialog(dialog, onChoose, currentCity) {
  const input = dialog.querySelector("input"), hint = dialog.querySelector(".hint");
  const list = dialog.querySelector(".options"), rows = dialog.querySelector(".option-rows"), mark = dialog.querySelector(".option-mark");
  let timer = 0, request = 0, recent = readRecent(), cities = [], options = [], active = -1;
  let waiting = false; // a lista na tela ainda é da busca anterior

  const say = message => { hint.textContent = message; hint.hidden = !message; };

  function activate(index) {
    active = index;
    options.forEach((row, position) => row.setAttribute("aria-selected", String(position === index)));
    const row = options[index];
    mark.hidden = !row;
    if (!row) { input.removeAttribute("aria-activedescendant"); return; }
    input.setAttribute("aria-activedescendant", row.id);
    mark.style.transform = `translateY(${row.offsetTop}px)`;
  }

  function choose({ city, uf }) {
    const current = currentCity();
    dialog.close();
    if (current?.city !== city || current?.uf !== uf) onChoose(city, uf);
  }

  function option(item, index, term) {
    const row = document.createElement("div"), name = document.createElement("span"), found = document.createElement("b"), uf = document.createElement("span");
    const [before, match, after] = splitMatch(item.city, term);
    found.textContent = match; name.append(before, found, after);
    uf.className = "uf"; uf.textContent = item.uf;
    row.id = `city-option-${index}`; row.className = "option"; row.setAttribute("role", "option");
    row.append(name, uf);
    row.addEventListener("pointermove", () => { if (active !== index) activate(index); });
    row.addEventListener("click", () => choose(item));
    return row;
  }

  /** @param groups [{ label, items }]; sem label, o grupo aparece sem título */
  function show(groups, term = "") {
    waiting = false; cities = groups.flatMap(({ items }) => items); options = cities.map((item, index) => option(item, index, term));
    let start = 0;
    rows.replaceChildren(...groups.filter(({ items }) => items.length).map(({ label, items }) => {
      const group = document.createElement("div");
      if (label) {
        const title = Object.assign(document.createElement("p"), { className: "option-title muted", textContent: label });
        group.setAttribute("role", "group"); group.setAttribute("aria-label", label); title.setAttribute("aria-hidden", "true");
        group.append(title);
      } else group.setAttribute("role", "presentation");
      group.append(...options.slice(start, start += items.length));
      return group;
    }));
    list.hidden = !cities.length; list.scrollTop = 0;
    activate(cities.length && term ? 0 : -1); // antes de digitar nada vem marcado, para o Enter não trocar sem querer
  }

  function showStart() {
    request++;
    const latest = recentOptions(recent, currentCity());
    show([{ label: "Recentes", items: latest }, { label: "Capitais", items: without(CAPITALS, latest) }]);
    say("");
  }

  async function search(term) {
    const current = ++request;
    if (!cities.length) say("Buscando…");
    try {
      const found = toCities(await estacaoApi.sugestoes(term));
      if (current !== request) return; // chegou uma busca mais nova
      show([{ items: recentFirst(recent, found) }], term);
      say(found.length ? "" : "Nenhuma cidade brasileira encontrada.");
    } catch {
      if (current === request) { show([]); say("Não foi possível buscar agora. Tente de novo."); }
    }
  }

  input.addEventListener("input", () => {
    clearTimeout(timer);
    const term = input.value.trim();
    if (term.length < MIN_LETTERS) { showStart(); return; }
    request++; waiting = true; // descarta a resposta da busca anterior
    timer = setTimeout(() => search(term), DELAY);
  });

  input.addEventListener("keydown", event => {
    if (event.isComposing) return;
    const move = MOVES[event.key];
    if (move && cities.length) {
      event.preventDefault();
      activate(active < 0 ? (move > 0 ? 0 : cities.length - 1) : (active + move + cities.length) % cities.length);
      options[active].scrollIntoView({ block: "nearest" });
    } else if (event.key === "Enter") {
      event.preventDefault();
      if (!waiting && cities[active]) choose(cities[active]);
    }
  });

  dialog.addEventListener("close", () => { clearTimeout(timer); request++; });

  return () => {
    const current = currentCity();
    if (current) { recent = withRecent(recent, current); saveRecent(recent); }
    clearTimeout(timer);
    input.value = "";
    dialog.showModal();
    showStart(); // depois de abrir, para o destaque medir a posição das linhas
    input.focus();
  };
}
