"""Pasa los diálogos de dialogos.md a la app: python3 frases.py"""
import pathlib, re

AQUI = pathlib.Path(__file__).parent
SECCION = {'Michi': 'ANIME', 'Don Claqueta': 'MOVIES', 'Maratón': 'SERIES', 'Golazo': 'SPORTS',
           'Osito Tito': 'KIDS', 'Doña Pendiente': 'LIBRARY', 'Zapi': 'LIVE'}
# Las que están hechas a mano en Stunts.java, por un trozo de su frase. Las demás, en assets/animaciones.txt.
ANIMADAS = {'Rey de los Piratas': 'paja', 'OCHO MIL!': 'aura', 'Puedo volver de la muerte': 'manos',
            'Le haré una oferta que no podrá': 'padrino', 'Titanic. Tres horas': 'titanic', 'Se avecina el invierno': 'invierno',
            'Aventó la pizza': 'pizza', '¡¡LEWANDOWSKI!!': 'lewandowski', '¡¡EL VAR!!': 'var', '¡Globitos!': 'globos',
            'El Furby': 'furby', 'Te archivo.': 'sello', 'no rebobinar': 'casete', 'Los marcianos': 'ovni',
            'Se cayó la señal': 'golpes'}
CONTADAS = [l[1:] for l in (AQUI / '../app/src/main/assets/animaciones.txt').read_text().split('\n') if l.startswith('@')]
salida, usadas, total = ['# Hecho con ideas/frases.py. Cada línea: cuándo (d día, n noche, z sin tocar nada) | animación | frase.'], [], 0
for linea in (AQUI / 'dialogos.md').read_text().split('\n'):
    if linea.startswith('## '):
        seccion = SECCION[linea[3:]]
        salida.append('@' + seccion)
    m = re.match(r'(\d+)\. (?:📖 )?(🌙 |💤 )?(.*)', linea)
    if m:
        cual = [a for k, a in ANIMADAS.items() if k in m[3]]
        assert len(cual) < 2 and '|' not in m[3]
        if seccion + m[1] in CONTADAS:
            cual.append(seccion + m[1])
        usadas += cual
        total += 1
        salida.append('|'.join(({'🌙 ': 'n', '💤 ': 'z'}.get(m[2], 'd'), ''.join(cual), m[3])))
assert sorted(usadas) == sorted([*ANIMADAS.values(), *CONTADAS]), set(usadas) ^ {*ANIMADAS.values(), *CONTADAS}
assert total and len(usadas) == (AQUI / 'dialogos.md').read_text().count('   - 🎬')
(AQUI / '../app/src/main/assets/frases.txt').write_text('\n'.join(salida) + '\n')
print(total, 'frases,', len(usadas), 'animadas')
