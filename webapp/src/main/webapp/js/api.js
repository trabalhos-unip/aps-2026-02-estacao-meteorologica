const API_BASE = "/api/leituras";

async function request(path, base = API_BASE) {
  // Leituras e previsões mudam enquanto a aplicação está aberta. Nunca use uma
  // resposta armazenada pelo navegador/proxy para uma atualização do painel.
  const response = await fetch(`${base}${path}`, {
    headers: { Accept: "application/json", "Cache-Control": "no-cache" },
    cache: "no-store",
  });
  const body = await response.json().catch(() => null);
  if (!response.ok) throw Object.assign(new Error(body?.erro || "Não foi possível consultar os dados meteorológicos."), { status: response.status });
  return body;
}

// Cada visitante informa a própria cidade em todo pedido; sem ela, a API usa a cidade padrão.
const cityQuery = (place, start = "&") => (place ? `${start}cidade=${encodeURIComponent(place.city)}&estado=${encodeURIComponent(place.uf)}` : "");

export const leiturasApi = {
  buscarUltima: place => request(`/ultima${cityQuery(place, "?")}`),
  buscarUltimas: (limite = 100, place = null) => request(`?limite=${encodeURIComponent(limite)}${cityQuery(place)}`),
  buscarPorPeriodo: (inicio, fim, place) => request(`/periodo?inicio=${encodeURIComponent(inicio)}&fim=${encodeURIComponent(fim)}${cityQuery(place)}`),
  buscarTotal: () => request("/total"),
  buscarFonte: place => request(`/fonte${cityQuery(place, "?")}`, "/api"),
};

export const resumosDiariosApi = {
  buscarHistorico: (inicio, fim, place) => request(`/historico?inicio=${encodeURIComponent(inicio)}&fim=${encodeURIComponent(fim)}${cityQuery(place)}`, "/api/resumos-diarios"),
  buscarPrevisoes: (dias = 5, place = null) => request(`/previsoes?dias=${encodeURIComponent(dias)}${cityQuery(place)}`, "/api/resumos-diarios"),
};

export const resumosHorariosApi = {
  buscarHistorico: (inicio, fim, place) => request(`/historico?inicio=${encodeURIComponent(inicio)}&fim=${encodeURIComponent(fim)}${cityQuery(place)}`, "/api/resumos-horarios"),
  buscarPrevisoes: (inicio, fim, place) => request(`/previsoes?inicio=${encodeURIComponent(inicio)}&fim=${encodeURIComponent(fim)}${cityQuery(place)}`, "/api/resumos-horarios"),
};

async function send(method, path, content) {
  const response = await fetch(path, { method, headers: { "Content-Type": "application/json", Accept: "application/json" }, body: JSON.stringify(content) });
  if (response.ok) return;
  const body = await response.json().catch(() => null);
  throw Object.assign(new Error(body?.erro || "Não foi possível mudar os alertas. Tente de novo."), { status: response.status });
}

export const alertasApi = {
  configuracao: () => request("/configuracao", "/api/v1/alertas"),
  inscrever: inscricao => send("PUT", "/api/v1/alertas/inscricao", inscricao),
  cancelar: endpoint => send("DELETE", "/api/v1/alertas/inscricao", { endpoint }),
  testar: endpoint => send("POST", "/api/v1/alertas/teste", { endpoint }),
};

export const estacaoApi = {
  ativa: place => request(`/api/estacao${cityQuery(place, "?")}`, ""),
  sugestoes: (termo, estado = "") => request(
    `/sugestoes?termo=${encodeURIComponent(termo)}&estado=${encodeURIComponent(estado)}`,
    "/api/estacao"
  ),
  selecionar: async (cidade, estado) => {
    const response = await fetch("/api/estacao", {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json", "Cache-Control": "no-cache" },
      cache: "no-store",
      body: JSON.stringify({ cidade, estado }),
    });
    const body = await response.json().catch(() => null);
    if (!response.ok) throw new Error(body?.erro || "Não foi possível alterar a estação.");
    return body;
  },
};
