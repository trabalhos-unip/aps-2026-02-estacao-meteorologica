#!/usr/bin/env bash
# Cria o par de chaves que assina os alertas do tempo e o acrescenta ao arquivo .env indicado.
# Não faz nada se o arquivo já tiver as chaves: trocá-las obriga todos a ligar os alertas de novo.
# Uso: deploy/oracle/gerar-chaves-alerta.sh [arquivo]   (padrão: deploy/oracle/.env.oracle)
set -Eeuo pipefail

readonly ARQUIVO="${1:-$(dirname "${BASH_SOURCE[0]}")/.env.oracle}"

if [[ ! -f "$ARQUIVO" ]]; then
  echo "Arquivo não encontrado: $ARQUIVO" >&2
  exit 1
fi
if grep -Eq '^ALERTA_CHAVE_PRIVADA=.+' "$ARQUIVO"; then
  echo "As chaves dos alertas já existem."
  exit 0
fi

# A chave privada passa só pela memória: nunca vai para arquivo temporário, tela ou log.
PEM="$(openssl ecparam -name prime256v1 -genkey -noout)"
PRIVADA="$(openssl pkcs8 -topk8 -nocrypt -outform DER <<< "$PEM" | openssl base64 -A)"
# Os 65 bytes finais do DER são o ponto da chave pública, no formato que os navegadores pedem.
PUBLICA="$(openssl ec -pubout -outform DER <<< "$PEM" 2>/dev/null | tail -c 65 | openssl base64 -A | tr '+/' '-_' | tr -d '=')"
if [[ ${#PUBLICA} -ne 87 || -z "$PRIVADA" ]]; then
  echo "O openssl não gerou as chaves no formato esperado." >&2
  exit 1
fi

printf '\n# Alertas do tempo. A chave privada é SEGREDO: não copie para o Git.\nALERTA_CHAVE_PUBLICA=%s\nALERTA_CHAVE_PRIVADA=%s\n' \
  "$PUBLICA" "$PRIVADA" >> "$ARQUIVO"
echo "Chaves dos alertas criadas em $ARQUIVO."
