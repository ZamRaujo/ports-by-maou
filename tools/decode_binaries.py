#!/usr/bin/env python3
import base64
from pathlib import Path
root=Path(__file__).resolve().parent.parent
for b64 in root.rglob('*.b64'):
    if '.git' in b64.parts: continue
    Path(str(b64)[:-4]).write_bytes(base64.b64decode(b64.read_text())); print(b64.relative_to(root))
