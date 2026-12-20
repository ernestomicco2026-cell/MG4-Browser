#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
"""Icona di MG4 Browser sul modello comune delle app MG4 (quello di MG4 Energia, ic_energia.xml):
riquadro scuro 96x96 con angoli di raggio 20 a tutta misura, simbolo bianco grande al centro e riga colorata sotto
(x 20..76, y 86..90). Colori della palette MG4: pannello notte 15171B, testo notte F2F3F5, colore dell'app
"freddo" notte 4FB3FF (Theme.java del launcher SWI68).
0.3.4 (regola comune del 14/12, modello dello Store 0.4.5): due icone.
  - scura: app/res/mipmap-*/ic_launcher.png, android:icon (riquadro 15171B, simbolo F2F3F5);
  - chiara: app/res/mipmap-*/ic_launcher_giorno.png, nel meta-data mg4.icona_giorno (riquadro E3E8F0, simbolo 111318).
  La riga colorata 4FB3FF e' uguale nelle due. Il launcher, lo Store e il Task Manager mostrano la chiara col tema giorno.
Scrive le icone in 5 densita' (48, 72, 96, 144, 192 px) con rsvg-convert.
Uso: python3 tools/make_icon.py
"""
import os, subprocess, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "app", "res")
APP = "#4FB3FF"
ICONS = {
    "ic_launcher": ("#15171B", "#F2F3F5"),         # scura: android:icon
    "ic_launcher_giorno": ("#E3E8F0", "#111318"),  # chiara: meta-data mg4.icona_giorno
}


def svg(PANEL, WHITE):
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 96 96" width="96" height="96">
  <path fill="{PANEL}" d="M20,0h56a20,20 0 0 1 20,20v56a20,20 0 0 1 -20,20h-56a20,20 0 0 1 -20,-20v-56a20,20 0 0 1 20,-20z"/>
  <g fill="none" stroke="{WHITE}" stroke-linecap="round">
    <circle cx="48" cy="45" r="28" stroke-width="6"/>
    <path d="M48,17 C59,25 63,35 63,45 C63,55 59,65 48,73 C37,65 33,55 33,45 C33,35 37,25 48,17 Z" stroke-width="5"/>
    <path d="M21,45 H75" stroke-width="5"/>
  </g>
  <path fill="{APP}" d="M20,86h56v4h-56z"/>
</svg>
"""

DENS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def main():
    with tempfile.TemporaryDirectory() as tmp:
        for name, cols in ICONS.items():
            src = os.path.join(tmp, name + ".svg")
            open(src, "w").write(svg(*cols))
            for d, px in DENS.items():
                write(src, name, d, px)


def write(src, name, d, px):
    out = os.path.join(RES, "mipmap-" + d)
    os.makedirs(out, exist_ok=True)
    dest = os.path.join(out, name + ".png")
    subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), "-o", dest, src], check=True)
    print("scritta", os.path.relpath(dest, os.path.join(HERE, "..")))


if __name__ == "__main__":
    main()
