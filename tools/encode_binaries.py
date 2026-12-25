#!/usr/bin/env python3
"""Codifica arquivos binários em .b64 (texto) para o push via conector; o CI decodifica antes de compilar."""
import base64, subprocess
from pathlib import Path
root=Path(__file__).resolve().parent.parent
files=subprocess.check_output(['git','-C',str(root),'ls-files'],text=True).splitlines()
for rel in files:
    p=root/rel
    try: p.read_text()
    except Exception:
        out=Path(str(p)+'.b64'); out.write_text(base64.b64encode(p.read_bytes()).decode()); print(rel)
