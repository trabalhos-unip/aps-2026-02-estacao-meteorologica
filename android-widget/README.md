# Widget do Meteora para Android

App pequeno, sem dependências em execução, com seis widgets da cidade escolhida: Medidas (temperatura, umidade, chuva e vento), Próximos 7 dias (mínima, máxima e céu), Atividades (o que dá para fazer e em que horário), Vai chover? (guarda-chuva e hora da chuva), Lua (fase da noite) e Hoje e amanhã (quanto esquenta ou esfria). Projeto Gradle separado do Maven do site; usa só a API pública.

## Compilar

Precisa do JDK 17 ou mais novo e do SDK do Android 36 (`ANDROID_HOME`).

```bash
./gradlew testDebugUnitTest lintRelease   # testes; as imagens do widget saem em app/build/previews
METEORA_WIDGET_SIGNING=/caminho/assinatura.properties ./gradlew assembleRelease
```

`assinatura.properties` tem `storeFile`, `storePassword`, `keyAlias` e `keyPassword`. A chave e esse arquivo ficam fora do repositório.

## Como está montado

- `Kind` lista os widgets. Cada um tem um receptor (`WeatherWidget`), um desenho (`Painter`) e um XML em `res/xml`. As classes dos receptores não podem mudar de nome, ou os widgets já colocados somem.
- `Card` guarda o que os desenhos têm em comum: tamanho, cantos, fotos e textos.
- `Activity` repete as regras de `activities/rules.js` do site. Mudou lá, mude aqui e gere de novo `activity-rules.json` (o comando está em `activity-rules.mjs`); o `ActivityTest` compara os dois.

## Entregar uma versão nova

1. Aumentar `versionCode` e `versionName` em `app/build.gradle`.
2. Assinar com a mesma chave. Com outra chave, o Android recusa instalar por cima.

## Como atualiza

`RefreshJob` roda a cada 15 minutos (o mínimo do Android): redesenha com a previsão guardada (sete dias, a partir de hoje) e, quando há internet, busca a nova e a leitura atual (`/api/leituras/ultima`, a mesma do site). Cada busca consulta `/api/estacao`, o que também mantém a cidade na coleta do site.

O celular pode suspender os trabalhos de um app que ninguém abre (o Samsung faz isso depois de uns três dias). Por isso há duas reservas: `updatePeriodMillis` de 30 minutos, disparado pelo próprio Android e atendido sem o agendador, e os botões de bateria na tela do app (`BatteryLimits`). Uma busca que falha não pede nova tentativa ao agendador, que a adiaria por horas; o próximo ciclo tenta de novo.
