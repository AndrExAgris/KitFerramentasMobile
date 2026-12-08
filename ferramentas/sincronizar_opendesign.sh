#!/usr/bin/env bash
# Copia o código do módulo Compose do Open Design (../open-design*/open-design/android/opendesign/src)
# para opendesign/src. O build.gradle.kts daqui é mantido (ajustes do AGP 9 e do BOM do app).
# Componentes novos são criados no Open Design (com o comentário [Assistente Tabuleiro] ou [Projeto Ferramentas]) e trazidos por aqui.
# Uso, na raiz do repositório:  bash ferramentas/sincronizar_opendesign.sh [pasta-do-open-design]
set -euo pipefail
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
OD="${1:-}"
if [ -z "$OD" ]; then
  for c in "$RAIZ"/../open-design*/open-design "$RAIZ"/../open-design*; do
    if [ -d "$c/android/opendesign/src" ]; then OD="$c"; break; fi
  done
fi
[ -d "$OD/android/opendesign/src" ] || { echo "Não achei o Open Design. Passe a pasta que contém android/opendesign." >&2; exit 1; }
rm -rf "$RAIZ/opendesign/src"
cp -r "$OD/android/opendesign/src" "$RAIZ/opendesign/src"
echo "Open Design copiado de $(cd "$OD" && pwd)."
