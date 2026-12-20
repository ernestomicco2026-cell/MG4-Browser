#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""Prova (0.3.4): ogni file di codice del progetto ha in cima la riga SPDX e la riga di copyright.
I file di terzi tengono la loro intestazione: sono esclusi dall'elenco TERZI qui sotto. La cartella build/ (file
generati) e' esclusa. Controlla anche che nel codice e nei testi dell'app non compaia il nome e cognome della persona
(regola di Ernesto: al massimo l'account ernestomicco2026-cell); escluso CLAUDE.md, che lo nomina come chi decide.
Esce con errore se un file non va bene."""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
EXT = (".java", ".kt", ".py", ".sh")
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPY = "Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi"
# file di terzi (percorsi dalla radice del repository): oggi nessun file di codice di terzi sta nel repository;
# i testi delle loro licenze sono in licenses/
TERZI = set()
SALTA = {"build", ".git", "keys"}
# nome e cognome scritti per esteso (con spazio, maiuscole o minuscole): l'account ernestomicco2026-cell va bene
NOME = re.compile("ernesto" + r"\s+" + "micco", re.IGNORECASE)
TESTI = (".java", ".kt", ".py", ".sh", ".xml", ".json", ".md", ".txt", ".properties", ".yml")
NOME_ESCLUSI = {"CLAUDE.md"}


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
    nomi, m = [], 0
    for d, dirs, files in os.walk(ROOT):
        dirs[:] = [x for x in dirs if x not in SALTA]
        for f in files:
            rel = os.path.relpath(os.path.join(d, f), ROOT)
            if not f.endswith(TESTI) or rel in NOME_ESCLUSI or rel.startswith("licenses" + os.sep) or rel == "LICENSE":
                continue
            m += 1
            for k, line in enumerate(open(os.path.join(d, f), encoding="utf-8", errors="replace"), 1):
                if NOME.search(line):
                    nomi.append("%s:%d" % (rel, k))
    for x in nomi:
        print("  ✗ nome e cognome invece dell'account ernestomicco2026-cell:", x)
    print("nome e cognome: %d file controllati · %d righe da correggere" % (m, len(nomi)))
    return 1 if bad or nomi else 0


if __name__ == "__main__":
    sys.exit(main())
