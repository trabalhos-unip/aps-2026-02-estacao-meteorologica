// Tudo que o Meteora guarda neste navegador usa o mesmo começo de nome.
const PREFIX = "meteora-";

/** Devolve false quando o navegador não deixa mexer no armazenamento. */
export function eraseDeviceData() {
  try {
    Object.keys(localStorage).filter(key => key.startsWith(PREFIX)).forEach(key => localStorage.removeItem(key));
    return true;
  } catch { return false; }
}
