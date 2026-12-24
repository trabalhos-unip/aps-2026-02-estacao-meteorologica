// Recebe os alertas do tempo com o Meteora fechado. Não guarda páginas nem dados: o site sempre vem da rede.
const ICON = "/img/app/icon-192.png", BADGE = "/img/app/badge-96.png";
const PICTURES = ["tempestade", "chuva-forte", "vento-forte", "calor-forte", "frio-forte", "ar-seco"]; // arquivos em /img/alerts

function readAlert(data) {
  try {
    const { titulo, texto, marca, imagem } = data.json();
    if (titulo) return { titulo, texto, marca, icon: PICTURES.includes(imagem) ? `/img/alerts/${imagem}.png` : ICON };
  } catch { /* mensagem vazia ou estragada: o navegador exige mostrar algo mesmo assim */ }
  return { titulo: "Alerta do tempo", texto: "Abra o Meteora para ver a previsão.", marca: "agora", icon: ICON };
}

self.addEventListener("push", event => {
  const { titulo, texto, marca, icon } = readAlert(event.data);
  // a marca igual troca o aviso antigo pelo novo; renotify faz o celular tocar de novo
  event.waitUntil(self.registration.showNotification(titulo, { body: texto, tag: marca, renotify: true, icon, badge: BADGE, lang: "pt-BR" }));
});

self.addEventListener("notificationclick", event => {
  event.notification.close();
  event.waitUntil((async () => {
    const [open] = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    return open ? open.focus() : self.clients.openWindow("/");
  })());
});
