#!/usr/bin/env bash
# Copia o APK de uma versão estável deste repo (privado) para as releases públicas de
# augusto528.github.io, onde o app procura atualizações ao abrir (ui/Atualizacao.kt).
# O workflow não consegue escrever em outro repo sem uma senha; por isso roda à mão após cada release.
# Uso: scripts/espelhar-apk.sh v1.0.1
set -euo pipefail
V="$1"
ORIGEM=Augusto528/app-ufes
DESTINO=augusto528/augusto528.github.io
D=$(mktemp -d)
ID=$(gh api "repos/$ORIGEM/releases/tags/$V" --jq '.assets[] | select(.name | endswith(".apk")) | .id')
NOME=$(gh api "repos/$ORIGEM/releases/tags/$V" --jq '.assets[] | select(.name | endswith(".apk")) | .name')
gh api "repos/$ORIGEM/releases/assets/$ID" -H "Accept: application/octet-stream" > "$D/$NOME"
REL=$(gh api -X POST "repos/$DESTINO/releases" -f tag_name="$V" -f name="UFES ${V#v}" \
  -F body=@"$(dirname "$0")/../NOTAS.md" -f make_latest=true --jq .id)
gh api -X POST "https://uploads.github.com/repos/$DESTINO/releases/$REL/assets?name=$NOME" \
  -H "Content-Type: application/vnd.android.package-archive" --input "$D/$NOME" --jq .browser_download_url
