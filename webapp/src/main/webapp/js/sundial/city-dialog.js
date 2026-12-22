// Busca de cidades brasileiras. Quem escolhe o que fazer com a cidade é quem chama.
import { estacaoApi } from "../api.js?v=20261030-7";

const DELAY = 220;

export function setupCityDialog(dialog, onChoose) {
  const input = dialog.querySelector("input"), hint = dialog.querySelector(".hint"), list = dialog.querySelector(".options");
  let timer = 0, request = 0;

  const say = message => { hint.textContent = message; hint.hidden = !message; };
  const reset = () => { request++; clearTimeout(timer); input.value = ""; list.replaceChildren(); say("Digite ao menos 2 letras."); };

  async function search(term) {
    const current = ++request;
    say("Buscando…");
    try {
      const found = await estacaoApi.sugestoes(term);
      if (current !== request) return; // chegou uma busca mais nova
      const cities = found.filter(item => item.estado);
      list.replaceChildren(...cities.map(item => {
        const button = document.createElement("button"), state = document.createElement("span");
        button.type = "button"; button.append(item.cidade, state);
        state.className = "muted"; state.textContent = item.estado;
        button.addEventListener("click", () => { dialog.close(); onChoose(item.cidade, item.estado); });
        return button;
      }));
      say(cities.length ? "" : "Nenhuma cidade brasileira encontrada.");
    } catch {
      if (current === request) { list.replaceChildren(); say("Não foi possível buscar agora. Tente de novo."); }
    }
  }

  input.addEventListener("input", () => {
    clearTimeout(timer);
    const term = input.value.trim();
    if (term.length < 2) { request++; list.replaceChildren(); say("Digite ao menos 2 letras."); return; }
    timer = setTimeout(() => search(term), DELAY);
  });

  return () => { reset(); dialog.showModal(); input.focus(); };
}
