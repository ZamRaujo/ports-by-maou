#!/usr/bin/env python3
"""Traz relatos aprovados do servidor para o catalogo (compat.json).
Uso: RELATOS_CHAVE=... python3 tools/aprovar_relatos.py [--aplicar]
Sem --aplicar, so lista os relatos novos aguardando revisao.
"""
import json, os, sys, urllib.request
URL = "https://heavenly-ports-relatos.samuel18matrys.workers.dev/v1/lista?chave=" + os.environ.get("RELATOS_CHAVE", "")
def main():
    if not os.environ.get("RELATOS_CHAVE"):
        print("Defina RELATOS_CHAVE."); return 1
    recs = json.load(urllib.request.urlopen(URL, timeout=30))
    relatos = [r for r in recs if r.get("tipo") in ("report", "relato")]
    compat = json.load(open("catalog-src/compat.json"))
    existentes = {(c.get("gameId"), c.get("device"), c.get("notes")) for c in compat}
    novos = []
    for r in relatos:
        d = r.get("dados") or {}
        chave = (d.get("gameId") or d.get("game"), d.get("device") or d.get("modelo"), d.get("notes") or d.get("notas"))
        if chave not in existentes: novos.append((r, d))
    print(f"{len(relatos)} relatos no servidor, {len(novos)} novos aguardando revisao")
    for r, d in novos: print("-", r.get("quando"), d)
    if "--aplicar" in sys.argv and novos:
        for r, d in novos:
            compat.append({"gameId": d.get("gameId") or d.get("game"), "device": d.get("device") or d.get("modelo"),
                           "soc": d.get("soc") or d.get("processador"), "ram": d.get("ram"),
                           "rating": d.get("rating") or d.get("avaliacao"), "notes": d.get("notes") or d.get("notas")})
        json.dump(compat, open("catalog-src/compat.json", "w"), ensure_ascii=False, indent=1)
        print(f"{len(novos)} relatos aplicados ao catalogo. Gere e publique o catalogo.")
    return 0
if __name__ == "__main__": raise SystemExit(main())
