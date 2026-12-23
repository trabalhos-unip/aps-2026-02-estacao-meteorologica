// Recebe os alertas do tempo com o Meteora fechado. Não guarda páginas nem dados: o site sempre vem da rede.
const ICON = "/img/app/icon-192.png", BADGE = "/img/app/badge-96.png";

function readAlert(data) {
  try {
    const { titulo, texto, marca } = data.json();
    if (titulo) return { titulo, texto, marca };
  } catch { /* mensagem vazia ou estragada: o navegador exige mostrar algo mesmo assim */ }
  return { titulo: "Alerta do tempo", texto: "Abra o Meteora para ver a previsão.", marca: "agora" };
}

self.addEventListener("push", event => {
  const { titulo, texto, marca } = readAlert(event.data);
  // a marca igual troca o aviso antigo pelo novo; renotify faz o celular tocar de novo
  event.waitUntil(self.registration.showNotification(titulo, { body: texto, tag: marca, renotify: true, icon: ICON, badge: BADGE, lang: "pt-BR" }));
});

self.addEventListener("notificationclick", event => {
  event.notification.close();
  event.waitUntil((async () => {
    const [open] = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    return open ? open.focus() : self.clients.openWindow("/");
  })());
});
