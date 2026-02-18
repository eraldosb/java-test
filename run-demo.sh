#!/usr/bin/env bash
set -euo pipefail

PORT="${1:-4173}"

if ! command -v python3 >/dev/null 2>&1; then
  echo "Erro: python3 não encontrado. Instale o Python 3 para rodar o demo." >&2
  exit 1
fi

cd "$(dirname "$0")/lms-ui"
echo "Iniciando demo em: http://localhost:${PORT}"
echo "Pressione Ctrl+C para encerrar."
python3 -m http.server "${PORT}"
