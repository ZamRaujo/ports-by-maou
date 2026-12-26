export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    const cors = {"Access-Control-Allow-Origin":"*","Access-Control-Allow-Methods":"GET,POST,OPTIONS","Access-Control-Allow-Headers":"Content-Type"};
    if (req.method === "OPTIONS") return new Response(null,{headers:cors});
    if (req.method === "POST" && url.pathname.startsWith("/v1/")) {
      let body = {};
      try { body = await req.json(); } catch(e) {}
      const id = Date.now().toString(36) + Math.random().toString(36).slice(2,8);
      const rec = {id, tipo:url.pathname.slice(4), dados:body, quando:new Date().toISOString()};
      await env.RELATOS.put("r:"+id, JSON.stringify(rec));
      return Response.json({ok:true,id},{headers:cors});
    }
    if (req.method === "GET" && url.pathname.startsWith("/img/")) {
      const nome = url.pathname.slice(5);
      if (!/^[\w.-]+$/.test(nome) || !env.FONTE_IMG) return new Response("nao encontrado",{status:404,headers:cors});
      const r = await fetch(env.FONTE_IMG.replace(/\/$/,"") + "/" + nome, {cf:{cacheEverything:true,cacheTtl:86400}});
      if (!r.ok) return new Response("nao encontrado",{status:404,headers:cors});
      return new Response(r.body,{headers:{...cors,"Content-Type":r.headers.get("Content-Type")||"image/webp","Cache-Control":"public, max-age=86400, immutable"}});
    }
    if (req.method === "GET" && url.pathname === "/v1/gh/releases") {
      const repo = url.searchParams.get("repo") || "";
      if (!/^[\w.-]+\/[\w.-]+$/.test(repo)) return new Response("repo invalido",{status:400,headers:cors});
      const cacheKey = "gh:" + repo;
      const cached = await env.RELATOS.get(cacheKey);
      if (cached) return new Response(cached,{headers:{...cors,"Content-Type":"application/json"}});
      const r = await fetch("https://api.github.com/repos/"+repo+"/releases?per_page=15",{headers:{"User-Agent":"HeavenlyPorts","Accept":"application/vnd.github+json"}});
      const body = await r.text();
      if (r.ok) await env.RELATOS.put(cacheKey, body, {expirationTtl: 1800});
      return new Response(body,{status:r.status,headers:{...cors,"Content-Type":"application/json"}});
    }
    if (req.method === "GET" && url.pathname === "/v1/sinais-resumo") {
      const list = await env.RELATOS.list({prefix:"r:"});
      const porCodigo = {}; let sinais = 0;
      for (const k of list.keys) { const v = await env.RELATOS.get(k.name); if (!v) continue; const rec = JSON.parse(v); if (rec.tipo !== "sinal") continue; sinais++; const d = rec.dados || {}; if (!d.codigo) continue; if (!porCodigo[d.codigo] || rec.quando > porCodigo[d.codigo].ultimo) porCodigo[d.codigo] = {modelo:d.modelo||"?", versao:d.versao||"?", android:d.android||"?", ultimo:rec.quando}; }
      const lista = Object.values(porCodigo).sort((a,b)=>b.ultimo.localeCompare(a.ultimo));
      const limite = Date.now() - 7*864e5;
      return Response.json({aparelhos:lista.length, ativos7d:lista.filter(a=>Date.parse(a.ultimo)>limite).length, sinais, lista:lista.slice(0,50)},{headers:cors});
    }
    if (req.method === "GET" && url.pathname === "/v1/lista") {
      if (url.searchParams.get("chave") !== env.CHAVE) return new Response("negado",{status:403,headers:cors});
      const list = await env.RELATOS.list({prefix:"r:"});
      const out = [];
      for (const k of list.keys) { const v = await env.RELATOS.get(k.name); if (v) out.push(JSON.parse(v)); }
      return Response.json(out,{headers:cors});
    }
    return Response.json({ok:true,servico:"heavenly-ports-relatos"},{headers:cors});
  }
};
