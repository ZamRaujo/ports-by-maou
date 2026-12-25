# Ports By MAOU (nome provisório)

Fork do Ports By MAOU (montotech/Ports By MAOU), sob GPL-3.0 — ver LICENSE e NOTICE.md.
Nome, logo, applicationId (`games.portsbymaou.app`) e ícone são próprios/provisórios.

## Controle total — o que já foi trocado
- `CATALOG_URL` → nosso catálogo (placeholder `catalogo.ports-by-maou.example`, trocar pelo endereço real ao hospedar).
- `API_URL` → vazio: nenhum envio (relato/nota/sugestão/estatística) sai do aparelho; releases vêm direto da API do GitHub.
- `RELEASE_REPO` → vazio: sem checagem de atualização até termos nosso repositório de releases.
- Estatística anônima: desligada por padrão.
- Pasta de downloads: `Downloads/PortsByMAOU`.

## Nosso catálogo
1. Editar as listas em `catalog-src/` (modelo de jogo em `catalog-src/modelo-game.json`).
2. Rodar `python3 tools/gerar_catalogo.py` → gera `catalog-dist/v1/` (manifesto + 5 JSON com sha256).
3. Publicar `catalog-dist/` em hospedagem estática HTTPS nossa e apontar `CATALOG_URL` para ela.
Imagens ficam em `imageBase` (config em `catalog-src/config.json`).

## Compilar
JDK 17 + Android SDK 35. `./gradlew :core:test :app:assembleDebug`
Release assinada: criar nossa chave e `keystore.properties` (ver keystore.properties.example) — nunca compartilhar build assinada com chave debug.

## Pendências para publicar
- [ ] Nome/logo finais (decisão de MAOU)
- [ ] Hospedar o catálogo e trocar o placeholder
- [ ] Popular `catalog-src/games.json` com nossa lista curada
- [ ] Nossa chave de assinatura + repositório de releases (preencher RELEASE_REPO)
- [ ] Testar no aparelho: abrir, sincronizar catálogo, instalar/atualizar porte, offline, controle
