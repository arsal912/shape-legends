#!/usr/bin/env python3
"""Prints a design board's markup in a compact form for implementation: SVG internals collapsed,
boilerplate removed, long attribute values trimmed. Usage: python3 tools/condense_board.py S41-ShapeDetail"""
import re, sys, os
root = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "design", "canvas", "project")
src = open(os.path.join(root, sys.argv[1] + ".dc.html")).read()
body = src.split("<x-dc>")[1].split("</x-dc>")[0]
body = re.sub(r"<helmet>.*?</helmet>", "", body, flags=re.S)
body = re.sub(r"<svg([^>]*)>(.*?)</svg>", lambda m: "[svg " + " ".join(re.findall(r'(?:width|height)="[^"]*"', m.group(1))) + " " + " ".join(re.findall(r'd="([^"]{0,60})', m.group(2))[:2]) + "]", body, flags=re.S)
body = re.sub(r"box-sizing: border-box; ", "", body)
body = re.sub(r"font-family: 'Russo One', Rubik, sans-serif", "RUSSO", body)
body = re.sub(r"display: flex; ", "flex; ", body)
body = re.sub(r"align-items: center", "ai:c", body)
body = re.sub(r"justify-content: center", "jc:c", body)
body = re.sub(r"flex-direction: column", "col", body)
body = re.sub(r"\n\s*\n", "\n", body)
print(body.strip())
script = re.search(r"class Component[\s\S]*?</script>", src)
if script and "--script" in sys.argv:
    print(script.group(0)[:6000])
