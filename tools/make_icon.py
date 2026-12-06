#!/usr/bin/env python3
"""Icona di MG4 Browser sul modello comune delle app MG4 (quello di MG4 Energia, ic_energia.xml):
riquadro scuro 96x96 con angoli di raggio 20 a tutta misura, simbolo bianco grande al centro e riga colorata sotto
(x 20..76, y 86..90). Colori della palette MG4: pannello notte 15171B, testo notte F2F3F5, colore dell'app
"freddo" notte 4FB3FF (Theme.java del launcher SWI68).
Scrive app/res/mipmap-*/ic_launcher.png (48, 72, 96, 144, 192 px) con rsvg-convert.
Uso: python3 tools/make_icon.py
"""
import os, subprocess, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "app", "res")
PANEL, WHITE, APP = "#15171B", "#F2F3F5", "#4FB3FF"

SVG = f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 96 96" width="96" height="96">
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
        src = os.path.join(tmp, "icon.svg")
        open(src, "w").write(SVG)
        for d, px in DENS.items():
            out = os.path.join(RES, "mipmap-" + d)
            os.makedirs(out, exist_ok=True)
            dest = os.path.join(out, "ic_launcher.png")
            subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), "-o", dest, src], check=True)
            print("scritta", os.path.relpath(dest, os.path.join(HERE, "..")))


if __name__ == "__main__":
    main()
