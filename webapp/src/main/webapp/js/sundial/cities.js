// Regras da troca de cidade: últimas cidades usadas, resultados sem repetição e trecho digitado em destaque.
const KEY = "meteora-recent-cities";
const LIMIT = 5;

const sameCity = (a, b) => a.city === b.city && a.uf === b.uf;
const isCity = item => typeof item?.city === "string" && item.city !== "" && typeof item.uf === "string" && item.uf !== "";
const unique = cities => cities.filter((city, index) => cities.findIndex(other => sameCity(other, city)) === index);
// "São" e "sao" são a mesma busca. Troca letra por letra, para as posições continuarem valendo no nome original
const plain = text => Array.from(text, letter => letter.normalize("NFD")[0].toLowerCase()).join("");

/** Respostas da API que dá para usar: só cidades com estado, sem repetir. */
export const toCities = found => unique(found.map(({ cidade, estado }) => ({ city: cidade, uf: estado })).filter(isCity));

/** A cidade mais nova vai para o começo da lista. */
export const withRecent = (recent, city) => unique([city, ...recent]).slice(0, LIMIT);

/** Divide o nome em antes, trecho digitado e depois. */
export function splitMatch(name, term) {
  const start = term ? ` ${plain(name)}`.indexOf(` ${plain(term)}`) : -1;
  return start < 0 ? [name, "", ""] : [name.slice(0, start), name.slice(start, start + term.length), name.slice(start + term.length)];
}

export function readRecent() {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) || "[]");
    return Array.isArray(saved) ? unique(saved.filter(isCity)).slice(0, LIMIT) : [];
  } catch { return []; }
}

export function saveRecent(cities) {
  try { localStorage.setItem(KEY, JSON.stringify(cities)); } catch { /* sem armazenamento, a lista vale só para esta visita */ }
}
