// Preferências do navegador. Usa a mesma chave da versão anterior, então ninguém perde o que já salvou.
const KEY = "meteora-ui-preferences";
const ALLOWED = { interval: ["10", "60", "300", "900", "1800"], mode: ["real", "simulado"], theme: ["auto", "claro", "escuro"] };
const DEFAULTS = { interval: "900", mode: "real", theme: "auto" };

function stored() {
  try {
    const value = JSON.parse(localStorage.getItem(KEY) || "{}");
    return value && typeof value === "object" ? value : {};
  } catch { return {}; }
}

export function readPreferences() {
  const saved = stored();
  return Object.fromEntries(Object.keys(DEFAULTS).map(name => [name, ALLOWED[name].includes(String(saved[name])) ? String(saved[name]) : DEFAULTS[name]]));
}

export function savePreferences(preferences) {
  try {
    localStorage.setItem(KEY, JSON.stringify({ ...stored(), ...preferences }));
    return true;
  } catch { return false; }
}
