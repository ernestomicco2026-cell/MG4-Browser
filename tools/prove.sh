#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
#
# Prove senza Android (0.3.4): regola dei tentativi dei pezzi della WebView, righe SPDX, testi in 8 lingue.
# Uso: tools/prove.sh   (serve Java 17+ e Python 3; esce con errore se una prova non passa)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build/prove"
rm -rf "$OUT" && mkdir -p "$OUT"

echo "==> prova dei tentativi (Java puro, classe vera Tentativi.java)"
javac -encoding UTF-8 -d "$OUT" "$ROOT/app/java/com/mg4/browser/Tentativi.java" "$ROOT/tools/prove/TentativiProva.java"
java -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.browser.TentativiProva

echo "==> righe SPDX nei file di codice"
python3 "$ROOT/tools/prove/prova_spdx.py"

echo "==> testi in 8 lingue"
python3 "$ROOT/tools/i18n.py" --controlla

echo "TUTTE LE PROVE OK"
