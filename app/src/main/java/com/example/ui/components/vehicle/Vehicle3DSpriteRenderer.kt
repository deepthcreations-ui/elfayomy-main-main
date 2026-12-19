package com.example.ui.components.vehicle

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Native Kotlin 3D orthographic chase-camera renderer for the exact 3.65m x 1.68m x 1.52m
 * compact electric hatchback geometry defined in create_vehicle.py.
 *
 * Uses a Z-buffered triangle rasterizer with smooth face/vertex normals, PBR-inspired diffuse,
 * sky hemisphere ambient, clearcoat specular reflections, tinted glass Fresnel sheen, emissive
 * front/rear LED strips, and soft ambient ground contact shadow.
 *
 * Camera: 58° elevation, 4.65 ortho scale, 24 clockwise heading directions (15° increments):
 *   00 = North (0°), 06 = East (90°), 12 = South (180°), 18 = West (270°).
 */
object Vehicle3DSpriteRenderer {

    // Exact spec dimensions from create_vehicle.py (meters)
    private const val HALF_L = 1.825f
    private const val CLEARANCE = 0.175f
    private const val HEIGHT = 1.52f
    private const val WHEEL_R = 0.32f
    private const val WHEEL_W = 0.21f
    private const val RIM_R = 0.215f
    private const val ARCH_R = 0.378f
    private const val FRONT_AXLE_Y = 1.22f
    private const val REAR_AXLE_Y = -1.24f
    private const val TRACK_HALF_X = 0.725f

    private const val CAMERA_ELEVATION_DEG = 58.0
    private const val ORTHO_SCALE_METERS = 4.65f
    private const val CENTER_Z = 0.62f

    private enum class MatKind {
        PAINT,
        GLASS,
        TIRE,
        WHEEL_SILVER,
        TRIM_BLACK,
        MIRROR_BLACK,
        LED_FRONT,
        TAILLIGHT_RED
    }

    private class Vec3(val x: Float, val y: Float, val z: Float) {
        operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
        operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
        fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
        fun cross(o: Vec3) = Vec3(
            y * o.z - z * o.y,
            z * o.x - x * o.z,
            x * o.y - y * o.x
        )

        fun normalized(): Vec3 {
            val len = sqrt(x * x + y * y + z * z)
            return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
        }
    }

    private class Tri(
        val a: Vec3,
        val b: Vec3,
        val c: Vec3,
        val normal: Vec3,
        val mat: MatKind
    )

    private val baseMesh: List<Tri> by lazy { buildHatchbackMesh() }

    fun renderDirection(
        color: VehicleColor,
        directionIndex: Int,
        sizePx: Int = 160
    ): Bitmap {
        val safeIdx = ((directionIndex % VehicleColor.DIRECTION_COUNT) + VehicleColor.DIRECTION_COUNT) %
            VehicleColor.DIRECTION_COUNT
        val headingDeg = safeIdx * VehicleColor.DEGREES_PER_DIRECTION
        return renderAtHeading(color, headingDeg, sizePx)
    }

    fun renderAtHeading(
        color: VehicleColor,
        headingDeg: Double,
        sizePx: Int = 160
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(sizePx * sizePx)
        val zBuffer = FloatArray(sizePx * sizePx) { Float.NEGATIVE_INFINITY }

        // Soft ground ambient occlusion shadow first on an Android Canvas
        drawGroundShadow(bitmap, headingDeg, sizePx)
        bitmap.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)

        val thetaRad = (headingDeg * PI / 180.0)
        val cosT = cos(thetaRad).toFloat()
        val sinT = sin(thetaRad).toFloat()

        val elevRad = CAMERA_ELEVATION_DEG * PI / 180.0
        val cosE = cos(elevRad).toFloat()
        val sinE = sin(elevRad).toFloat()

        val pxPerMeter = sizePx / ORTHO_SCALE_METERS
        val halfSize = sizePx * 0.5f

        // Camera views from south-above toward north-origin; viewDir points FROM surface TO camera
        val viewDir = Vec3(0f, -cosE, sinE).normalized()
        // Key sunlight from upper-front-left plus cool sky fill for polished Uber-style clarity
        val keyLight = Vec3(-0.42f, -0.35f, 0.84f).normalized()
        val rimLight = Vec3(0.55f, 0.48f, 0.68f).normalized()

        val paintRgb = intArrayOf(
            AndroidColor.red(color.argbInt),
            AndroidColor.green(color.argbInt),
            AndroidColor.blue(color.argbInt)
        )

        fun rot(v: Vec3): Vec3 = Vec3(
            x = v.x * cosT + v.y * sinT,
            y = -v.x * sinT + v.y * cosT,
            z = v.z
        )

        fun projectX(w: Vec3): Float = halfSize + w.x * pxPerMeter
        fun projectY(w: Vec3): Float =
            halfSize - (w.y * sinE + (w.z - CENTER_Z) * cosE) * pxPerMeter

        fun projectDepth(w: Vec3): Float =
            -w.y * cosE + (w.z - CENTER_Z) * sinE

        for (tri in baseMesh) {
            val wa = rot(tri.a)
            val wb = rot(tri.b)
            val wc = rot(tri.c)
            val wn = rot(tri.normal).normalized()

            // Two-sided safe normal pointing toward camera for open thin glass/LED panels
            val facing = wn.dot(viewDir)
            val n = if (facing < 0f) wn * -1f else wn

            val shadeColor = shadeTriangle(
                mat = tri.mat,
                n = n,
                viewDir = viewDir,
                keyLight = keyLight,
                rimLight = rimLight,
                paintRgb = paintRgb,
                metallic = color.metallic,
                roughness = color.roughness,
                coat = color.coat
            )
            val srcAlpha = if (tri.mat == MatKind.GLASS) 232 else 255

            val x0 = projectX(wa)
            val y0 = projectY(wa)
            val z0 = projectDepth(wa)

            val x1 = projectX(wb)
            val y1 = projectY(wb)
            val z1 = projectDepth(wb)

            val x2 = projectX(wc)
            val y2 = projectY(wc)
            val z2 = projectDepth(wc)

            val area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
            if (abs(area) < 0.05f) continue

            val minX = max(0, min(x0, min(x1, x2)).toInt())
            val maxX = min(sizePx - 1, max(x0, max(x1, x2)).toInt() + 1)
            val minY = max(0, min(y0, min(y1, y2)).toInt())
            val maxY = min(sizePx - 1, max(y0, max(y1, y2)).toInt() + 1)

            val invArea = 1f / area
            val r = AndroidColor.red(shadeColor)
            val g = AndroidColor.green(shadeColor)
            val b = AndroidColor.blue(shadeColor)

            for (py in minY..maxY) {
                val fy = py + 0.5f
                val rowOffset = py * sizePx
                for (px in minX..maxX) {
                    val fx = px + 0.5f
                    val w0 = ((x1 - fx) * (y2 - fy) - (x2 - fx) * (y1 - fy)) * invArea
                    val w1 = ((x2 - fx) * (y0 - fy) - (x0 - fx) * (y2 - fy)) * invArea
                    val w2 = 1f - w0 - w1
                    if (w0 >= -0.001f && w1 >= -0.001f && w2 >= -0.001f) {
                        val depth = w0 * z0 + w1 * z1 + w2 * z2
                        val idx = rowOffset + px
                        if (depth > zBuffer[idx]) {
                            if (srcAlpha >= 255) {
                                zBuffer[idx] = depth
                                pixels[idx] = shadeColor
                            } else {
                                val dst = pixels[idx]
                                val dstA = AndroidColor.alpha(dst)
                                val aFrac = srcAlpha / 255f
                                val outR = (r * aFrac + AndroidColor.red(dst) * (1f - aFrac)).toInt().coerceIn(0, 255)
                                val outG = (g * aFrac + AndroidColor.green(dst) * (1f - aFrac)).toInt().coerceIn(0, 255)
                                val outB = (b * aFrac + AndroidColor.blue(dst) * (1f - aFrac)).toInt().coerceIn(0, 255)
                                val outA = max(srcAlpha, dstA)
                                zBuffer[idx] = depth
                                pixels[idx] = AndroidColor.argb(outA, outR, outG, outB)
                            }
                        }
                    }
                }
            }
        }

        bitmap.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        return bitmap
    }

    private fun drawGroundShadow(bitmap: Bitmap, headingDeg: Double, sizePx: Int) {
        val canvas = Canvas(bitmap)
        val elevRad = CAMERA_ELEVATION_DEG * PI / 180.0
        val sinE = sin(elevRad).toFloat()
        val cosE = cos(elevRad).toFloat()
        val pxPerMeter = sizePx / ORTHO_SCALE_METERS
        val cx = sizePx * 0.5f
        val cy = sizePx * 0.5f + CENTER_Z * cosE * pxPerMeter + 2f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(1f, sinE.coerceAtLeast(0.65f))
        canvas.rotate(headingDeg.toFloat())

        val rx = 1.08f * pxPerMeter
        val ry = 2.12f * pxPerMeter
        val maxR = max(rx, ry)
        canvas.save()
        canvas.scale(rx / maxR, ry / maxR)
        shadowPaint.shader = RadialGradient(
            0f, 0f, maxR,
            intArrayOf(
                AndroidColor.argb(122, 10, 18, 36),
                AndroidColor.argb(72, 10, 18, 36),
                AndroidColor.argb(0, 10, 18, 36)
            ),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, maxR, shadowPaint)
        canvas.restore()
        canvas.restore()
    }

    private fun shadeTriangle(
        mat: MatKind,
        n: Vec3,
        viewDir: Vec3,
        keyLight: Vec3,
        rimLight: Vec3,
        paintRgb: IntArray,
        metallic: Float,
        roughness: Float,
        coat: Float
    ): Int {
        val ndl = max(0f, n.dot(keyLight))
        val ndr = max(0f, n.dot(rimLight))
        val ndv = max(0f, n.dot(viewDir))
        val skyHemisphere = 0.5f + 0.5f * n.z

        val halfVec = (keyLight + viewDir).normalized()
        val ndh = max(0f, n.dot(halfVec))

        return when (mat) {
            MatKind.PAINT -> {
                val diffuseFactor = 0.34f + 0.48f * ndl + 0.16f * skyHemisphere + 0.10f * ndr
                val specPow = (4f + (1f - roughness) * 44f)
                val spec = ndh.pow(specPow) * (0.28f + metallic * 0.34f)
                val clearcoatSpec = ndh.pow(52f) * coat * 0.38f
                val fresnel = (1f - ndv).pow(3.2f) * coat * 0.18f
                val totalSpec = (spec + clearcoatSpec + fresnel) * 255f
                val r = (paintRgb[0] * diffuseFactor + totalSpec * 0.94f).roundToInt().coerceIn(0, 255)
                val g = (paintRgb[1] * diffuseFactor + totalSpec * 0.97f).roundToInt().coerceIn(0, 255)
                val b = (paintRgb[2] * diffuseFactor + totalSpec * 1.0f).roundToInt().coerceIn(0, 255)
                AndroidColor.rgb(r, g, b)
            }
            MatKind.GLASS -> {
                val spec = ndh.pow(40f) * 0.72f
                val fresnel = (1f - ndv).pow(2.4f) * 0.42f
                val band = (0.25f + 0.35f * skyHemisphere) * 0.65f
                val r = (18f + band * 26f + (spec + fresnel) * 205f).roundToInt().coerceIn(0, 255)
                val g = (25f + band * 34f + (spec + fresnel) * 222f).roundToInt().coerceIn(0, 255)
                val b = (36f + band * 48f + (spec + fresnel) * 245f).roundToInt().coerceIn(0, 255)
                AndroidColor.rgb(r, g, b)
            }
            MatKind.TIRE -> {
                val f = 0.28f + 0.42f * ndl + 0.14f * skyHemisphere
                AndroidColor.rgb(
                    (22f * f).roundToInt().coerceIn(0, 255),
                    (24f * f).roundToInt().coerceIn(0, 255),
                    (28f * f).roundToInt().coerceIn(0, 255)
                )
            }
            MatKind.WHEEL_SILVER -> {
                val f = 0.46f + 0.42f * ndl + 0.16f * skyHemisphere
                val spec = ndh.pow(24f) * 0.35f * 255f
                AndroidColor.rgb(
                    (206f * f + spec).roundToInt().coerceIn(0, 255),
                    (214f * f + spec).roundToInt().coerceIn(0, 255),
                    (225f * f + spec).roundToInt().coerceIn(0, 255)
                )
            }
            MatKind.TRIM_BLACK, MatKind.MIRROR_BLACK -> {
                val f = 0.32f + 0.46f * ndl + 0.18f * skyHemisphere
                val spec = ndh.pow(if (mat == MatKind.MIRROR_BLACK) 28f else 12f) *
                    (if (mat == MatKind.MIRROR_BLACK) 0.26f else 0.08f) * 255f
                AndroidColor.rgb(
                    (30f * f + spec).roundToInt().coerceIn(0, 255),
                    (34f * f + spec).roundToInt().coerceIn(0, 255),
                    (42f * f + spec).roundToInt().coerceIn(0, 255)
                )
            }
            MatKind.LED_FRONT -> AndroidColor.rgb(248, 252, 255)
            MatKind.TAILLIGHT_RED -> AndroidColor.rgb(248, 64, 42)
        }
    }

    // -----------------------------------------------------------------------
    // Exact Parametric Profile Math from create_vehicle.py
    // -----------------------------------------------------------------------

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun evalBeltlineZ(y: Float): Float {
        val yc = y.coerceIn(-HALF_L, HALF_L)
        if (yc >= 0.78f) {
            val u = (yc - 0.78f) / (HALF_L - 0.78f)
            return 0.895f - 0.08f * u - 0.14f * u.pow(2.25f)
        }
        if (yc >= -1.32f) {
            val u = (0.78f - yc) / 2.10f
            return 0.895f + 0.05f * u.pow(0.9f)
        }
        val u = (-1.32f - yc) / (HALF_L - 1.32f)
        return 0.945f - 0.075f * u.pow(2.1f)
    }

    private fun evalPlanWidth(y: Float): Float {
        val ay = abs(y)
        if (ay <= 1.28f) return 1f
        val u = ((ay - 1.28f) / (HALF_L - 1.28f)).coerceAtMost(1f)
        return max(0.56f, 1f - (if (y >= 0f) 0.34f else 0.28f) * u.pow(if (y >= 0f) 2.15f else 2.35f))
    }

    private fun evalSillZ(y: Float): Float {
        if (y > 1.44f) {
            val u = ((y - 1.44f) / (HALF_L - 1.44f)).coerceAtMost(1f)
            return CLEARANCE + 0.055f * u.pow(1.8f)
        }
        if (y < -1.42f) {
            val u = ((-1.42f - y) / (HALF_L - 1.42f)).coerceAtMost(1f)
            return CLEARANCE + 0.075f * u.pow(1.75f)
        }
        return CLEARANCE
    }

    private fun evalWheelArchZ(y: Float): Float? {
        for (axleY in floatArrayOf(FRONT_AXLE_Y, REAR_AXLE_Y)) {
            val dy = abs(y - axleY)
            if (dy < ARCH_R) {
                return WHEEL_R + sqrt(max(0f, ARCH_R * ARCH_R - dy * dy))
            }
        }
        return null
    }

    private fun evalSideX(z: Float, y: Float): Float {
        val baseHalf = 0.822f * evalPlanWidth(y)
        val beltZ = evalBeltlineZ(y)
        val sillZ = evalSillZ(y)
        val t = ((z - sillZ) / max(0.05f, beltZ - sillZ)).coerceIn(0f, 1f)
        val lowerTuck = -0.044f * max(0f, 1f - t * 2.6f).pow(2f)
        val midBelly = 0.020f * sin(t * PI.toFloat())
        val topTuck = -0.036f * max(0f, (t - 0.62f) / 0.38f).pow(1.85f)
        var flare = 0f
        for (axleY in floatArrayOf(FRONT_AXLE_Y, REAR_AXLE_Y)) {
            val d = sqrt((y - axleY) * (y - axleY) + (z - WHEEL_R) * (z - WHEEL_R))
            if (d < ARCH_R + 0.13f) {
                flare = max(flare, 0.022f * (1f - smoothstep(ARCH_R - 0.02f, ARCH_R + 0.13f, d)))
            }
        }
        return baseHalf + lowerTuck + midBelly + topTuck + flare
    }

    private fun evalRoofZ(y: Float): Float {
        val u = ((y - (-0.44f)) / 0.94f).coerceIn(-1f, 1f)
        return HEIGHT - 0.068f * abs(u).pow(2.15f) - (if (y > 0f) 0.02f * u else 0f)
    }

    private fun getHullCapY(direction: Int, x: Float, z: Float): Float {
        val n = min(1f, abs(x) / 0.78f)
        if (direction > 0) {
            val vr = when {
                z < 0.31f -> -0.044f * ((0.31f - z) / 0.14f).pow(1.8f)
                z > 0.60f -> -0.068f * ((z - 0.60f) / 0.16f).pow(1.7f)
                else -> 0f
            }
            return (HALF_L - 0.255f * n.pow(2.3f)) + vr
        }
        val vr = when {
            z < 0.32f -> 0.040f * ((0.32f - z) / 0.14f).pow(1.8f)
            z > 0.80f -> 0.058f * ((z - 0.80f) / 0.16f).pow(1.6f)
            else -> 0f
        }
        return (-1.805f + 0.22f * n.pow(2.4f)) + vr
    }

    // -----------------------------------------------------------------------
    // Procedural Mesh Assembly
    // -----------------------------------------------------------------------

    private fun addQuad(out: MutableList<Tri>, p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3, mat: MatKind) {
        val n1 = (p1 - p0).cross(p2 - p0).normalized()
        out.add(Tri(p0, p1, p2, n1, mat))
        val n2 = (p2 - p0).cross(p3 - p0).normalized()
        out.add(Tri(p0, p2, p3, n2, mat))
    }

    private fun addLoft(
        out: MutableList<Tri>,
        rings: List<List<Vec3>>,
        mat: MatKind,
        closedRing: Boolean = false,
        capEnds: Boolean = false
    ) {
        val n = rings.first().size
        val jMax = if (closedRing) n else n - 1
        for (i in 0 until rings.lastIndex) {
            for (j in 0 until jMax) {
                val jn = (j + 1) % n
                addQuad(out, rings[i][j], rings[i][jn], rings[i + 1][jn], rings[i + 1][j], mat)
            }
        }
        if (capEnds && closedRing) {
            val cStart = rings.first().fold(Vec3(0f, 0f, 0f)) { acc, v -> acc + v } * (1f / n)
            for (j in 0 until n) {
                val jn = (j + 1) % n
                val a = rings.first()[jn]
                val b = rings.first()[j]
                out.add(Tri(cStart, a, b, (a - cStart).cross(b - cStart).normalized(), mat))
            }
            val cEnd = rings.last().fold(Vec3(0f, 0f, 0f)) { acc, v -> acc + v } * (1f / n)
            for (j in 0 until n) {
                val jn = (j + 1) % n
                val a = rings.last()[j]
                val b = rings.last()[jn]
                out.add(Tri(cEnd, a, b, (a - cEnd).cross(b - cEnd).normalized(), mat))
            }
        }
    }

    private fun addBox(
        out: MutableList<Tri>,
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        mat: MatKind
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val p000 = Vec3(cx - hx, cy - hy, cz - hz)
        val p100 = Vec3(cx + hx, cy - hy, cz - hz)
        val p110 = Vec3(cx + hx, cy + hy, cz - hz)
        val p010 = Vec3(cx - hx, cy + hy, cz - hz)
        val p001 = Vec3(cx - hx, cy - hy, cz + hz)
        val p101 = Vec3(cx + hx, cy - hy, cz + hz)
        val p111 = Vec3(cx + hx, cy + hy, cz + hz)
        val p011 = Vec3(cx - hx, cy + hy, cz + hz)
        addQuad(out, p001, p101, p111, p011, mat) // top
        addQuad(out, p100, p000, p010, p110, mat) // bottom
        addQuad(out, p011, p111, p110, p010, mat) // front (+Y)
        addQuad(out, p101, p001, p000, p100, mat) // rear (-Y)
        addQuad(out, p111, p101, p100, p110, mat) // right (+X)
        addQuad(out, p001, p011, p010, p000, mat) // left (-X)
    }

    private fun addTubeStrip(out: MutableList<Tri>, pts: List<Vec3>, radius: Float, mat: MatKind) {
        val segs = 6
        val rings = pts.mapIndexed { idx, p ->
            val tan = when {
                idx == 0 -> (pts[1] - p).normalized()
                idx == pts.lastIndex -> (p - pts[idx - 1]).normalized()
                else -> (pts[idx + 1] - pts[idx - 1]).normalized()
            }
            val ref = if (abs(tan.z) < 0.9f) Vec3(0f, 0f, 1f) else Vec3(1f, 0f, 0f)
            val u = tan.cross(ref).normalized()
            val v = tan.cross(u).normalized()
            (0 until segs).map { s ->
                val a = (s.toFloat() / segs) * 2f * PI.toFloat()
                p + u * (cos(a) * radius) + v * (sin(a) * radius)
            }
        }
        addLoft(out, rings, mat, closedRing = true, capEnds = true)
    }

    private fun addWheel(out: MutableList<Tri>, cx: Float, cy: Float, cz: Float, sideSign: Float) {
        val segs = 16
        val hw = WHEEL_W * 0.5f
        val xIn = cx - hw
        val xOut = cx + hw
        val ringIn = (0 until segs).map { i ->
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            Vec3(xIn, cy + cos(a) * WHEEL_R, cz + sin(a) * WHEEL_R)
        }
        val ringOut = (0 until segs).map { i ->
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            Vec3(xOut, cy + cos(a) * WHEEL_R, cz + sin(a) * WHEEL_R)
        }
        addLoft(out, listOf(ringIn, ringOut), MatKind.TIRE, closedRing = true, capEnds = true)

        // Silver rounded hubcap on the outer side of the wheel
        val capX = cx + sideSign * (hw + 0.012f)
        val capC = Vec3(capX, cy, cz)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = (((i + 1) % segs).toFloat() / segs) * 2f * PI.toFloat()
            val p0 = Vec3(capX, cy + cos(a0) * RIM_R, cz + sin(a0) * RIM_R)
            val p1 = Vec3(capX, cy + cos(a1) * RIM_R, cz + sin(a1) * RIM_R)
            out.add(Tri(capC, p0, p1, Vec3(sideSign, 0f, 0f), MatKind.WHEEL_SILVER))
        }
    }

    private fun buildHatchbackMesh(): List<Tri> {
        val out = mutableListOf<Tri>()

        // 1. Main_Body lofted shell
        val ys = listOf(
            -HALF_L, -1.68f, -1.52f, -1.36f, -1.24f, -1.06f, -0.84f,
            -0.52f, -0.10f, 0.36f, 0.78f, 0.96f, 1.12f, 1.22f,
            1.38f, 1.54f, 1.68f, HALF_L
        )
        val bodyRings = mutableListOf<List<Vec3>>()
        val nSide = 5
        val nTop = 4
        for (y in ys) {
            val beltZ = evalBeltlineZ(y)
            val sillZ = evalSillZ(y)
            val archZ = evalWheelArchZ(y)
            val botZ = if (archZ != null) max(sillZ, archZ) else sillZ
            val hw = max(0.14f, evalSideX(beltZ, y))
            val ring = mutableListOf<Vec3>()
            for (i in 0..nTop) {
                val u = i.toFloat() / nTop
                ring.add(Vec3(hw * 0.94f * u, y, beltZ + (if (y > 0.72f) 0.042f else 0.022f) * cos(u * PI.toFloat() * 0.5f)))
            }
            for (i in (nSide - 1) downTo 0) {
                val s = i.toFloat() / nSide
                val z = botZ + (beltZ - botZ) * s
                val x = evalSideX(z, y) - (if (s > 0.72f) 0.052f * ((s - 0.72f) / 0.28f).pow(2f) else 0f)
                ring.add(Vec3(max(0.02f, x), y, z))
            }
            val ux = min(0.52f, hw * 0.64f)
            ring.add(Vec3(ux, y, sillZ))
            ring.add(Vec3(0f, y, sillZ))
            ring.add(Vec3(-ux, y, sillZ))
            for (i in 0 until nSide) {
                val s = i.toFloat() / nSide
                val z = botZ + (beltZ - botZ) * s
                val x = evalSideX(z, y) - (if (s > 0.72f) 0.052f * ((s - 0.72f) / 0.28f).pow(2f) else 0f)
                ring.add(Vec3(-max(0.02f, x), y, z))
            }
            for (i in nTop downTo 1) {
                val u = i.toFloat() / nTop
                ring.add(Vec3(-hw * 0.94f * u, y, beltZ + (if (y > 0.72f) 0.042f else 0.022f) * cos(u * PI.toFloat() * 0.5f)))
            }
            bodyRings.add(ring)
        }
        addLoft(out, bodyRings, MatKind.PAINT, closedRing = true, capEnds = true)

        // 2. Sculpted upper Cabin / Greenhouse (smooth Uber-style rounded roof shell)
        val cabinYs = listOf(-1.62f, -1.42f, -1.18f, -0.78f, -0.34f, 0.14f, 0.52f, 0.79f)
        val cabinRings = mutableListOf<List<Vec3>>()
        for (y in cabinYs) {
            val zBase = evalBeltlineZ(y) - 0.015f
            val zRoof = when {
                y > 0.52f -> zBase + (evalRoofZ(0.20f) - zBase) * ((0.79f - y) / 0.27f).coerceIn(0f, 1f).pow(0.85f)
                y < -1.32f -> zBase + (evalRoofZ(-1.32f) - zBase) * ((y + 1.62f) / 0.30f).coerceIn(0f, 1f).pow(0.82f)
                else -> evalRoofZ(y)
            }
            val hwBase = 0.775f * evalPlanWidth(y)
            val hwTop = (hwBase * 0.79f).coerceAtLeast(0.45f)
            cabinRings.add(
                listOf(
                    Vec3(0f, y, zRoof + 0.018f),
                    Vec3(hwTop * 0.65f, y, zRoof + 0.010f),
                    Vec3(hwTop, y, zRoof - 0.018f),
                    Vec3(hwBase, y, zBase),
                    Vec3(0f, y, zBase),
                    Vec3(-hwBase, y, zBase),
                    Vec3(-hwTop, y, zRoof - 0.018f),
                    Vec3(-hwTop * 0.65f, y, zRoof + 0.010f)
                )
            )
        }
        addLoft(out, cabinRings, MatKind.PAINT, closedRing = true, capEnds = true)

        // 3. Tinted Windshield (front)
        val wsRings = (0..4).map { ti ->
            val t = ti / 4f
            val yc = 0.795f - 0.595f * t.pow(0.96f)
            val hw = 0.66f - 0.13f * t
            (0..6).map { xi ->
                val u = -1f + 2f * xi / 6f
                val z = evalBeltlineZ(yc) + 0.015f + (evalRoofZ(yc) - 0.068f - evalBeltlineZ(yc)) * t
                Vec3(u * hw, yc - 0.065f * u * u + 0.018f, z + 0.010f)
            }
        }
        addLoft(out, wsRings, MatKind.GLASS)

        // 4. Tinted Rear Glass
        val rgRings = (0..4).map { ti ->
            val t = ti / 4f
            val yc = -1.645f + 0.335f * t.pow(0.94f)
            val hw = 0.54f - 0.09f * t
            (0..6).map { xi ->
                val u = -1f + 2f * xi / 6f
                val z = evalBeltlineZ(yc) + 0.016f + (evalRoofZ(yc) - 0.072f - evalBeltlineZ(yc)) * t
                Vec3(u * hw, yc + 0.055f * u * u - 0.018f, z + 0.010f)
            }
        }
        addLoft(out, rgRings, MatKind.GLASS)

        // 5. Left & Right Side Windows
        for (side in floatArrayOf(-1f, 1f)) {
            val sideWinRings = (0..3).map { ti ->
                val t = ti / 3f
                val yBack = -1.04f + 0.14f * t
                val yFront = 0.63f - 0.52f * t
                (0..4).map { zi ->
                    val y = yBack + (yFront - yBack) * (zi / 4f)
                    val hw = max(0.45f, 0.778f * evalPlanWidth(y) - 0.132f * t.pow(0.92f)) + 0.012f
                    val zB = evalBeltlineZ(y) + 0.015f
                    val zT = evalRoofZ(y) - 0.065f
                    Vec3(side * hw, y, zB + (zT - zB) * t)
                }
            }
            addLoft(out, sideWinRings, MatKind.GLASS)

            // Rocker cladding (matte black lower trim between wheel arches)
            addBox(out, side * 0.785f, -0.01f, 0.245f, 0.068f, 1.72f, 0.145f, MatKind.TRIM_BLACK)

            // Door handles
            addBox(out, side * 0.822f, 0.02f, 0.785f, 0.032f, 0.165f, 0.042f, MatKind.TRIM_BLACK)
            addBox(out, side * 0.822f, -0.82f, 0.805f, 0.032f, 0.165f, 0.042f, MatKind.TRIM_BLACK)

            // Side mirrors
            addBox(out, side * 0.905f, 0.56f, 0.925f, 0.175f, 0.115f, 0.115f, MatKind.MIRROR_BLACK)
        }

        // 6. Front & Rear Matte Black Bumpers
        addBox(out, 0f, HALF_L - 0.085f, 0.26f, 1.24f, 0.17f, 0.155f, MatKind.TRIM_BLACK)
        addBox(out, 0f, -HALF_L + 0.085f, 0.27f, 1.28f, 0.18f, 0.175f, MatKind.TRIM_BLACK)

        // 7. Four Wheels + Silver Hubcaps
        addWheel(out, -TRACK_HALF_X, FRONT_AXLE_Y, WHEEL_R, -1f)
        addWheel(out, TRACK_HALF_X, FRONT_AXLE_Y, WHEEL_R, 1f)
        addWheel(out, -TRACK_HALF_X, REAR_AXLE_Y, WHEEL_R, -1f)
        addWheel(out, TRACK_HALF_X, REAR_AXLE_Y, WHEEL_R, 1f)

        // 8. Front Glowing White LED Light Strip
        val fPts = (0..16).map { i ->
            val u = -1f + 2f * i / 16f
            val x = u * 0.695f
            val z = 0.605f + 0.068f * abs(u).pow(2.85f)
            val y = getHullCapY(1, x, z) - 0.018f * abs(u).pow(3.2f) + 0.032f
            Vec3(x, y, z)
        }
        addTubeStrip(out, fPts, 0.034f, MatKind.LED_FRONT)

        // 9. Rear Glowing Red LED Taillight Bar (full width signature)
        val rPts = (0..16).map { i ->
            val u = -1f + 2f * i / 16f
            val x = u * 0.685f
            val z = 0.815f + 0.016f * abs(u)
            val y = getHullCapY(-1, x, z) - 0.036f
            Vec3(x, y, z)
        }
        addTubeStrip(out, rPts, 0.044f, MatKind.TAILLIGHT_RED)

        return out
    }
}
