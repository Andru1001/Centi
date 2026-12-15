// Generado por design/centi-anim/gen_centi_kotlin.py a partir de centi_manifest.json. No editar a mano.
package io.github.andru1001.centi.centi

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
    const val EYE_X = 96.4f
    const val EYE_Y = 305.2f
    const val EYE_R = 8.9f

    /** En el orden del manifest (= orden de CENTI_DRAWABLES). */
    val parts: List<RigPart> = listOf(
        RigPart("centi_seg00", PartKind.SEG, 0, 0, 35, 255, 108, 97, 88.1f, 303.0f, 88.1f, 303.0f),
        RigPart("centi_antenna00_0", PartKind.ANTENNA, 0, 0, 67, 203, 43, 59, 89.3f, 230.7f, 98.0f, 257.0f),
        RigPart("centi_antenna00_1", PartKind.ANTENNA, 0, 1, 13, 214, 59, 58, 40.8f, 240.2f, 66.0f, 263.0f),
        RigPart("centi_seg01", PartKind.SEG, 1, 0, 116, 245, 86, 98, 164.2f, 292.4f, 164.2f, 292.4f),
        RigPart("centi_leg01_0", PartKind.LEG, 1, 0, 132, 325, 34, 60, 148.8f, 356.1f, 141.0f, 329.0f),
        RigPart("centi_leg01_1", PartKind.LEG, 1, 1, 173, 325, 32, 55, 189.9f, 350.8f, 186.0f, 329.0f),
        RigPart("centi_seg02", PartKind.SEG, 2, 0, 174, 236, 85, 99, 221.9f, 282.9f, 221.9f, 282.9f),
        RigPart("centi_leg02_0", PartKind.LEG, 2, 0, 221, 321, 30, 51, 236.7f, 344.4f, 233.0f, 324.0f),
        RigPart("centi_seg03", PartKind.SEG, 3, 0, 220, 214, 97, 104, 276.4f, 260.7f, 276.4f, 260.7f),
        RigPart("centi_leg03_0", PartKind.LEG, 3, 0, 301, 281, 36, 52, 320.0f, 305.1f, 309.0f, 286.0f),
        RigPart("centi_leg03_1", PartKind.LEG, 3, 1, 265, 307, 32, 50, 282.7f, 329.5f, 279.0f, 310.0f),
        RigPart("centi_seg04", PartKind.SEG, 4, 0, 232, 168, 112, 87, 296.8f, 204.9f, 296.8f, 204.9f),
        RigPart("centi_leg04_0", PartKind.LEG, 4, 0, 337, 209, 36, 44, 353.5f, 229.9f, 339.0f, 215.0f),
        RigPart("centi_leg04_1", PartKind.LEG, 4, 1, 313, 248, 50, 51, 340.2f, 268.8f, 319.0f, 250.0f),
        RigPart("centi_seg05", PartKind.SEG, 5, 0, 204, 126, 112, 80, 249.8f, 160.2f, 249.8f, 160.2f),
        RigPart("centi_leg05_0", PartKind.LEG, 5, 0, 190, 194, 46, 42, 207.8f, 211.8f, 214.0f, 198.0f),
        RigPart("centi_seg06", PartKind.SEG, 6, 0, 176, 81, 109, 85, 220.5f, 117.0f, 220.5f, 117.0f),
        RigPart("centi_leg06_0", PartKind.LEG, 6, 0, 149, 124, 35, 43, 166.0f, 144.5f, 178.0f, 130.0f),
        RigPart("centi_leg06_1", PartKind.LEG, 6, 1, 164, 157, 45, 52, 183.8f, 180.4f, 202.0f, 159.0f),
        RigPart("centi_seg07", PartKind.SEG, 7, 0, 191, 43, 109, 80, 252.8f, 71.7f, 252.8f, 71.7f),
        RigPart("centi_seg08", PartKind.SEG, 8, 0, 250, 23, 85, 85, 302.9f, 59.5f, 302.9f, 59.5f),
        RigPart("centi_leg08_0", PartKind.LEG, 8, 0, 296, 97, 37, 52, 315.9f, 120.9f, 304.0f, 99.0f),
        RigPart("centi_seg09", PartKind.SEG, 9, 0, 307, 15, 72, 89, 349.3f, 56.9f, 349.3f, 56.9f),
        RigPart("centi_leg09_0", PartKind.LEG, 9, 0, 326, 88, 40, 54, 349.9f, 115.1f, 336.0f, 92.0f),
        RigPart("centi_seg10", PartKind.SEG, 10, 0, 363, 15, 62, 87, 396.1f, 57.6f, 396.1f, 57.6f),
        RigPart("centi_leg10_0", PartKind.LEG, 10, 0, 367, 85, 35, 55, 386.1f, 112.2f, 378.0f, 89.0f),
        RigPart("centi_seg11", PartKind.SEG, 11, 0, 413, 21, 79, 81, 450.9f, 62.1f, 450.9f, 62.1f),
        RigPart("centi_leg11_0", PartKind.LEG, 11, 0, 408, 84, 32, 53, 424.5f, 109.3f, 422.0f, 87.0f),
        RigPart("centi_leg11_1", PartKind.LEG, 11, 1, 441, 91, 34, 38, 459.4f, 107.6f, 457.0f, 93.0f),
    )
}
