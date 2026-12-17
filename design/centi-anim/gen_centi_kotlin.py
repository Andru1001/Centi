"""Genera CentiRig.kt (puro) y CentiSprites.kt (Android) desde parts/centi_manifest.json
y copia los sprites a app/src/main/res/drawable-nodpi/. Ejecutar desde la raíz del repo."""
import json, os, re, shutil, sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else '.'
MAN = os.path.join(ROOT, 'design/centi-anim/parts/centi_manifest.json')
PARTS = os.path.join(ROOT, 'design/centi-anim/parts')
PKG_DIR = os.path.join(ROOT, 'app/src/main/java/io/github/andru1001/centi/centi')
RES = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')
m = json.load(open(MAN, encoding='utf-8'))
assert m['size'] == [520, 400], m['size']
os.makedirs(RES, exist_ok=True)
rows, ids = [], []
for p in m['parts']:
    name = p['name']
    assert re.fullmatch(r'centi_[a-z0-9_]+', name), name
    if name.startswith('centi_seg'): kind, index = 'SEG', 0
    elif name.startswith('centi_antenna'): kind, index = 'ANTENNA', int(name.rsplit('_', 1)[1])
    elif name.startswith('centi_leg'): kind, index = 'LEG', int(name.rsplit('_', 1)[1])
    else: raise SystemExit('tipo desconocido: ' + name)
    ax, ay = p.get('attach', p['pivot'])
    f = lambda v: '%.1ff' % float(v)
    rows.append('        RigPart("%s", PartKind.%s, %d, %d, %d, %d, %d, %d, %s, %s, %s, %s),' % (
        name, kind, p['segmentIndex'], index, p['left'], p['top'], p['width'], p['height'],
        f(p['pivot'][0]), f(p['pivot'][1]), f(ax), f(ay)))
    ids.append('    R.drawable.%s,' % name)
    shutil.copyfile(os.path.join(PARTS, name + '.png'), os.path.join(RES, name + '.png'))
e = m['eye']
HDR = '// Generado por design/centi-anim/gen_centi_kotlin.py a partir de centi_manifest.json. No editar a mano.\n'
rig = HDR + '''package io.github.andru1001.centi.centi

enum class PartKind { SEG, LEG, ANTENNA }

/** Pieza del logo en el lienzo de 520x400: posición del sprite, pivote (centro de masa) y unión con su segmento. */
class RigPart(
    val name: String,
    val kind: PartKind,
    val seg: Int,
    val index: Int,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val pivotX: Float,
    val pivotY: Float,
    val attachX: Float,
    val attachY: Float,
)

object CentiRig {
    const val WIDTH = 520f
    const val HEIGHT = 400f
    const val SEGMENTS = 12
    const val EYE_X = %sf
    const val EYE_Y = %sf
    const val EYE_R = %sf

    /** En el orden del manifest (= orden de CENTI_DRAWABLES). */
    val parts: List<RigPart> = listOf(
%s
    )
}
''' % (e['center'][0], e['center'][1], e['radius'], '\n'.join(rows))
spr = HDR + '''package io.github.andru1001.centi.centi

import io.github.andru1001.centi.R

/** Drawables de las piezas, en el mismo orden que [CentiRig.parts]. */
internal val CENTI_DRAWABLES: IntArray = intArrayOf(
%s
)
''' % '\n'.join(ids)
os.makedirs(PKG_DIR, exist_ok=True)
open(os.path.join(PKG_DIR, 'CentiRig.kt'), 'w', encoding='utf-8').write(rig)
open(os.path.join(PKG_DIR, 'CentiSprites.kt'), 'w', encoding='utf-8').write(spr)
print(len(rows), 'piezas')
