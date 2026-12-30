#!/usr/bin/env python3
"""Export My Launcher's icon from the Android vectors to docs/my-launcher-icon.svg and .png. Needs rsvg-convert.

The pictures in docs/icon.* and fastlane/ are Vulcan's own and stay as they were.
"""

from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
DRAWABLE = ROOT / "app/src/main/res/drawable"
A = "{http://schemas.android.com/apk/res/android}"
SVG = ROOT / "docs/my-launcher-icon.svg"

defs, paths = [], []
for layer in ("background", "foreground"):
    for path in ET.parse(DRAWABLE / f"ic_launcher_{layer}.xml").getroot().findall("path"):
        gradient = path.find(".//gradient")
        if gradient is None:
            fill = "#" + path.get(A + "fillColor")[-6:]
        else:
            fill = f"url(#g{len(defs)})"
            at = [gradient.get(A + key) for key in ("startX", "startY", "endX", "endY")]
            start, end = (gradient.get(A + key)[-6:] for key in ("startColor", "endColor"))
            defs.append(
                f'<linearGradient id="g{len(defs)}" gradientUnits="userSpaceOnUse" '
                f'x1="{at[0]}" y1="{at[1]}" x2="{at[2]}" y2="{at[3]}">'
                f'<stop stop-color="#{start}"/><stop offset="1" stop-color="#{end}"/></linearGradient>'
            )
        paths.append(f'<path fill="{fill}" d="{path.get(A + "pathData")}"/>')
# The central 72 of 108 units is what Android shows of an adaptive icon.
SVG.write_text(
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512">\n'
    '<defs><clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="20"/></clipPath>'
    + "".join(defs) + "</defs>\n<g clip-path=\"url(#c)\">" + "".join(paths) + "</g>\n</svg>\n"
)
subprocess.run(["rsvg-convert", "-w", "512", str(SVG), "-o", str(SVG.with_suffix(".png"))], check=True)
