// Menu de trocar cidade: busca cidades brasileiras e mostra as últimas usadas. Quem escolhe o que fazer com a cidade é quem chama.
import { estacaoApi } from "../api.js?v=20261030-7";
import { readRecent, saveRecent, splitMatch, toCities, withRecent } from "./cities.js";

const DELAY = 220;
const MIN_LETTERS = 2;
const MOVES = { ArrowDown: 1, ArrowUp: -1 };

/** @param currentCity devolve { city, uf } da estação na tela, ou null */
export function setupCityDialog(dialog, onChoose, currentCity) {
  const input = dialog.querySelector("input"), hint = dialog.querySelector(".hint");
  const list = dialog.querySelector(".options"), rows = dialog.querySelector(".option-rows"), mark = dialog.querySelector(".option-mark");
  let timer = 0, request = 0, recent = readRecent(), cities = [], active = -1;
  let waiting = false; // a lista na tela ainda é da busca anterior

  const say = message => { hint.textContent = message; hint.hidden = !message; };

  function activate(index) {
    active = index;
    [...rows.children].forEach((row, position) => row.setAttribute("aria-selected", String(position === index)));
    const row = rows.children[index];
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

  function show(items, term = "") {
    cities = items; waiting = false;
    rows.replaceChildren(...items.map((item, index) => {
      const row = document.createElement("div"), name = document.createElement("span"), found = document.createElement("b"), uf = document.createElement("span");
      const [before, match, after] = splitMatch(item.city, term);
      found.textContent = match; name.append(before, found, after);
      uf.className = "uf"; uf.textContent = item.uf;
      row.id = `city-option-${index}`; row.className = "option"; row.setAttribute("role", "option");
      row.append(name, uf);
      row.addEventListener("pointermove", () => { if (active !== index) activate(index); });
      row.addEventListener("click", () => choose(item));
      return row;
    }));
    list.hidden = !items.length; list.scrollTop = 0;
    activate(items.length ? 0 : -1);
  }

  function showRecent() {
    request++;
    show(recent);
    say(recent.length ? "" : `Digite ao menos ${MIN_LETTERS} letras.`);
  }

  async function search(term) {
    const current = ++request;
    if (!cities.length) say("Buscando…");
    try {
      const found = toCities(await estacaoApi.sugestoes(term));
      if (current !== request) return; // chegou uma busca mais nova
      show(found, term);
      say(found.length ? "" : "Nenhuma cidade brasileira encontrada.");
    } catch {
      if (current === request) { show([]); say("Não foi possível buscar agora. Tente de novo."); }
    }
  }

  input.addEventListener("input", () => {
    clearTimeout(timer);
    const term = input.value.trim();
    if (term.length < MIN_LETTERS) { showRecent(); return; }
    request++; waiting = true; // descarta a resposta da busca anterior
    timer = setTimeout(() => search(term), DELAY);
  });

  input.addEventListener("keydown", event => {
    if (event.isComposing) return;
    const move = MOVES[event.key];
    if (move && cities.length) {
      event.preventDefault();
      activate((active + move + cities.length) % cities.length);
      rows.children[active].scrollIntoView({ block: "nearest" });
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
    showRecent(); // depois de abrir, para o destaque medir a posição das linhas
    input.focus();
  };
}
