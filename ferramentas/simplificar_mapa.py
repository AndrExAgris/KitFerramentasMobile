"""Gera app/src/main/assets/mapa/paises.geojson a partir do Natural Earth (domínio público).

Uso: baixe ne_50m_admin_0_countries.geojson (github.com/nvkelso/natural-earth-vector, pasta geojson/) numa
pasta separada e rode, de preferência com python3 -I:
  python3 -I ferramentas/simplificar_mapa.py /caminho/ne_50m_admin_0_countries.geojson app/src/main/assets/mapa/paises.geojson
Arredonda as coordenadas para 2 casas (~1 km), tira pontos repetidos e guarda só nome, código ISO e posição do rótulo.
O app gera os nomes em português do Brasil pelo código ISO (Locale), com o NAME_PT do Natural Earth como reserva.
"""
import json, sys
src, dst = sys.argv[1], sys.argv[2]
d = json.load(open(src, encoding='utf-8'))
def r(c):
    if isinstance(c[0], (int, float)): return [round(c[0], 2), round(c[1], 2)]
    out = [r(x) for x in c]
    # remove pontos repetidos seguidos (após arredondar)
    if out and isinstance(out[0][0], float):
        dedup = [out[0]] + [p for i, p in enumerate(out[1:], 1) if p != out[i-1]]
        if len(dedup) < 4: dedup = out
        return dedup
    return out
feats = []
for f in d['features']:
    p = f['properties']
    nome = p.get('NAME_PT') or p.get('NAME')
    iso = p.get("ISO_A2_EH") or p.get("ISO_A2")
    feats.append({"type": "Feature", "properties": {"nome": nome, "iso": iso if iso and iso != "-99" else None,
        "lx": p.get('LABEL_X'), "ly": p.get('LABEL_Y'), "rank": p.get('LABELRANK', 5)},
        "geometry": {"type": f['geometry']['type'], "coordinates": r(f['geometry']['coordinates'])}})
json.dump({"type": "FeatureCollection", "features": feats}, open(dst, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
