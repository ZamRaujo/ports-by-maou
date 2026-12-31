#!/usr/bin/env python3
"""Importa a lista de portes da fonte do catálogo (cards do index.html)
para catalog-src/games.json no formato do catálogo schema v1.
Uso: python3 tools/importar_catalogo.py [caminho/index.html]
"""
import collections, html, json, re, sys, unicodedata
from pathlib import Path

root = Path(__file__).resolve().parent.parent
default = Path("/tmp/fonte.html")
src_html = Path(sys.argv[1]) if len(sys.argv) > 1 else default
t = src_html.read_text(errors="ignore")

COUNTRIES = {"brasil": "🇧🇷 Brasil", "portugal": "🇵🇹 Portugal",
             "hispanofono": "🌎 Hispanófono — Espanha / América Latina",
             "russia": "🇷🇺 Rússia", "indonesia": "🇮🇩 Indonésia",
             "alemanha": "🇩🇪 Alemanha", "filipinas": "🇵🇭 Filipinas",
             "china": "🇨🇳 China", "polonia": "🇵🇱 Polônia", "irlanda": "🇮🇪 Irlanda", "argentina": "🇦🇷 Argentina",
             "origem-nao-declarada": "Origem não declarada"}
GENRES = {"tiro": "Tiro", "acao": "Ação", "aventura": "Aventura", "rpg": "RPG",
          "corrida": "Corrida", "plataforma": "Plataforma", "terror": "Terror",
          "estrategia": "Estratégia", "esporte": "Esporte", "luta": "Luta",
          "puzzle": "Puzzle", "simulacao": "Simulação", "arcade": "Arcade",
          "musica": "Música", "visualnovel": "Romance visual"}


TRADUCOES_REQUER = [
    (r"\bThe two\b", "Os dois"), (r"\bThe\b", "O"), (r"\byour\b", "sua"), (r"\bYour\b", "Sua"),
    (r"\bfiles\b", "arquivos"), (r"\bfile\b", "arquivo"), (r"\bcopy\b", "cópia"),
    (r"\bwith\b", "com"), (r"\band its data\b", "e seus dados"), (r"\band\b", "e"),
    (r"\bor\b", "ou"), (r"\bof\b", "de"), (r"\bfor\b", "para"), (r"\bfrom\b", "de"),
    (r"\bmobile version\b", "versão mobile"), (r"\bWorld\b", "Mundo"),
]
def traduzir_requer(texto):
    for padrao, troca in TRADUCOES_REQUER:
        texto = re.sub(padrao, troca, texto)
    return texto

def clean(s):
    return html.unescape(re.sub(r"<[^>]+>", "", s or "")).strip()

def slug(s):
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode().lower()
    return re.sub(r"[^a-z0-9]+", "-", s).strip("-")[:60] or "porte"

_old = root / "catalog-src" / "games.json"
_old_pkg = {}
if _old.exists():
    for _g in json.loads(_old.read_text()):
        if _g.get("packageName"):
            _old_pkg[_g["id"]] = _g["packageName"]
            _gh = (_g.get("links") or {}).get("github") or {}
            if _gh:
                _old_pkg[f"gh:{_gh.get('owner','').lower()}/{_gh.get('repo','').lower()}"] = _g["packageName"]

# Cards principais e cards do Radar MAOU (class="card radar", data-cat="radar <subcategoria>"):
# o Radar vai pra catalog-src/radar.json, fora da contagem principal de portes.
cards = re.findall(r'<article class="card( radar)?"([^>]*)>(.*?)</article>', t, re.S)
games, radar, seen = [], [], set()
for is_radar, attrs, body in cards:
    radar_cat = None
    if is_radar:
        m = re.search(r'data-cat="radar ([^"]+)"', attrs)
        radar_cat = m.group(1) if m else "arquivado"
    name = clean((re.search(r"<h3>(.*?)</h3>", body, re.S) or [None, ""])[1])
    if not name:
        continue
    gid = slug(name)
    base, n = gid, 2
    while gid in seen:
        gid = f"{base}-{n}"; n += 1
    seen.add(gid)
    summary = clean((re.search(r"</h3>\s*<p>(.*?)</p>", body, re.S) or [None, ""])[1])
    img = re.search(r'<img[^>]*src="img/([^"]+)"', body)
    genre = (re.search(r'data-genre="([^"]+)"', attrs) or [None, ""])[1]
    genres = [GENRES[g] for g in re.split(r"[-_ ]+", genre.lower()) if g in GENRES]
    plat = (re.search(r'data-plat-detail="[^:"]+:([^"]+)"', attrs) or [None, ""])[1]
    country = COUNTRIES.get((re.search(r'data-country="([^"]+)"', attrs) or [None, ""])[1])
    # Selo do card: "NOVO · na lista em 28 dez 2026 · v1.2.0 — 2026-12-24" -> dates.added/lastRelease.
    # Sem isso o app ordenava "Adicionados recentemente" pelo nome (todas as datas vazias).
    _meses = {"jan":1,"fev":2,"mar":3,"abr":4,"mai":5,"jun":6,"jul":7,"ago":8,"set":9,"out":10,"nov":11,"dez":12}
    _badge = clean((re.search(r'class="badge[^"]*">(.*?)</span>', body, re.S) or [None,""])[1])
    _m = re.search(r"na lista em (\d{1,2}) (\w{3}) (\d{4})", _badge)
    _added = f"{_m.group(3)}-{_meses.get(_m.group(2).lower(),1):02d}-{int(_m.group(1)):02d}" if _m else None
    _rel = re.search(r"—\s*(\d{4}-\d{2}-\d{2})", _badge)
    dates = {k:v for k,v in (("added",_added),("lastRelease",_rel.group(1) if _rel else None)) if v}
    facts = {}
    for label, val in re.findall(r"<li><strong>([^<]+)</strong>\s*(.*?)</li>", body, re.S):
        facts[clean(label).rstrip(":")] = clean(val)
    gh = re.search(r'https://github\.com/([\w.-]+)/([\w.-]+?)(?:["/#\s]|$)', body)
    links = {}
    if gh:
        owner, repo = gh.group(1), gh.group(2).removesuffix(".git")
        links["github"] = {"owner": owner, "repo": repo,
                           "url": f"https://github.com/{owner}/{repo}"}
    else:
        ext = re.search(r'href="(https?://[^"]+)"', body)
        if ext:
            links["source"] = ext.group(1)
    notes = " · ".join(f"{k}: {v}" for k, v in facts.items() if k in ("Pede", "Estado", "⚠️ Alerta"))
    oficial = "oficial" in (re.search(r'data-cat="([^"]*)"', attrs) or [None, ""])[1].split()
    preco_m = re.search(r"US\$\s*([\d.,]+)", body)
    preco = float(preco_m.group(1).replace(",", ".")) if oficial and preco_m else 0
    pkg_m = re.search(r"play\.google\.com/store/apps/details\?id=([\w.]+)", body)
    item = {
        "id": gid, "name": name,
        "cover": img.group(1) if img else None,
        "summary": summary or None,
        "genres": genres,
        "platforms": [plat] if plat else [],
        "country": country,
        "port": {"type": "Oficial" if oficial else "Não oficial",
                 "readyToRun": None if radar_cat else oficial,
                 "requiresGameFiles": [] if oficial else ([traduzir_requer(facts["Você traz"])] if "Você traz" in facts else [])},
        "pricing": {"price": preco, "isFree": not oficial},
        "installSummary": facts.get("Você traz"),
        "dates": dates,
        "notes": notes or None,
        "links": links,
        "packageName": (pkg_m.group(1) if pkg_m else None) or _old_pkg.get(gid) or (_old_pkg.get(f"gh:{links['github']['owner'].lower()}/{links['github']['repo'].lower()}") if links.get("github") else None),
    }
    if radar_cat:
        item["radarCategory"] = radar_cat
        item["badges"] = ["🧭 Radar MAOU"]
        radar.append(item)
    else:
        games.append(item)

out = root / "catalog-src" / "games.json"
out.write_text(json.dumps(games, ensure_ascii=False, indent=1))
(root / "catalog-src" / "radar.json").write_text(json.dumps(radar, ensure_ascii=False, indent=1))
com_gh = sum(1 for g in games if g["links"].get("github"))
print(f"{len(games)} portes importados, {com_gh} com GitHub, {len(games)-com_gh} só com link do projeto")
from collections import Counter as _Counter
print(f"{len(radar)} no Radar MAOU: {dict(_Counter(g['radarCategory'] for g in radar))}")


# Plataformas e coleções sempre a partir da lista atual (não ficam presas numa lista antiga).
_plat = collections.Counter(pl for g in games for pl in g["platforms"])
platforms = [{"id": slug(name), "name": name, "gamesPlatformLabel": name,
              "description": f"{n} portes de {name} no catálogo."}
             for name, n in _plat.most_common()]
(root / "catalog-src" / "platforms.json").write_text(json.dumps(platforms, ensure_ascii=False, indent=1))
_gen = collections.defaultdict(list)
for g in games:
    for gn in g["genres"]:
        _gen[gn].append(g["id"])
collections_out = [{"id": slug(name), "name": name, "description": f"Portes de {name.lower()}",
                    "gameIds": ids} for name, ids in sorted(_gen.items(), key=lambda kv: -len(kv[1]))]
(root / "catalog-src" / "collections.json").write_text(json.dumps(collections_out, ensure_ascii=False, indent=1))
print(f"{len(platforms)} plataformas, {len(collections_out)} coleções")
