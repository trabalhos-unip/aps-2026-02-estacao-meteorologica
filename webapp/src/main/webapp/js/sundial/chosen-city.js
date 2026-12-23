// A cidade deste visitante fica guardada só no navegador dele: trocar aqui não muda a de mais ninguém.
const KEY = "meteora-chosen-city";
const isText = value => typeof value === "string" && value.trim() !== "";

/** Devolve { city, uf }, ou null para quem ainda não escolheu (a API usa a cidade padrão). */
export function readChosenCity() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) || "null");
    return isText(saved?.city) && isText(saved.uf) ? { city: saved.city, uf: saved.uf } : null;
  } catch { return null; }
}

export function saveChosenCity({ city, uf }) {
  try { localStorage.setItem(KEY, JSON.stringify({ city, uf })); } catch { /* sem armazenamento, a escolha vale só para esta visita */ }
}
