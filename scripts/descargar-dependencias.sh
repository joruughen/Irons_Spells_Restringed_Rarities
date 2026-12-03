#!/usr/bin/env bash
# Descarga desde Modrinth los jars que necesita el proyecto (están en .gitignore, no se versionan)
# y verifica su SHA-1.
#   libs/          -> necesarios para compilar
#   libs/runtime/  -> solo para levantar el servidor de pruebas (runGameTestServer / runServer)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CDN="https://cdn.modrinth.com/data"

# destino | url | sha1
DEPS=(
  "libs/irons_spellbooks-1.20.1-3.16.4.jar|$CDN/s4OWxYQQ/versions/cBUZsds9/irons_spellbooks-1.20.1-3.16.4.jar|7b41fc23ef37f9fa6f1ba747e5d24dae8ac4c3ed"
  "libs/irons_lib-1.20.1-2.4.0.jar|$CDN/9nfaJPtX/versions/GxKHQobH/irons_lib-1.20.1-2.4.0.jar|30f90c83ac5a2c0f1ccc9a11666a1d5469b524c0"
  "libs/runtime/geckolib-1.20.1-4.8.6.jar|$CDN/8BmcQJ2H/versions/l8N3pwg6/geckolib-forge-1.20.1-4.8.6.jar|ca68c29d37e658d25e4281194b2b94d980268d89"
  "libs/runtime/curios-1.20.1-5.14.1.jar|$CDN/vvuO3ImH/versions/IPQlZkz1/curios-forge-5.14.1%2B1.20.1.jar|452175b95ad3db6ff58bb8968f6bf7a9d1e0f480"
  "libs/runtime/playeranimator-1.20.1-1.0.2-rc1.jar|$CDN/gedNE4y2/versions/xe2EVE6q/player-animation-lib-forge-1.0.2-rc1%2B1.20.jar|16808f94a41d45d8e986b4e4ea6b02ba57fa058a"
  "libs/runtime/questlog-1.20.1-3.5.5.jar|$CDN/ufQYCY6N/versions/773W2HSL/questlog-forge-1.20.1-3.5.5.jar|8f35c7cbecc9ce11c74db3e341151b33f6e3aa1b"
  "libs/runtime/clothconfig-11.1.136.jar|$CDN/9s6osm5g/versions/t8TXrZvZ/cloth-config-11.1.136-forge.jar|c65d07748acc57ceb45d53b3964368b84f34d54f"
)

for entry in "${DEPS[@]}"; do
  IFS='|' read -r dest url sha <<<"$entry"
  path="$ROOT/$dest"
  if [[ -f "$path" ]] && [[ "$(sha1sum "$path" | cut -d' ' -f1)" == "$sha" ]]; then
    echo "ok        $dest"
    continue
  fi
  mkdir -p "$(dirname "$path")"
  echo "descargando $dest"
  curl -fsSL -A "irons-restricted-rarities-build" -o "$path.part" "$url"
  actual="$(sha1sum "$path.part" | cut -d' ' -f1)"
  if [[ "$actual" != "$sha" ]]; then
    rm -f "$path.part"
    echo "ERROR: SHA-1 inesperado para $dest ($actual)" >&2
    exit 1
  fi
  mv "$path.part" "$path"
done
echo "Dependencias listas."
