#!/usr/bin/env python3
"""Gera app/src/main/assets/privacidade/rastreadores.json, a lista de rastreadores embutida no Auditor de privacidade.

Fonte: εxodus Privacy, ETIP (https://reports.exodus-privacy.eu.org/api/trackers), dados sob AGPL-3.0
(compatível com a GPL-3.0 do app, seção 13). Guarda só o que a detecção usa: nome, categorias, site e as
assinaturas de código e de rede, no mesmo formato da API, para o botão "Atualizar lista" ler os dois igual.

Uso (na raiz do repositório): python3 ferramentas/rastreadores.py
"""
import datetime
import json
import urllib.request
from pathlib import Path

URL = "https://reports.exodus-privacy.eu.org/api/trackers"
SAIDA = Path(__file__).resolve().parent.parent / "app/src/main/assets/privacidade/rastreadores.json"

req = urllib.request.Request(URL, headers={"User-Agent": "Ferramentas (app de codigo aberto)"})
with urllib.request.urlopen(req, timeout=60) as r:
    dados = json.load(r)["trackers"]
enxuto = {
    k: {c: v.get(c, "") for c in ("name", "code_signature", "network_signature", "categories", "website")}
    for k, v in sorted(dados.items(), key=lambda kv: int(kv[0]))
}
SAIDA.parent.mkdir(parents=True, exist_ok=True)
SAIDA.write_text(json.dumps({"data": datetime.date.today().isoformat(), "trackers": enxuto}, ensure_ascii=False, separators=(",", ":")))
print(f"{len(enxuto)} rastreadores em {SAIDA} ({SAIDA.stat().st_size // 1024} KB)")
