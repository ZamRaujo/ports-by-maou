#!/usr/bin/env python3
"""Gera nosso catálogo (schema v1) a partir de catalog-src/*.json.
Saída: catalog-dist/v1/manifest.json + games/handhelds/collections/platforms/compat.json
Uso: python3 tools/gerar_catalogo.py [imageBase]
"""
import hashlib, json, shutil, sys
from datetime import datetime, timezone
from pathlib import Path
root = Path(__file__).resolve().parent.parent
src, dist = root/"catalog-src", root/"catalog-dist"/"v1"
dist.mkdir(parents=True, exist_ok=True)
config = json.loads((src/"config.json").read_text()) if (src/"config.json").exists() else {}
image_base = sys.argv[1] if len(sys.argv) > 1 else config.get("imageBase", "https://zamraujo.github.io/ports-by-maou/img")
files = {}
_game_ids = set()
names = ["games", "handhelds", "collections", "platforms", "compat"]
# Radar MAOU: arquivo separado (apps antigos só baixam os arquivos que conhecem e ignoram este),
# então a contagem principal (files.games.count) continua sendo só os portes Android.
if (src/"radar.json").exists(): names.append("radar")
for name in names:
    items = json.loads((src/f"{name}.json").read_text())
    assert isinstance(items, list), f"{name}.json precisa ser uma lista"
    if name in ("games", "radar"):
        ids = [g.get("id") for g in items]
        assert all(ids) and len(ids) == len(set(ids)), f"{name}: id obrigatório e único"
        if name == "games": _game_ids = set(ids)
        if name == "radar":
            assert not (_game_ids & set(ids)), "radar: id repetido da lista principal"
            assert all(g.get("radarCategory") for g in items), "radar: radarCategory obrigatória"
        for g in items:
            assert g.get("name"), f"game {g.get('id')} sem name"
            gh = (g.get("links") or {}).get("github")
            if gh: assert all(gh.get(k) for k in ("owner", "repo", "url")), f"{g['id']}: github incompleto"
    data = json.dumps({"schemaVersion": 1, "count": len(items), "items": items},
                      ensure_ascii=False, separators=(",", ":")).encode()
    (dist/f"{name}.json").write_bytes(data)
    files[name] = {"path": f"v1/{name}.json", "sha256": hashlib.sha256(data).hexdigest(),
                   "bytes": len(data), "count": len(items)}
version = hashlib.sha256(json.dumps(files, sort_keys=True).encode()).hexdigest()[:16]
manifest = {"schemaVersion": 1, "version": version, "radarCount": files.get("radar", {}).get("count", 0),
            "updatedAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "imageBase": image_base, "files": files}
(dist/"manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2))
print("catálogo gerado:", version, {k: v["count"] for k, v in files.items()})

if (src/"img").exists(): shutil.copytree(src/"img", root/"catalog-dist"/"img", dirs_exist_ok=True)
