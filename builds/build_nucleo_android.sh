#!/usr/bin/env bash
set -euo pipefail

# Gera o pacote AAR do núcleo Go compartilhado (nucleo/ponteandroid) para o app Android.
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PASTA_NUCLEO="$RAIZ/nucleo"
PASTA_LIBS="$RAIZ/app_android/app/libs"
SAIDA="$PASTA_LIBS/nucleo.aar"

if ! command -v gomobile >/dev/null 2>&1; then
  echo "Erro: gomobile não encontrado no PATH. Instale com: go install golang.org/x/mobile/cmd/gomobile@latest && gomobile init" >&2
  exit 1
fi

resolver_ndk() {
  if [[ -n "${ANDROID_NDK_HOME:-}" && -d "$ANDROID_NDK_HOME" ]]; then
    echo "$ANDROID_NDK_HOME"
    return 0
  fi

  local sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
  if [[ -d "$sdk/ndk" ]]; then
    local mais_recente
    mais_recente="$(find "$sdk/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1 || true)"
    if [[ -n "$mais_recente" ]]; then
      echo "$mais_recente"
      return 0
    fi
  fi
  return 1
}

NDK="$(resolver_ndk || true)"
if [[ -z "$NDK" ]]; then
  echo "Erro: Android NDK não encontrado. Instale via Android Studio / sdkmanager ou defina ANDROID_NDK_HOME." >&2
  exit 1
fi

export ANDROID_NDK_HOME="$NDK"
mkdir -p "$PASTA_LIBS"

echo "Compilando nucleo.aar (arm64, amd64) usando NDK: $NDK"
cd "$PASTA_NUCLEO"
gomobile bind -target=android/arm64,android/amd64 -androidapi 24 -o "$SAIDA" ./ponteandroid
echo "AAR gerado com sucesso em: $SAIDA"
