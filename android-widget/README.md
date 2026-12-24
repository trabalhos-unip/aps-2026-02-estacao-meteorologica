# Widget do Meteora para Android

App pequeno, sem dependências em execução, com o widget Medidas: temperatura, umidade, chance de chuva e vento da cidade escolhida. Projeto Gradle separado do Maven do site; usa só a API pública.

## Compilar

Precisa do JDK 17 ou mais novo e do SDK do Android 36 (`ANDROID_HOME`).

```bash
./gradlew testDebugUnitTest lintRelease   # testes; as imagens do widget saem em app/build/previews
METEORA_WIDGET_SIGNING=/caminho/assinatura.properties ./gradlew assembleRelease
```

`assinatura.properties` tem `storeFile`, `storePassword`, `keyAlias` e `keyPassword`. A chave e esse arquivo ficam fora do repositório.

## Entregar uma versão nova

1. Aumentar `versionCode` e `versionName` em `app/build.gradle`.
2. Assinar com a mesma chave. Com outra chave, o Android recusa instalar por cima.

## Como atualiza

`RefreshJob` roda a cada 15 minutos (o mínimo do Android): redesenha com a previsão guardada (48 horas) e, quando há internet, busca a nova e a leitura atual (`/api/leituras/ultima`, a mesma do site). Cada busca consulta `/api/estacao`, o que também mantém a cidade na coleta do site.
