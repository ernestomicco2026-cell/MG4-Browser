#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""Prova (0.3.4): ogni file di codice del progetto ha in cima la riga SPDX e la riga di copyright.
I file di terzi tengono la loro intestazione: sono esclusi dall'elenco TERZI qui sotto. La cartella build/ (file
generati) e' esclusa. Esce con errore se un file non va bene."""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
EXT = (".java", ".kt", ".py", ".sh")
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPY = "Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi"
# file di terzi (percorsi dalla radice del repository): oggi nessun file di codice di terzi sta nel repository;
# i testi delle loro licenze sono in licenses/
TERZI = set()
SALTA = {"build", ".git", "keys"}


def main():
    bad, n = [], 0
    for d, dirs, files in os.walk(ROOT):
        dirs[:] = [x for x in dirs if x not in SALTA]
        for f in files:
            path = os.path.join(d, f)
            rel = os.path.relpath(path, ROOT)
            if not (f.endswith(EXT) or rel == "build.sh") or rel in TERZI:
                continue
            n += 1
            head = open(path, encoding="utf-8").read().splitlines()[:4]
            if head and head[0].startswith("#!"):
                head = head[1:]
            mark = "#" if f.endswith((".py", ".sh")) else "//"
            if len(head) < 2 or head[0] != mark + " " + SPDX or head[1] != mark + " " + COPY:
                bad.append(rel)
    for b in bad:
        print("  ✗ manca la riga SPDX o di copyright:", b)
    print("righe SPDX: %d file di codice · %d senza" % (n, len(bad)))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
