package com.luc4n3x.levyra.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val WHEEL_SPOKES = 12

private fun CitySketch.ridge(path: Path, base: Float, vararg points: Float) {
    path.moveTo(x(points[0]), y(base))
    var index = 0
    while (index < points.size) {
        path.lineTo(x(points[index]), y(points[index + 1]))
        index += 2
    }
    path.lineTo(x(points[points.size - 2]), y(base))
    path.close()
}

private fun CitySketch.dome(path: Path, cx: Float, base: Float, half: Float, rise: Float) {
    path.moveTo(x(cx - half), y(base))
    path.cubicTo(x(cx - half), y(base - rise * 0.75f), x(cx - half * 0.45f), y(base - rise), x(cx), y(base - rise))
    path.cubicTo(x(cx + half * 0.45f), y(base - rise), x(cx + half), y(base - rise * 0.75f), x(cx + half), y(base))
    path.close()
}

private fun CitySketch.onion(cx: Float, base: Float, half: Float, rise: Float) {
    body.moveTo(x(cx - half * 0.7f), y(base))
    body.cubicTo(x(cx - half * 1.3f), y(base - rise * 0.45f), x(cx - half * 0.5f), y(base - rise * 0.7f), x(cx), y(base - rise))
    body.cubicTo(x(cx + half * 0.5f), y(base - rise * 0.7f), x(cx + half * 1.3f), y(base - rise * 0.45f), x(cx + half * 0.7f), y(base))
    body.close()
    rect(body, cx - 0.003f, base - rise - 0.06f, cx + 0.003f, base - rise)
    rect(body, cx - 0.012f, base - rise - 0.045f, cx + 0.012f, base - rise - 0.037f)
}

private fun CitySketch.towers(vararg blocks: Float) {
    var index = 0
    while (index < blocks.size) {
        rect(body, blocks[index], blocks[index + 1], blocks[index + 2], ground)
        index += 3
    }
}

private fun CitySketch.stripes(left: Float, right: Float, top: Float, bottom: Float, step: Float, span: Float) {
    var px = left
    while (px + span <= right + 0.0001f) {
        rect(detail, px, top, px + span, bottom)
        px += step
    }
}

private fun CitySketch.floors(left: Float, right: Float, top: Float, bottom: Float, step: Float, span: Float) {
    var py = top
    while (py + span <= bottom + 0.0001f) {
        rect(detail, left, py, right, py + span)
        py += step
    }
}

private fun CitySketch.arcade(left: Float, right: Float, top: Float, bottom: Float, step: Float, span: Float) {
    var px = left
    while (px + span <= right + 0.0001f) {
        arch(detail, px, top, px + span, bottom)
        px += step
    }
}

private fun CitySketch.snowcap(px: Float, py: Float, spread: Float) {
    poly(body, px - spread, py + spread * 1.6f, px, py, px + spread, py + spread * 1.6f, px + spread * 0.4f, py + spread * 1.2f, px, py + spread * 1.7f, px - spread * 0.4f, py + spread * 1.2f)
}

private fun CitySketch.obelisk(cx: Float, tip: Float, base: Float, half: Float) {
    poly(body, cx - half, base, cx - half * 0.65f, tip + 0.05f, cx, tip, cx + half * 0.65f, tip + 0.05f, cx + half, base)
}

private fun CitySketch.minaret(cx: Float, tip: Float, base: Float, half: Float) {
    rect(body, cx - half, tip + 0.08f, cx + half, base)
    rect(body, cx - half * 1.8f, tip + 0.2f, cx + half * 1.8f, tip + 0.215f)
    poly(body, cx - half, tip + 0.08f, cx, tip, cx + half, tip + 0.08f)
}

private fun CitySketch.needleTower(cx: Float, tip: Float, pod: Float, base: Float, podHalf: Float) {
    poly(body, cx - 0.028f, base, cx - 0.012f, pod, cx + 0.012f, pod, cx + 0.028f, base)
    oval(body, cx - podHalf, pod - 0.04f, cx + podHalf, pod + 0.04f)
    poly(body, cx - 0.008f, pod, cx - 0.003f, tip, cx + 0.003f, tip, cx + 0.008f, pod)
    rect(detail, cx - podHalf * 0.85f, pod - 0.006f, cx + podHalf * 0.85f, pod + 0.006f)
}

private fun CitySketch.pagoda(cx: Float, base: Float, tiers: Int, half: Float, tier: Float, finial: Boolean = true): Float {
    var floor = base
    var width = half
    repeat(tiers) {
        rect(body, cx - width * 0.7f, floor - tier, cx + width * 0.7f, floor)
        poly(body, cx - width - 0.03f, floor - tier + 0.02f, cx - width * 0.62f, floor - tier - 0.03f, cx + width * 0.62f, floor - tier - 0.03f, cx + width + 0.03f, floor - tier + 0.02f)
        rect(detail, cx - width * 0.5f, floor - tier * 0.62f, cx + width * 0.5f, floor - tier * 0.5f)
        floor -= tier + 0.03f
        width *= 0.84f
    }
    if (finial) rect(body, cx - 0.005f, floor - tier * 1.3f, cx + 0.005f, floor + 0.03f)
    return floor
}

private fun CitySketch.castle(cx: Float, base: Float, half: Float, tiers: Int, tier: Float) {
    poly(body, cx - half * 1.25f, base, cx - half, base - tier * 1.4f, cx + half, base - tier * 1.4f, cx + half * 1.25f, base)
    val top = pagoda(cx, base - tier * 1.4f, tiers, half, tier, finial = false)
    poly(body, cx - half * 0.3f, top + 0.03f, cx - half * 0.36f, top - 0.03f, cx - half * 0.2f, top + 0.03f)
    poly(body, cx + half * 0.2f, top + 0.03f, cx + half * 0.36f, top - 0.03f, cx + half * 0.3f, top + 0.03f)
}

private fun CitySketch.star(cx: Float, cy: Float, radius: Float) {
    val ratio = height / width
    repeat(10) { index ->
        val reach = if (index % 2 == 0) radius else radius * 0.42f
        val angle = -PI / 2 + index * PI / 5
        val px = x(cx + cos(angle).toFloat() * reach * ratio)
        val py = y(cy + sin(angle).toFloat() * reach)
        if (index == 0) body.moveTo(px, py) else body.lineTo(px, py)
    }
    body.close()
}

private fun CitySketch.wheel(cx: Float, cy: Float, radius: Float, base: Float) {
    val spanX = radius * height / width
    cables.addOval(Rect(Offset(x(cx), y(cy)), radius * height))
    cables.addOval(Rect(Offset(x(cx), y(cy)), radius * height * 0.9f))
    repeat(WHEEL_SPOKES) { index ->
        val angle = index * 2.0 * PI / WHEEL_SPOKES
        val px = cx + cos(angle).toFloat() * spanX
        val py = cy + sin(angle).toFloat() * radius
        cables.moveTo(x(cx), y(cy))
        cables.lineTo(x(px), y(py))
        rect(body, px - 0.014f, py - 0.02f, px + 0.014f, py + 0.02f)
    }
    circle(body, cx, cy, radius * 0.08f)
    poly(body, cx - 0.008f, cy, cx - spanX * 0.75f, base, cx - spanX * 0.62f, base, cx + 0.004f, cy + 0.04f)
    poly(body, cx + 0.008f, cy, cx + spanX * 0.75f, base, cx + spanX * 0.62f, base, cx - 0.004f, cy + 0.04f)
}

private fun CitySketch.bamboo(px: Float, top: Float, path: Path) {
    rect(path, px, top, px + 0.012f, 1f)
    var node = top + 0.08f
    while (node < 0.96f) {
        rect(detail, px, node, px + 0.012f, node + 0.006f)
        poly(path, px + 0.012f, node, px + 0.06f, node - 0.04f, px + 0.02f, node + 0.012f)
        node += 0.16f
    }
}

internal fun CitySketch.accra() {
    lowCity(0f, 0.82f, 0.14f, 0.86f, 0.8f, 1f)
    rect(body, 0.24f, 0.42f, 0.76f, 1f)
    rect(body, 0.22f, 0.38f, 0.78f, 0.44f)
    arch(detail, 0.44f, 0.56f, 0.56f, 1f)
    arch(detail, 0.3f, 0.66f, 0.38f, 1f)
    arch(detail, 0.62f, 0.66f, 0.7f, 1f)
    rect(detail, 0.24f, 0.46f, 0.76f, 0.475f)
    star(0.5f, 0.25f, 0.1f)
    palm(0.1f, 0.5f, 0.03f, 1f)
    palm(0.9f, 0.46f, -0.03f, 1f)
}

internal fun CitySketch.almaty() {
    ridge(back, 1f, 0f, 0.62f, 0.12f, 0.4f, 0.22f, 0.5f, 0.34f, 0.28f, 0.48f, 0.46f, 0.6f, 0.34f, 0.74f, 0.5f, 0.88f, 0.36f, 1f, 0.56f)
    snowcap(0.34f, 0.28f, 0.04f)
    snowcap(0.6f, 0.34f, 0.035f)
    snowcap(0.88f, 0.36f, 0.035f)
    poly(body, 0.56f, 1f, 0.6f, 0.2f, 0.62f, 0.2f, 0.66f, 1f, 0.635f, 1f, 0.61f, 0.5f, 0.585f, 1f)
    rect(body, 0.585f, 0.3f, 0.635f, 0.33f)
    rect(body, 0.607f, 0.04f, 0.613f, 0.2f)
    towers(0.08f, 0.76f, 0.16f, 0.18f, 0.7f, 0.24f, 0.26f, 0.8f, 0.36f, 0.74f, 0.74f, 0.82f, 0.84f, 0.8f, 0.94f)
}

internal fun CitySketch.atlanta() {
    lowCity(0f, 0.7f, 0.1f, 0.12f, 0.56f, 0.22f, 0.76f, 0.62f, 0.84f, 0.86f, 0.7f, 1f)
    rect(body, 0.42f, 0.3f, 0.54f, 1f)
    poly(body, 0.42f, 0.3f, 0.48f, 0.18f, 0.54f, 0.3f)
    rect(body, 0.477f, 0.04f, 0.483f, 0.18f)
    poly(detail, 0.45f, 0.29f, 0.48f, 0.23f, 0.51f, 0.29f)
    stripes(0.435f, 0.53f, 0.34f, 0.98f, 0.025f, 0.008f)
    rect(body, 0.26f, 0.42f, 0.34f, 1f)
    rect(body, 0.25f, 0.4f, 0.35f, 0.44f)
    floors(0.26f, 0.34f, 0.48f, 0.98f, 0.04f, 0.01f)
    rect(body, 0.62f, 0.44f, 0.7f, 1f)
    poly(body, 0.62f, 0.44f, 0.66f, 0.36f, 0.7f, 0.44f)
}

internal fun CitySketch.auckland() {
    water = 0.84f
    lowCity(0f, 0.7f, 0.12f, 0.13f, 0.64f, 0.24f, 0.25f, 0.74f, 0.36f, 0.6f, 0.72f, 0.7f)
    ridge(back, 0.84f, 0.74f, 0.84f, 0.88f, 0.7f, 0.94f, 0.68f, 1.04f, 0.78f)
    needleTower(0.48f, 0.04f, 0.4f, 0.84f, 0.06f)
}

internal fun CitySketch.austin() {
    lowCity(0f, 0.6f, 0.08f, 0.09f, 0.5f, 0.16f, 0.84f, 0.46f, 0.9f, 0.91f, 0.58f, 1f)
    rect(body, 0.14f, 0.74f, 0.86f, 1f)
    rect(body, 0.36f, 0.66f, 0.64f, 0.74f)
    poly(body, 0.4f, 0.66f, 0.5f, 0.6f, 0.6f, 0.66f)
    rect(body, 0.43f, 0.48f, 0.57f, 0.62f)
    dome(body, 0.5f, 0.49f, 0.07f, 0.17f)
    rect(body, 0.492f, 0.26f, 0.508f, 0.33f)
    circle(body, 0.5f, 0.235f, 0.02f)
    stripes(0.44f, 0.56f, 0.51f, 0.6f, 0.02f, 0.008f)
    arcade(0.16f, 0.84f, 0.8f, 0.9f, 0.05f, 0.02f)
}

internal fun CitySketch.bangkok() {
    water = 0.86f
    rect(body, 0.3f, 0.78f, 0.7f, 0.86f)
    rect(body, 0.36f, 0.7f, 0.64f, 0.78f)
    prang(0.5f, 0.06f, 0.7f, 0.07f)
    prang(0.25f, 0.4f, 0.86f, 0.045f)
    prang(0.75f, 0.4f, 0.86f, 0.045f)
    floors(0.45f, 0.55f, 0.36f, 0.66f, 0.07f, 0.012f)
    arcade(0.38f, 0.62f, 0.72f, 0.78f, 0.05f, 0.025f)
}

private fun CitySketch.prang(cx: Float, tip: Float, base: Float, half: Float) {
    val rise = base - tip
    body.moveTo(x(cx - half), y(base))
    body.cubicTo(x(cx - half), y(tip + rise * 0.4f), x(cx - half * 0.3f), y(tip + rise * 0.15f), x(cx), y(tip))
    body.cubicTo(x(cx + half * 0.3f), y(tip + rise * 0.15f), x(cx + half), y(tip + rise * 0.4f), x(cx + half), y(base))
    body.close()
}

internal fun CitySketch.beijing() {
    lowCity(0f, 0.86f, 0.2f, 0.8f, 0.86f, 1f)
    rect(body, 0.22f, 0.92f, 0.78f, 1f)
    rect(body, 0.28f, 0.86f, 0.72f, 0.92f)
    rect(body, 0.34f, 0.8f, 0.66f, 0.86f)
    rect(body, 0.38f, 0.66f, 0.62f, 0.8f)
    poly(body, 0.31f, 0.67f, 0.4f, 0.58f, 0.6f, 0.58f, 0.69f, 0.67f)
    rect(body, 0.41f, 0.52f, 0.59f, 0.58f)
    poly(body, 0.35f, 0.53f, 0.43f, 0.44f, 0.57f, 0.44f, 0.65f, 0.53f)
    rect(body, 0.44f, 0.38f, 0.56f, 0.44f)
    poly(body, 0.39f, 0.39f, 0.5f, 0.24f, 0.61f, 0.39f)
    circle(body, 0.5f, 0.23f, 0.025f)
    stripes(0.39f, 0.61f, 0.69f, 0.79f, 0.03f, 0.01f)
    stripes(0.42f, 0.58f, 0.535f, 0.575f, 0.025f, 0.008f)
}

internal fun CitySketch.bengaluru() {
    lowCity(0f, 0.78f, 0.06f, 0.94f, 0.8f, 1f)
    rect(body, 0.06f, 0.68f, 0.94f, 1f)
    rect(body, 0.36f, 0.6f, 0.64f, 0.68f)
    poly(body, 0.36f, 0.6f, 0.5f, 0.52f, 0.64f, 0.6f)
    rect(body, 0.44f, 0.4f, 0.56f, 0.55f)
    dome(body, 0.5f, 0.41f, 0.06f, 0.14f)
    rect(body, 0.497f, 0.2f, 0.503f, 0.28f)
    dome(body, 0.12f, 0.68f, 0.035f, 0.08f)
    dome(body, 0.88f, 0.68f, 0.035f, 0.08f)
    stripes(0.38f, 0.62f, 0.72f, 1f, 0.03f, 0.012f)
    arcade(0.08f, 0.34f, 0.76f, 0.9f, 0.04f, 0.02f)
    arcade(0.66f, 0.92f, 0.76f, 0.9f, 0.04f, 0.02f)
}

internal fun CitySketch.birmingham() {
    lowCity(0f, 0.72f, 0.1f, 0.76f, 0.7f, 0.82f, 0.9f, 0.76f, 1f)
    rect(body, 0.16f, 0.3f, 0.3f, 1f)
    floors(0.17f, 0.29f, 0.36f, 0.96f, 0.06f, 0.014f)
    rect(body, 0.42f, 0.66f, 0.74f, 1f)
    rect(body, 0.46f, 0.46f, 0.72f, 0.66f)
    rect(body, 0.48f, 0.34f, 0.66f, 0.46f)
    rect(body, 0.54f, 0.26f, 0.62f, 0.34f)
    var px = 0.45f
    while (px < 0.72f) {
        circle(detail, px, 0.72f, 0.025f)
        circle(detail, px + 0.02f, 0.84f, 0.025f)
        circle(detail, px + 0.02f, 0.53f, 0.022f)
        px += 0.05f
    }
    rect(body, 0.84f, 0.18f, 0.88f, 1f)
    rect(body, 0.83f, 0.24f, 0.89f, 0.3f)
    rect(body, 0.83f, 0.34f, 0.89f, 0.38f)
    rect(body, 0.858f, 0.08f, 0.862f, 0.18f)
}

internal fun CitySketch.bogota() {
    ridge(back, 1f, 0f, 0.5f, 0.18f, 0.34f, 0.3f, 0.21f, 0.34f, 0.21f, 0.46f, 0.3f, 0.62f, 0.42f, 0.8f, 0.34f, 1f, 0.48f)
    rect(body, 0.295f, 0.14f, 0.345f, 0.22f)
    poly(body, 0.29f, 0.14f, 0.32f, 0.11f, 0.35f, 0.14f)
    spire(body, 0.335f, 0.04f, 0.14f, 0.006f)
    rect(body, 0.52f, 0.34f, 0.6f, 1f)
    floors(0.53f, 0.59f, 0.38f, 0.98f, 0.04f, 0.01f)
    towers(0.4f, 0.62f, 0.48f, 0.62f, 0.5f, 0.68f, 0.7f, 0.58f, 0.76f, 0.2f, 0.72f, 0.28f, 0.84f, 0.7f, 0.92f)
}

internal fun CitySketch.bordeaux() {
    water = 0.8f
    rect(body, 0.12f, 0.56f, 0.88f, 0.8f)
    poly(body, 0.4f, 0.56f, 0.5f, 0.46f, 0.6f, 0.56f)
    poly(body, 0.12f, 0.56f, 0.14f, 0.5f, 0.3f, 0.5f, 0.32f, 0.56f)
    poly(body, 0.68f, 0.56f, 0.7f, 0.5f, 0.86f, 0.5f, 0.88f, 0.56f)
    arcade(0.14f, 0.86f, 0.68f, 0.8f, 0.045f, 0.025f)
    stripes(0.14f, 0.86f, 0.59f, 0.635f, 0.045f, 0.02f)
    rect(back, 0.12f, 0.8f, 0.88f, 0.9f)
    poly(back, 0.4f, 0.9f, 0.5f, 0.96f, 0.6f, 0.9f)
}

internal fun CitySketch.brisbane() {
    water = 0.84f
    lowCity(0.55f, 0.4f, 0.62f, 0.63f, 0.5f, 0.7f, 0.71f, 0.34f, 0.78f, 0.79f, 0.52f, 0.86f, 0.87f, 0.44f, 0.94f)
    rect(body, 0f, 0.62f, 0.8f, 0.66f)
    poly(body, 0.04f, 0.66f, 0.24f, 0.3f, 0.44f, 0.66f, 0.39f, 0.66f, 0.24f, 0.4f, 0.09f, 0.66f)
    poly(body, 0.4f, 0.66f, 0.58f, 0.36f, 0.76f, 0.66f, 0.71f, 0.66f, 0.58f, 0.45f, 0.45f, 0.66f)
    rect(body, 0.225f, 0.3f, 0.255f, 0.84f)
    rect(body, 0.565f, 0.36f, 0.595f, 0.84f)
    var px = 0.08f
    while (px < 0.74f) {
        cables.moveTo(x(px), y(0.62f))
        cables.lineTo(x(px + 0.06f), y(if (px < 0.4f) 0.44f else 0.5f))
        px += 0.08f
    }
}

internal fun CitySketch.budapest() {
    water = 0.84f
    rect(body, 0.06f, 0.64f, 0.94f, 0.84f)
    rect(body, 0.42f, 0.5f, 0.58f, 0.64f)
    dome(body, 0.5f, 0.52f, 0.07f, 0.18f)
    spire(body, 0.5f, 0.14f, 0.36f, 0.008f)
    var px = 0.09f
    while (px < 0.92f) {
        if (px < 0.4f || px > 0.6f) spire(body, px, 0.52f, 0.64f, 0.007f)
        px += 0.06f
    }
    spire(body, 0.3f, 0.4f, 0.64f, 0.012f)
    spire(body, 0.7f, 0.4f, 0.64f, 0.012f)
    arcade(0.08f, 0.92f, 0.7f, 0.8f, 0.035f, 0.018f)
    rect(back, 0.06f, 0.84f, 0.94f, 0.9f)
}

internal fun CitySketch.buenosAires() {
    lowCity(0f, 0.7f, 0.12f, 0.13f, 0.62f, 0.26f, 0.27f, 0.76f, 0.4f, 0.6f, 0.74f, 0.72f, 0.73f, 0.6f, 0.86f, 0.87f, 0.7f, 1f)
    obelisk(0.5f, 0.04f, 1f, 0.035f)
    rect(detail, 0.495f, 0.2f, 0.505f, 0.24f)
    rect(body, 0.36f, 0.94f, 0.64f, 1f)
}

internal fun CitySketch.busan() {
    water = 0.84f
    lowCity(0.02f, 0.44f, 0.08f, 0.09f, 0.36f, 0.15f, 0.16f, 0.5f, 0.22f, 0.7f, 0.48f, 0.76f, 0.77f, 0.38f, 0.83f, 0.84f, 0.52f, 0.9f)
    rect(body, 0f, 0.68f, 1f, 0.71f)
    rect(body, 0f, 0.74f, 1f, 0.755f)
    listOf(0.36f, 0.64f).forEach { tower ->
        rect(body, tower - 0.014f, 0.38f, tower + 0.014f, 0.84f)
        rect(body, tower - 0.02f, 0.5f, tower + 0.02f, 0.52f)
    }
    cables.moveTo(0f, y(0.64f))
    cables.quadraticTo(x(0.2f), y(0.6f), x(0.36f), y(0.38f))
    cables.quadraticTo(x(0.5f), y(0.86f), x(0.64f), y(0.38f))
    cables.quadraticTo(x(0.8f), y(0.6f), x(1f), y(0.64f))
}

internal fun CitySketch.calgary() {
    ridge(back, 1f, 0f, 0.7f, 0.1f, 0.56f, 0.2f, 0.62f, 0.32f, 0.48f, 0.44f, 0.6f, 0.58f, 0.5f, 0.72f, 0.6f, 0.86f, 0.46f, 1f, 0.58f)
    snowcap(0.32f, 0.48f, 0.03f)
    snowcap(0.86f, 0.46f, 0.03f)
    needleTower(0.36f, 0.12f, 0.3f, 1f, 0.07f)
    body.moveTo(x(0.58f), y(1f))
    body.quadraticTo(x(0.56f), y(0.5f), x(0.62f), y(0.26f))
    body.lineTo(x(0.68f), y(0.26f))
    body.quadraticTo(x(0.64f), y(0.5f), x(0.68f), y(1f))
    body.close()
    towers(0.74f, 0.5f, 0.8f, 0.18f, 0.6f, 0.24f, 0.82f, 0.64f, 0.88f)
}

internal fun CitySketch.capeTown() {
    water = 0.86f
    oval(back, 0.12f, 0.3f, 0.42f, 0.4f)
    ridge(body, 0.86f, 0.02f, 0.62f, 0.08f, 0.44f, 0.16f, 0.36f, 0.62f, 0.34f, 0.7f, 0.5f, 0.8f, 0.64f)
    ridge(back, 0.86f, 0.66f, 0.72f, 0.82f, 0.36f, 0.88f, 0.4f, 1f, 0.68f)
    stripes(0.2f, 0.6f, 0.4f, 0.6f, 0.08f, 0.006f)
}

internal fun CitySketch.chengdu() {
    bamboo(0.08f, 0.2f, back)
    bamboo(0.16f, 0.32f, back)
    bamboo(0.82f, 0.24f, back)
    bamboo(0.9f, 0.36f, back)
    oval(body, 0.36f, 0.56f, 0.64f, 1f)
    circle(body, 0.5f, 0.42f, 0.15f)
    circle(detail, 0.45f, 0.29f, 0.045f)
    circle(detail, 0.55f, 0.29f, 0.045f)
    oval(detail, 0.448f, 0.38f, 0.48f, 0.46f)
    oval(detail, 0.52f, 0.38f, 0.552f, 0.46f)
    circle(detail, 0.5f, 0.5f, 0.016f)
    oval(detail, 0.36f, 0.62f, 0.44f, 0.86f)
    oval(detail, 0.56f, 0.62f, 0.64f, 0.86f)
    oval(detail, 0.36f, 0.88f, 0.46f, 1f)
    oval(detail, 0.54f, 0.88f, 0.64f, 1f)
    bamboo(0.6f, 0.34f, body)
}

internal fun CitySketch.cologne() {
    water = 0.88f
    rect(body, 0.2f, 0.6f, 0.62f, 0.88f)
    poly(body, 0.3f, 0.6f, 0.32f, 0.54f, 0.6f, 0.54f, 0.62f, 0.6f)
    listOf(0.22f, 0.32f).forEach { tower ->
        rect(body, tower - 0.035f, 0.3f, tower + 0.035f, 0.88f)
        poly(body, tower - 0.035f, 0.3f, tower, 0.04f, tower + 0.035f, 0.3f)
        spire(body, tower - 0.03f, 0.24f, 0.32f, 0.005f)
        spire(body, tower + 0.03f, 0.24f, 0.32f, 0.005f)
        arch(detail, tower - 0.012f, 0.4f, tower + 0.012f, 0.56f)
    }
    spire(body, 0.5f, 0.38f, 0.56f, 0.008f)
    arcade(0.38f, 0.6f, 0.66f, 0.8f, 0.05f, 0.025f)
    rect(body, 0.62f, 0.76f, 1f, 0.79f)
    var span = 0.62f
    while (span < 1f) {
        cables.moveTo(x(span), y(0.8f))
        cables.quadraticTo(x(span + 0.06f), y(0.56f), x(span + 0.12f), y(0.8f))
        rect(body, span - 0.008f, 0.76f, span + 0.008f, 0.88f)
        span += 0.12f
    }
}

internal fun CitySketch.copenhagen() {
    water = 0.8f
    val tops = floatArrayOf(0.5f, 0.44f, 0.54f, 0.46f, 0.52f, 0.42f, 0.5f, 0.48f)
    tops.forEachIndexed { index, top ->
        val left = 0.02f + index * 0.12f
        rect(body, left, top, left + 0.11f, 0.8f)
        if (index % 2 == 0) {
            poly(body, left, top, left + 0.055f, top - 0.08f, left + 0.11f, top)
        } else {
            rect(body, left + 0.02f, top - 0.04f, left + 0.09f, top)
            rect(body, left + 0.037f, top - 0.08f, left + 0.073f, top - 0.04f)
        }
        var row = top + 0.06f
        while (row < 0.74f) {
            rect(detail, left + 0.02f, row, left + 0.04f, row + 0.04f)
            rect(detail, left + 0.07f, row, left + 0.09f, row + 0.04f)
            row += 0.09f
        }
    }
    poly(body, 0.2f, 0.83f, 0.42f, 0.83f, 0.4f, 0.88f, 0.22f, 0.88f)
    rect(body, 0.3f, 0.58f, 0.305f, 0.83f)
}

internal fun CitySketch.dallas() {
    lowCity(0f, 0.68f, 0.12f, 0.36f, 0.62f, 0.44f, 0.82f, 0.56f, 0.9f, 0.91f, 0.7f, 1f)
    poly(body, 0.18f, 1f, 0.18f, 0.42f, 0.24f, 0.28f, 0.3f, 0.42f, 0.3f, 1f)
    rect(body, 0.485f, 0.34f, 0.515f, 1f)
    circle(body, 0.5f, 0.27f, 0.1f)
    floors(0.46f, 0.54f, 0.22f, 0.32f, 0.03f, 0.006f)
    rect(body, 0.495f, 0.12f, 0.505f, 0.18f)
    rect(body, 0.62f, 0.38f, 0.7f, 1f)
    rect(body, 0.72f, 0.3f, 0.78f, 1f)
    poly(body, 0.72f, 0.3f, 0.75f, 0.22f, 0.78f, 0.3f)
    stripes(0.63f, 0.69f, 0.42f, 0.98f, 0.02f, 0.008f)
}

internal fun CitySketch.delhi() {
    lowCity(0f, 0.86f, 0.22f, 0.78f, 0.86f, 1f)
    rect(body, 0.32f, 0.32f, 0.68f, 1f)
    rect(body, 0.3f, 0.28f, 0.7f, 0.33f)
    rect(body, 0.38f, 0.22f, 0.62f, 0.28f)
    dome(body, 0.5f, 0.22f, 0.04f, 0.05f)
    arch(detail, 0.43f, 0.44f, 0.57f, 1f)
    arch(detail, 0.345f, 0.68f, 0.38f, 0.86f)
    arch(detail, 0.62f, 0.68f, 0.655f, 0.86f)
    rect(detail, 0.32f, 0.35f, 0.68f, 0.365f)
}

internal fun CitySketch.dubai() {
    water = 0.88f
    lowCity(0f, 0.7f, 0.1f, 0.12f, 0.6f, 0.2f, 0.46f, 0.56f, 0.54f, 0.55f, 0.66f, 0.62f, 0.9f, 0.7f, 1f)
    poly(
        body,
        0.3f, 0.88f, 0.31f, 0.6f, 0.33f, 0.6f, 0.335f, 0.4f, 0.35f, 0.4f, 0.355f, 0.24f, 0.362f, 0.24f, 0.365f, 0.02f,
        0.368f, 0.24f, 0.375f, 0.24f, 0.38f, 0.4f, 0.395f, 0.4f, 0.4f, 0.6f, 0.42f, 0.6f, 0.43f, 0.88f
    )
    body.moveTo(x(0.7f), y(0.88f))
    body.lineTo(x(0.7f), y(0.22f))
    body.quadraticTo(x(0.86f), y(0.4f), x(0.84f), y(0.88f))
    body.close()
    rect(body, 0.69f, 0.14f, 0.705f, 0.88f)
    rect(body, 0.66f, 0.5f, 0.7f, 0.515f)
    rect(detail, 0.7f, 0.3f, 0.71f, 0.8f)
}

internal fun CitySketch.dublin() {
    water = 0.86f
    lowCity(0f, 0.62f, 0.2f, 0.2f, 0.66f, 0.38f, 0.42f, 0.6f, 0.62f, 0.8f, 0.64f, 1f)
    poly(body, 0.74f, 0.86f, 0.746f, 0.02f, 0.752f, 0.86f)
    body.moveTo(x(0.1f), y(0.86f))
    body.quadraticTo(x(0.4f), y(0.48f), x(0.7f), y(0.86f))
    body.lineTo(x(0.66f), y(0.86f))
    body.quadraticTo(x(0.4f), y(0.56f), x(0.14f), y(0.86f))
    body.close()
    body.moveTo(x(0.08f), y(0.79f))
    body.quadraticTo(x(0.4f), y(0.6f), x(0.72f), y(0.79f))
    body.lineTo(x(0.72f), y(0.81f))
    body.quadraticTo(x(0.4f), y(0.63f), x(0.08f), y(0.81f))
    body.close()
    rect(body, 0.2f, 0.62f, 0.206f, 0.73f)
    rect(body, 0.6f, 0.62f, 0.606f, 0.73f)
    circle(body, 0.203f, 0.615f, 0.015f)
    circle(body, 0.603f, 0.615f, 0.015f)
}

internal fun CitySketch.durban() {
    water = 0.88f
    poly(body, 0.2f, 0.88f, 0.26f, 0.68f, 0.38f, 0.64f, 0.62f, 0.64f, 0.74f, 0.68f, 0.8f, 0.88f)
    body.moveTo(x(0.18f), y(0.88f))
    body.quadraticTo(x(0.5f), y(-0.2f), x(0.82f), y(0.88f))
    body.lineTo(x(0.79f), y(0.88f))
    body.quadraticTo(x(0.5f), y(-0.12f), x(0.21f), y(0.88f))
    body.close()
    stripes(0.28f, 0.72f, 0.7f, 0.86f, 0.04f, 0.008f)
    circle(body, 0.6f, 0.4f, 0.018f)
    palm(0.08f, 0.48f, 0.03f, 0.88f)
    palm(0.92f, 0.5f, -0.03f, 0.88f)
}

internal fun CitySketch.edmonton() {
    lowCity(0f, 0.5f, 0.08f, 0.09f, 0.58f, 0.15f, 0.86f, 0.54f, 0.92f, 0.93f, 0.46f, 1f)
    rect(body, 0.16f, 0.66f, 0.84f, 1f)
    rect(body, 0.38f, 0.56f, 0.62f, 0.66f)
    poly(body, 0.38f, 0.56f, 0.5f, 0.48f, 0.62f, 0.56f)
    rect(body, 0.42f, 0.4f, 0.58f, 0.5f)
    dome(body, 0.5f, 0.41f, 0.08f, 0.13f)
    rect(body, 0.493f, 0.2f, 0.507f, 0.28f)
    stripes(0.39f, 0.61f, 0.68f, 0.88f, 0.03f, 0.012f)
    arcade(0.18f, 0.36f, 0.72f, 0.84f, 0.045f, 0.02f)
    arcade(0.64f, 0.82f, 0.72f, 0.84f, 0.045f, 0.02f)
    oval(back, 0.02f, 0.86f, 0.2f, 1.04f)
    oval(back, 0.8f, 0.86f, 0.98f, 1.04f)
}

internal fun CitySketch.frankfurt() {
    water = 0.88f
    lowCity(0f, 0.7f, 0.1f, 0.88f, 0.72f, 1f)
    towers(0.24f, 0.4f, 0.32f, 0.32f, 0.5f, 0.38f, 0.78f, 0.52f, 0.86f)
    rect(body, 0.4f, 0.18f, 0.48f, 0.88f)
    rect(body, 0.41f, 0.08f, 0.415f, 0.18f)
    rect(body, 0.465f, 0.08f, 0.47f, 0.18f)
    stripes(0.41f, 0.47f, 0.22f, 0.86f, 0.02f, 0.006f)
    rect(body, 0.52f, 0.24f, 0.58f, 0.88f)
    circle(body, 0.55f, 0.24f, 0.03f)
    rect(body, 0.548f, 0.1f, 0.552f, 0.24f)
    rect(body, 0.66f, 0.3f, 0.74f, 0.88f)
    poly(body, 0.66f, 0.3f, 0.7f, 0.16f, 0.74f, 0.3f)
    floors(0.665f, 0.735f, 0.34f, 0.86f, 0.04f, 0.008f)
}

internal fun CitySketch.fukuoka() {
    water = 0.86f
    lowCity(0f, 0.7f, 0.1f, 0.11f, 0.62f, 0.2f, 0.22f, 0.74f, 0.34f, 0.88f, 0.66f, 1f)
    poly(body, 0.4f, 0.86f, 0.44f, 0.16f, 0.48f, 0.16f, 0.5f, 0.86f)
    rect(body, 0.43f, 0.12f, 0.49f, 0.16f)
    rect(body, 0.457f, 0.02f, 0.463f, 0.12f)
    floors(0.43f, 0.48f, 0.24f, 0.8f, 0.06f, 0.006f)
    dome(body, 0.72f, 0.86f, 0.14f, 0.18f)
    floors(0.6f, 0.84f, 0.76f, 0.84f, 0.04f, 0.006f)
}

internal fun CitySketch.glasgow() {
    water = 0.86f
    lowCity(0f, 0.7f, 0.06f, 0.88f, 0.66f, 1f)
    rect(body, 0.26f, 0.36f, 0.3f, 0.86f)
    rect(body, 0.06f, 0.3f, 0.46f, 0.36f)
    rect(body, 0.38f, 0.24f, 0.46f, 0.3f)
    rect(body, 0.08f, 0.36f, 0.083f, 0.56f)
    stripes(0.08f, 0.44f, 0.31f, 0.35f, 0.03f, 0.012f)
    stripes(0.265f, 0.295f, 0.4f, 0.84f, 0.06f, 0.03f)
    dome(body, 0.6f, 0.86f, 0.08f, 0.26f)
    dome(body, 0.66f, 0.86f, 0.08f, 0.22f)
    dome(body, 0.72f, 0.86f, 0.07f, 0.18f)
    dome(body, 0.78f, 0.86f, 0.06f, 0.13f)
    dome(detail, 0.66f, 0.86f, 0.004f, 0.2f)
    dome(detail, 0.72f, 0.86f, 0.004f, 0.16f)
}

internal fun CitySketch.guadalajara() {
    lowCity(0f, 0.82f, 0.18f, 0.82f, 0.82f, 1f)
    rect(body, 0.24f, 0.6f, 0.76f, 1f)
    listOf(0.3f, 0.7f).forEach { tower ->
        rect(body, tower - 0.05f, 0.4f, tower + 0.05f, 1f)
        rect(body, tower - 0.04f, 0.32f, tower + 0.04f, 0.4f)
        poly(body, tower - 0.04f, 0.32f, tower, 0.06f, tower + 0.04f, 0.32f)
        arch(detail, tower - 0.02f, 0.43f, tower + 0.02f, 0.53f)
        arch(detail, tower - 0.015f, 0.34f, tower + 0.015f, 0.39f)
    }
    dome(body, 0.5f, 0.6f, 0.08f, 0.14f)
    spire(body, 0.5f, 0.38f, 0.47f, 0.006f)
    arch(detail, 0.46f, 0.78f, 0.54f, 1f)
    circle(detail, 0.5f, 0.68f, 0.03f)
}

internal fun CitySketch.guatemala() {
    ridge(back, 1f, 0.5f, 0.86f, 0.74f, 0.3f, 0.78f, 0.3f, 0.84f, 0.38f, 0.88f, 0.36f, 1f, 0.6f)
    circle(back, 0.8f, 0.22f, 0.04f)
    circle(back, 0.84f, 0.14f, 0.05f)
    circle(back, 0.9f, 0.07f, 0.04f)
    ridge(body, 1f, 0f, 0.86f, 0.28f, 0.22f, 0.34f, 0.22f, 0.62f, 0.86f)
    poly(detail, 0.28f, 0.22f, 0.31f, 0.27f, 0.34f, 0.22f)
    towers(0.62f, 0.82f, 0.68f, 0.7f, 0.76f, 0.75f, 0.78f, 0.86f, 0.86f, 0.88f, 0.8f, 0.94f)
}

internal fun CitySketch.hamburg() {
    water = 0.86f
    rect(back, 0.84f, 0.3f, 0.86f, 0.86f)
    rect(back, 0.78f, 0.3f, 0.96f, 0.32f)
    rect(back, 0.1f, 0.4f, 0.12f, 0.86f)
    rect(back, 0.04f, 0.4f, 0.2f, 0.42f)
    rect(body, 0.26f, 0.6f, 0.74f, 0.86f)
    body.moveTo(x(0.26f), y(0.6f))
    body.lineTo(x(0.26f), y(0.38f))
    body.quadraticTo(x(0.32f), y(0.28f), x(0.38f), y(0.36f))
    body.quadraticTo(x(0.46f), y(0.22f), x(0.54f), y(0.34f))
    body.quadraticTo(x(0.62f), y(0.26f), x(0.68f), y(0.32f))
    body.quadraticTo(x(0.72f), y(0.36f), x(0.74f), y(0.42f))
    body.lineTo(x(0.74f), y(0.6f))
    body.close()
    rect(detail, 0.26f, 0.585f, 0.74f, 0.6f)
    floors(0.28f, 0.72f, 0.64f, 0.84f, 0.05f, 0.012f)
    stripes(0.3f, 0.72f, 0.44f, 0.56f, 0.06f, 0.006f)
}

internal fun CitySketch.houston() {
    lowCity(0f, 0.7f, 0.08f, 0.66f, 0.56f, 0.74f, 0.88f, 0.62f, 1f)
    rect(body, 0.12f, 0.36f, 0.16f, 1f)
    poly(body, 0.12f, 0.36f, 0.14f, 0.2f, 0.16f, 0.36f)
    poly(body, 0.12f, 0.9f, 0.1f, 1f, 0.12f, 1f)
    poly(body, 0.16f, 0.9f, 0.18f, 1f, 0.16f, 1f)
    rect(detail, 0.12f, 0.5f, 0.16f, 0.51f)
    rect(detail, 0.12f, 0.7f, 0.16f, 0.71f)
    arch(body, 0.28f, 0.26f, 0.36f, 1f)
    rect(body, 0.4f, 0.16f, 0.5f, 1f)
    stripes(0.41f, 0.49f, 0.2f, 0.98f, 0.02f, 0.006f)
    rect(body, 0.56f, 0.3f, 0.64f, 1f)
    poly(body, 0.56f, 0.3f, 0.6f, 0.2f, 0.64f, 0.3f)
    rect(body, 0.76f, 0.24f, 0.84f, 1f)
    poly(body, 0.76f, 0.24f, 0.8f, 0.16f, 0.84f, 0.24f)
}

internal fun CitySketch.istanbul() {
    water = 0.88f
    rect(body, 0.24f, 0.7f, 0.76f, 0.88f)
    rect(body, 0.36f, 0.56f, 0.64f, 0.7f)
    dome(body, 0.5f, 0.57f, 0.12f, 0.17f)
    rect(body, 0.497f, 0.34f, 0.503f, 0.41f)
    dome(body, 0.34f, 0.7f, 0.06f, 0.09f)
    dome(body, 0.66f, 0.7f, 0.06f, 0.09f)
    dome(body, 0.27f, 0.7f, 0.03f, 0.05f)
    dome(body, 0.73f, 0.7f, 0.03f, 0.05f)
    listOf(0.12f, 0.2f, 0.8f, 0.88f).forEach { minaret(it, 0.16f, 0.88f, 0.01f) }
    arcade(0.26f, 0.74f, 0.76f, 0.86f, 0.04f, 0.02f)
    stripes(0.38f, 0.62f, 0.6f, 0.66f, 0.03f, 0.012f)
}

internal fun CitySketch.jakarta() {
    lowCity(0f, 0.72f, 0.12f, 0.13f, 0.6f, 0.22f, 0.78f, 0.62f, 0.88f, 0.89f, 0.74f, 1f)
    rect(body, 0.3f, 0.88f, 0.7f, 1f)
    poly(body, 0.44f, 0.88f, 0.34f, 0.74f, 0.66f, 0.74f, 0.56f, 0.88f)
    poly(body, 0.47f, 0.74f, 0.485f, 0.2f, 0.515f, 0.2f, 0.53f, 0.74f)
    rect(body, 0.475f, 0.18f, 0.525f, 0.2f)
    body.moveTo(x(0.485f), y(0.18f))
    body.quadraticTo(x(0.47f), y(0.12f), x(0.5f), y(0.04f))
    body.quadraticTo(x(0.53f), y(0.12f), x(0.515f), y(0.18f))
    body.close()
}

internal fun CitySketch.johannesburg() {
    ridge(back, 1f, 0f, 0.8f, 0.08f, 0.66f, 0.28f, 0.66f, 0.36f, 0.8f)
    lowCity(0.74f, 0.62f, 0.8f, 0.82f, 0.54f, 0.88f, 0.9f, 0.66f, 1f)
    poly(body, 0.4f, 1f, 0.42f, 0.3f, 0.46f, 0.3f, 0.48f, 1f)
    rect(body, 0.405f, 0.22f, 0.475f, 0.3f)
    rect(body, 0.415f, 0.16f, 0.465f, 0.22f)
    rect(body, 0.437f, 0.04f, 0.443f, 0.16f)
    rect(detail, 0.405f, 0.255f, 0.475f, 0.265f)
    rect(body, 0.58f, 0.34f, 0.7f, 1f)
    rect(body, 0.58f, 0.28f, 0.7f, 0.33f)
    floors(0.59f, 0.69f, 0.38f, 0.98f, 0.04f, 0.012f)
}

internal fun CitySketch.kingston() {
    water = 0.86f
    ridge(back, 0.86f, 0f, 0.6f, 0.2f, 0.36f, 0.36f, 0.46f, 0.52f, 0.28f, 0.68f, 0.4f, 0.84f, 0.32f, 1f, 0.5f)
    towers(0.4f, 0.74f, 0.46f, 0.48f, 0.7f, 0.54f, 0.56f, 0.76f, 0.62f)
    palm(0.16f, 0.44f, 0.03f, 0.86f)
    palm(0.27f, 0.52f, -0.02f, 0.86f)
    palm(0.84f, 0.48f, -0.04f, 0.86f)
}

internal fun CitySketch.kualaLumpur() {
    lowCity(0f, 0.7f, 0.12f, 0.13f, 0.62f, 0.24f, 0.78f, 0.66f, 0.88f, 0.89f, 0.72f, 1f)
    listOf(0.38f, 0.62f).forEach { cx ->
        rect(body, cx - 0.055f, 0.5f, cx + 0.055f, 1f)
        rect(body, cx - 0.045f, 0.36f, cx + 0.045f, 0.5f)
        rect(body, cx - 0.035f, 0.26f, cx + 0.035f, 0.36f)
        rect(body, cx - 0.025f, 0.18f, cx + 0.025f, 0.26f)
        poly(body, cx - 0.012f, 0.18f, cx, 0.02f, cx + 0.012f, 0.18f)
        stripes(cx - 0.045f, cx + 0.045f, 0.54f, 0.98f, 0.02f, 0.006f)
    }
    rect(body, 0.42f, 0.5f, 0.58f, 0.53f)
    poly(body, 0.46f, 0.53f, 0.44f, 0.64f, 0.45f, 0.64f, 0.48f, 0.53f)
    poly(body, 0.54f, 0.53f, 0.56f, 0.64f, 0.55f, 0.64f, 0.52f, 0.53f)
}

internal fun CitySketch.kyiv() {
    lowCity(0f, 0.8f, 0.18f, 0.82f, 0.8f, 1f)
    rect(body, 0.24f, 0.62f, 0.76f, 1f)
    rect(body, 0.43f, 0.42f, 0.57f, 0.62f)
    onion(0.5f, 0.43f, 0.065f, 0.16f)
    listOf(0.32f, 0.68f).forEach { cx ->
        rect(body, cx - 0.03f, 0.5f, cx + 0.03f, 0.62f)
        onion(cx, 0.5f, 0.035f, 0.1f)
    }
    arcade(0.27f, 0.73f, 0.7f, 0.86f, 0.06f, 0.03f)
    arch(detail, 0.46f, 0.48f, 0.54f, 0.58f)
    arch(detail, 0.46f, 0.88f, 0.54f, 1f)
}

internal fun CitySketch.kyoto() {
    ridge(back, 1f, 0f, 0.7f, 0.3f, 0.52f, 0.6f, 0.64f, 1f, 0.5f)
    pagoda(0.64f, 1f, 5, 0.1f, 0.1f)
    rect(body, 0.18f, 0.5f, 0.205f, 1f)
    rect(body, 0.335f, 0.5f, 0.36f, 1f)
    poly(body, 0.13f, 0.42f, 0.41f, 0.42f, 0.39f, 0.47f, 0.15f, 0.47f)
    rect(body, 0.16f, 0.53f, 0.38f, 0.555f)
    rect(body, 0.262f, 0.47f, 0.278f, 0.53f)
}

internal fun CitySketch.lagos() {
    water = 0.84f
    lowCity(0.5f, 0.5f, 0.56f, 0.64f, 0.56f, 0.7f, 0.78f, 0.6f, 0.84f)
    towers(0.57f, 0.38f, 0.63f, 0.71f, 0.44f, 0.77f, 0.85f, 0.5f, 0.9f)
    rect(body, 0f, 0.74f, 1f, 0.77f)
    var pier = 0.03f
    while (pier < 1f) {
        rect(body, pier, 0.77f, pier + 0.012f, 0.84f)
        pier += 0.07f
    }
    rect(body, 0.26f, 0.4f, 0.28f, 0.84f)
    listOf(0.12f, 0.18f, 0.36f, 0.42f).forEach { anchor ->
        cables.moveTo(x(0.27f), y(0.42f))
        cables.lineTo(x(anchor), y(0.74f))
    }
    palm(0.06f, 0.5f, 0.03f, 0.84f)
}

internal fun CitySketch.lima() {
    water = 0.9f
    ridge(body, 0.9f, 0f, 0.58f, 0.5f, 0.58f, 0.58f, 0.62f, 0.66f, 0.9f)
    rect(body, 0.06f, 0.38f, 0.12f, 0.59f)
    rect(body, 0.14f, 0.44f, 0.2f, 0.59f)
    rect(body, 0.24f, 0.34f, 0.3f, 0.59f)
    rect(body, 0.34f, 0.46f, 0.42f, 0.59f)
    rect(body, 0.44f, 0.42f, 0.5f, 0.59f)
    floors(0.02f, 0.6f, 0.66f, 0.86f, 0.07f, 0.008f)
    cables.moveTo(x(0.76f), y(0.3f))
    cables.quadraticTo(x(0.82f), y(0.22f), x(0.88f), y(0.3f))
    cables.moveTo(x(0.76f), y(0.3f))
    cables.lineTo(x(0.82f), y(0.4f))
    cables.lineTo(x(0.88f), y(0.3f))
    circle(body, 0.82f, 0.41f, 0.012f)
}

internal fun CitySketch.liverpool() {
    water = 0.88f
    rect(back, 0.04f, 0.36f, 0.14f, 0.88f)
    rect(back, 0.62f, 0.6f, 0.84f, 0.88f)
    rect(back, 0.84f, 0.56f, 0.96f, 0.88f)
    dome(back, 0.9f, 0.56f, 0.04f, 0.06f)
    rect(body, 0.22f, 0.5f, 0.6f, 0.88f)
    listOf(0.3f, 0.52f).forEach { cx ->
        rect(body, cx - 0.04f, 0.32f, cx + 0.04f, 0.5f)
        circle(detail, cx, 0.41f, 0.04f)
        rect(body, cx - 0.03f, 0.25f, cx + 0.03f, 0.32f)
        dome(body, cx, 0.25f, 0.03f, 0.07f)
        poly(body, cx - 0.014f, 0.18f, cx, 0.12f, cx + 0.016f, 0.15f, cx + 0.004f, 0.18f)
    }
    floors(0.24f, 0.58f, 0.54f, 0.84f, 0.05f, 0.012f)
}

internal fun CitySketch.lyon() {
    water = 0.9f
    ridge(back, 0.9f, 0f, 0.54f, 0.3f, 0.46f, 0.6f, 0.52f, 0.86f, 0.74f, 1f, 0.8f)
    rect(body, 0.3f, 0.32f, 0.6f, 0.5f)
    listOf(0.3f, 0.6f).forEach { cx ->
        rect(body, cx - 0.025f, 0.22f, cx + 0.025f, 0.5f)
        rect(body, cx - 0.03f, 0.2f, cx + 0.03f, 0.22f)
    }
    poly(body, 0.4f, 0.32f, 0.45f, 0.26f, 0.5f, 0.32f)
    arcade(0.34f, 0.56f, 0.38f, 0.48f, 0.05f, 0.025f)
    poly(body, 0.7f, 0.6f, 0.725f, 0.14f, 0.735f, 0.14f, 0.76f, 0.6f)
    rect(body, 0f, 0.76f, 1f, 0.9f)
    stripes(0.02f, 0.98f, 0.79f, 0.86f, 0.05f, 0.02f)
}

internal fun CitySketch.madrid() {
    lowCity(0f, 0.74f, 0.14f, 0.86f, 0.74f, 1f)
    rect(body, 0.14f, 0.44f, 0.86f, 1f)
    rect(body, 0.36f, 0.36f, 0.64f, 0.44f)
    poly(body, 0.42f, 0.36f, 0.5f, 0.3f, 0.58f, 0.36f)
    rect(body, 0.47f, 0.24f, 0.53f, 0.3f)
    arch(detail, 0.44f, 0.56f, 0.56f, 1f)
    arch(detail, 0.31f, 0.6f, 0.39f, 1f)
    arch(detail, 0.61f, 0.6f, 0.69f, 1f)
    rect(detail, 0.18f, 0.66f, 0.24f, 1f)
    rect(detail, 0.76f, 0.66f, 0.82f, 1f)
    rect(detail, 0.14f, 0.47f, 0.86f, 0.485f)
}

internal fun CitySketch.manchester() {
    rect(back, 0.72f, 0.32f, 0.78f, 1f)
    poly(back, 0.72f, 0.32f, 0.75f, 0.2f, 0.78f, 0.32f)
    lowCity(0.82f, 0.7f, 0.94f)
    rect(body, 0.1f, 0.62f, 0.44f, 1f)
    rect(body, 0.3f, 0.24f, 0.33f, 0.62f)
    var row = 0.66f
    while (row < 0.96f) {
        stripes(0.12f, 0.42f, row, row + 0.04f, 0.04f, 0.02f)
        row += 0.08f
    }
    rect(body, 0.555f, 0.12f, 0.635f, 0.5f)
    rect(body, 0.56f, 0.5f, 0.62f, 1f)
    rect(body, 0.6f, 0.06f, 0.606f, 0.12f)
    floors(0.56f, 0.63f, 0.16f, 0.48f, 0.03f, 0.006f)
}

internal fun CitySketch.manila() {
    water = 0.82f
    dome(back, 0.5f, 0.82f, 0.12f, 0.2f)
    towers(0.66f, 0.5f, 0.7f, 0.71f, 0.42f, 0.75f, 0.76f, 0.56f, 0.8f, 0.81f, 0.46f, 0.85f)
    palm(0.12f, 0.4f, 0.03f, 0.82f)
    palm(0.24f, 0.5f, -0.02f, 0.82f)
    poly(body, 0.36f, 0.88f, 0.56f, 0.88f, 0.53f, 0.91f, 0.39f, 0.91f)
    rect(body, 0.32f, 0.86f, 0.6f, 0.866f)
    rect(body, 0.455f, 0.74f, 0.46f, 0.88f)
}

internal fun CitySketch.marseille() {
    water = 0.88f
    ridge(back, 0.88f, 0f, 0.7f, 0.24f, 0.48f, 0.36f, 0.44f, 0.5f, 0.46f, 0.8f, 0.7f, 1f, 0.74f)
    rect(body, 0.24f, 0.38f, 0.42f, 0.47f)
    dome(body, 0.28f, 0.38f, 0.03f, 0.05f)
    rect(body, 0.34f, 0.2f, 0.4f, 0.38f)
    rect(body, 0.364f, 0.12f, 0.376f, 0.2f)
    circle(body, 0.37f, 0.11f, 0.012f)
    arch(detail, 0.358f, 0.24f, 0.382f, 0.32f)
    var mast = 0.56f
    while (mast < 0.98f) {
        rect(body, mast, 0.7f, mast + 0.004f, 0.88f)
        rect(body, mast - 0.02f, 0.86f, mast + 0.024f, 0.88f)
        mast += 0.06f
    }
}

internal fun CitySketch.medellin() {
    ridge(back, 1f, 0f, 0.46f, 0.4f, 0.3f, 0.7f, 0.4f, 1f, 0.56f)
    var row = 0.5f
    while (row < 0.96f) {
        var px = 0.04f
        while (px < 0.96f) {
            rect(detail, px, row, px + 0.014f, row + 0.02f)
            px += 0.07f
        }
        row += 0.09f
    }
    poly(body, 0.48f, 1f, 0.5f, 0.34f, 0.52f, 0.34f, 0.54f, 1f)
    rect(body, 0.47f, 0.32f, 0.55f, 0.35f)
    cables.moveTo(0f, y(0.62f))
    cables.lineTo(x(1f), y(0.22f))
    rect(body, 0.238f, 0.524f, 0.242f, 0.56f)
    rect(body, 0.22f, 0.56f, 0.26f, 0.62f)
    rect(body, 0.738f, 0.324f, 0.742f, 0.36f)
    rect(body, 0.72f, 0.36f, 0.76f, 0.42f)
}

internal fun CitySketch.melbourne() {
    water = 0.88f
    towers(0.46f, 0.36f, 0.5f, 0.6f, 0.16f, 0.66f, 0.68f, 0.4f, 0.74f, 0.76f, 0.3f, 0.82f)
    rect(body, 0.5f, 0.14f, 0.58f, 0.88f)
    poly(body, 0.5f, 0.14f, 0.5f, 0.1f, 0.58f, 0.06f, 0.58f, 0.14f)
    rect(detail, 0.5f, 0.2f, 0.58f, 0.22f)
    floors(0.51f, 0.57f, 0.26f, 0.86f, 0.04f, 0.008f)
    rect(body, 0.08f, 0.66f, 0.44f, 0.88f)
    rect(body, 0.21f, 0.6f, 0.31f, 0.66f)
    dome(body, 0.26f, 0.6f, 0.05f, 0.1f)
    rect(body, 0.38f, 0.5f, 0.42f, 0.66f)
    circle(detail, 0.4f, 0.55f, 0.012f)
    arcade(0.1f, 0.42f, 0.72f, 0.86f, 0.045f, 0.025f)
}

internal fun CitySketch.mexicoCity() {
    ridge(back, 1f, 0.6f, 0.7f, 0.8f, 0.4f, 0.86f, 0.4f, 1.06f, 0.7f)
    lowCity(0f, 0.74f, 0.14f, 0.84f, 0.76f, 1f)
    rect(body, 0.4f, 0.88f, 0.6f, 1f)
    rect(body, 0.44f, 0.8f, 0.56f, 0.88f)
    rect(body, 0.485f, 0.23f, 0.515f, 0.8f)
    rect(body, 0.475f, 0.2f, 0.525f, 0.23f)
    poly(body, 0.48f, 0.19f, 0.44f, 0.1f, 0.5f, 0.15f, 0.56f, 0.1f, 0.52f, 0.19f)
    poly(body, 0.49f, 0.2f, 0.5f, 0.11f, 0.51f, 0.2f)
    circle(body, 0.5f, 0.1f, 0.015f)
    rect(body, 0.2f, 0.3f, 0.28f, 1f)
    rect(body, 0.21f, 0.24f, 0.27f, 0.3f)
    rect(body, 0.238f, 0.1f, 0.242f, 0.24f)
    floors(0.21f, 0.27f, 0.34f, 0.98f, 0.04f, 0.01f)
}

internal fun CitySketch.monterrey() {
    ridge(back, 1f, 0.3f, 0.8f, 0.5f, 0.28f, 0.58f, 0.38f, 0.66f, 0.36f, 0.74f, 0.22f, 0.94f, 0.7f, 1f, 0.76f)
    poly(body, 0.18f, 1f, 0.18f, 0.24f, 0.24f, 0.18f, 0.24f, 1f)
    rect(detail, 0.19f, 0.3f, 0.23f, 0.31f)
    towers(0.34f, 0.5f, 0.4f, 0.42f, 0.6f, 0.47f, 0.76f, 0.54f, 0.82f, 0.84f, 0.62f, 0.9f)
    stripes(0.35f, 0.39f, 0.54f, 0.98f, 0.02f, 0.008f)
}

internal fun CitySketch.montreal() {
    lowCity(0f, 0.74f, 0.1f, 0.88f, 0.7f, 1f)
    poly(body, 0.14f, 1f, 0.2f, 0.74f, 0.34f, 0.68f, 0.56f, 0.68f, 0.7f, 0.74f, 0.76f, 1f)
    poly(body, 0.64f, 0.78f, 0.8f, 0.16f, 0.87f, 0.18f, 0.75f, 0.82f)
    var anchor = 0.3f
    while (anchor < 0.62f) {
        cables.moveTo(x(0.81f), y(0.2f))
        cables.lineTo(x(anchor), y(0.7f))
        anchor += 0.08f
    }
    stripes(0.2f, 0.7f, 0.76f, 0.96f, 0.05f, 0.008f)
    floors(0.76f, 0.84f, 0.24f, 0.7f, 0.06f, 0.008f)
}

internal fun CitySketch.mumbai() {
    water = 0.88f
    rect(back, 0.74f, 0.5f, 0.98f, 0.88f)
    dome(back, 0.86f, 0.5f, 0.05f, 0.1f)
    rect(body, 0.28f, 0.4f, 0.72f, 0.88f)
    arch(detail, 0.43f, 0.52f, 0.57f, 0.88f)
    arch(detail, 0.32f, 0.6f, 0.38f, 0.74f)
    arch(detail, 0.62f, 0.6f, 0.68f, 0.74f)
    listOf(0.3f, 0.42f, 0.58f, 0.7f).forEach { cx ->
        rect(body, cx - 0.02f, 0.3f, cx + 0.02f, 0.4f)
        dome(body, cx, 0.3f, 0.02f, 0.05f)
    }
    stripes(0.3f, 0.7f, 0.42f, 0.46f, 0.02f, 0.008f)
    poly(body, 0.08f, 0.9f, 0.2f, 0.9f, 0.18f, 0.93f, 0.1f, 0.93f)
}

internal fun CitySketch.munich() {
    lowCity(0f, 0.78f, 0.14f, 0.86f, 0.76f, 1f)
    rect(body, 0.22f, 0.6f, 0.78f, 1f)
    poly(body, 0.22f, 0.6f, 0.26f, 0.46f, 0.74f, 0.46f, 0.78f, 0.6f)
    listOf(0.4f, 0.6f).forEach { cx ->
        rect(body, cx - 0.045f, 0.26f, cx + 0.045f, 1f)
        dome(body, cx, 0.27f, 0.045f, 0.13f)
        rect(body, cx - 0.006f, 0.08f, cx + 0.006f, 0.15f)
        arch(detail, cx - 0.015f, 0.32f, cx + 0.015f, 0.42f)
        arch(detail, cx - 0.015f, 0.5f, cx + 0.015f, 0.6f)
    }
    arcade(0.26f, 0.34f, 0.68f, 0.84f, 0.04f, 0.02f)
    arcade(0.66f, 0.74f, 0.68f, 0.84f, 0.04f, 0.02f)
}

internal fun CitySketch.nagoya() {
    lowCity(0f, 0.8f, 0.12f, 0.88f, 0.8f, 1f)
    castle(0.36f, 1f, 0.14f, 4, 0.1f)
    poly(body, 0.72f, 1f, 0.75f, 0.22f, 0.79f, 0.22f, 0.82f, 1f, 0.79f, 1f, 0.77f, 0.5f, 0.75f, 1f)
    rect(body, 0.74f, 0.34f, 0.8f, 0.37f)
    rect(body, 0.745f, 0.56f, 0.795f, 0.59f)
    rect(body, 0.767f, 0.08f, 0.773f, 0.22f)
}

internal fun CitySketch.naha() {
    rect(body, 0.32f, 0.56f, 0.345f, 1f)
    rect(body, 0.44f, 0.56f, 0.465f, 1f)
    rect(body, 0.535f, 0.56f, 0.56f, 1f)
    rect(body, 0.655f, 0.56f, 0.68f, 1f)
    poly(body, 0.26f, 0.57f, 0.32f, 0.48f, 0.68f, 0.48f, 0.74f, 0.57f)
    rect(body, 0.34f, 0.4f, 0.66f, 0.48f)
    poly(body, 0.3f, 0.41f, 0.36f, 0.32f, 0.64f, 0.32f, 0.7f, 0.41f)
    rect(body, 0.4f, 0.3f, 0.6f, 0.32f)
    rect(detail, 0.46f, 0.42f, 0.54f, 0.46f)
    palm(0.12f, 0.4f, 0.03f, 1f)
    palm(0.88f, 0.44f, -0.03f, 1f)
}

internal fun CitySketch.nairobi() {
    lowCity(0f, 0.74f, 0.08f, 0.84f, 0.7f, 0.92f, 0.93f, 0.78f, 1f)
    rect(body, 0.15f, 0.6f, 0.165f, 1f)
    oval(body, 0.04f, 0.52f, 0.28f, 0.6f)
    rect(body, 0.4f, 0.3f, 0.52f, 1f)
    oval(body, 0.36f, 0.24f, 0.56f, 0.3f)
    rect(body, 0.44f, 0.2f, 0.48f, 0.24f)
    stripes(0.41f, 0.51f, 0.34f, 0.98f, 0.02f, 0.008f)
    rect(body, 0.56f, 0.78f, 0.84f, 1f)
    poly(body, 0.54f, 0.78f, 0.7f, 0.6f, 0.86f, 0.78f)
    arcade(0.58f, 0.82f, 0.84f, 0.98f, 0.04f, 0.02f)
}

internal fun CitySketch.nashville() {
    lowCity(0f, 0.7f, 0.12f, 0.13f, 0.6f, 0.22f, 0.7f, 0.64f, 0.8f, 0.82f, 0.72f, 1f)
    rect(body, 0.44f, 0.36f, 0.56f, 1f)
    poly(body, 0.44f, 0.36f, 0.445f, 0.12f, 0.46f, 0.12f, 0.47f, 0.36f)
    poly(body, 0.53f, 0.36f, 0.54f, 0.12f, 0.555f, 0.12f, 0.56f, 0.36f)
    rect(body, 0.47f, 0.28f, 0.53f, 0.36f)
    circle(detail, 0.5f, 0.32f, 0.02f)
    stripes(0.45f, 0.55f, 0.4f, 0.98f, 0.02f, 0.008f)
    towers(0.26f, 0.46f, 0.34f, 0.62f, 0.52f, 0.68f)
}

internal fun CitySketch.osaka() {
    water = 0.9f
    rect(back, 0.84f, 0.3f, 0.9f, 0.9f)
    rect(back, 0.82f, 0.28f, 0.92f, 0.34f)
    oval(back, 0.02f, 0.74f, 0.22f, 0.94f)
    oval(back, 0.66f, 0.76f, 0.84f, 0.94f)
    castle(0.5f, 0.9f, 0.18f, 5, 0.08f)
}

internal fun CitySketch.ottawa() {
    water = 0.9f
    rect(back, 0f, 0.74f, 1f, 0.9f)
    rect(body, 0.16f, 0.54f, 0.84f, 0.74f)
    poly(body, 0.16f, 0.54f, 0.2f, 0.46f, 0.4f, 0.46f, 0.44f, 0.54f)
    poly(body, 0.56f, 0.54f, 0.6f, 0.46f, 0.8f, 0.46f, 0.84f, 0.54f)
    rect(body, 0.45f, 0.2f, 0.55f, 0.74f)
    poly(body, 0.44f, 0.2f, 0.5f, 0.06f, 0.56f, 0.2f)
    rect(body, 0.498f, 0f, 0.502f, 0.06f)
    circle(detail, 0.5f, 0.26f, 0.03f)
    arch(detail, 0.48f, 0.34f, 0.52f, 0.46f)
    listOf(0.18f, 0.3f, 0.7f, 0.82f).forEach { spire(body, it, 0.4f, 0.54f, 0.008f) }
    arcade(0.18f, 0.42f, 0.6f, 0.7f, 0.04f, 0.02f)
    arcade(0.58f, 0.82f, 0.6f, 0.7f, 0.04f, 0.02f)
}

internal fun CitySketch.prague() {
    water = 0.88f
    ridge(back, 0.88f, 0f, 0.52f, 0.6f, 0.5f, 1f, 0.6f)
    rect(body, 0.1f, 0.42f, 0.7f, 0.56f)
    stripes(0.12f, 0.68f, 0.46f, 0.52f, 0.03f, 0.012f)
    rect(body, 0.34f, 0.3f, 0.6f, 0.42f)
    spire(body, 0.36f, 0.12f, 0.42f, 0.013f)
    spire(body, 0.42f, 0.12f, 0.42f, 0.013f)
    rect(body, 0.5f, 0.2f, 0.56f, 0.42f)
    dome(body, 0.53f, 0.2f, 0.03f, 0.07f)
    rect(body, 0f, 0.76f, 1f, 0.79f)
    var pier = 0.06f
    while (pier < 1f) {
        rect(body, pier, 0.79f, pier + 0.03f, 0.88f)
        pier += 0.14f
    }
    rect(body, 0.84f, 0.56f, 0.92f, 0.79f)
    poly(body, 0.84f, 0.56f, 0.88f, 0.44f, 0.92f, 0.56f)
    arch(detail, 0.86f, 0.68f, 0.9f, 0.79f)
}

internal fun CitySketch.quebec() {
    water = 0.9f
    ridge(back, 0.9f, 0f, 0.66f, 0.72f, 0.66f, 0.82f, 0.9f)
    rect(body, 0.2f, 0.4f, 0.62f, 0.66f)
    poly(body, 0.2f, 0.4f, 0.22f, 0.33f, 0.34f, 0.33f, 0.36f, 0.4f)
    poly(body, 0.48f, 0.4f, 0.5f, 0.33f, 0.6f, 0.33f, 0.62f, 0.4f)
    rect(body, 0.36f, 0.22f, 0.48f, 0.66f)
    poly(body, 0.35f, 0.22f, 0.42f, 0.08f, 0.49f, 0.22f)
    listOf(0.22f, 0.6f).forEach { cx ->
        rect(body, cx - 0.02f, 0.34f, cx + 0.02f, 0.66f)
        poly(body, cx - 0.025f, 0.34f, cx, 0.24f, cx + 0.025f, 0.34f)
    }
    var row = 0.44f
    while (row < 0.62f) {
        stripes(0.25f, 0.58f, row, row + 0.03f, 0.04f, 0.015f)
        row += 0.06f
    }
}

internal fun CitySketch.rio() {
    water = 0.86f
    ridge(back, 0.86f, 0f, 0.7f, 0.12f, 0.42f, 0.2f, 0.32f, 0.26f, 0.38f, 0.46f, 0.86f)
    poly(body, 0.192f, 0.32f, 0.196f, 0.2f, 0.204f, 0.2f, 0.208f, 0.32f)
    rect(body, 0.17f, 0.21f, 0.23f, 0.225f)
    circle(body, 0.2f, 0.185f, 0.012f)
    dome(body, 0.52f, 0.86f, 0.06f, 0.22f)
    body.moveTo(x(0.62f), y(0.86f))
    body.cubicTo(x(0.62f), y(0.5f), x(0.66f), y(0.34f), x(0.72f), y(0.34f))
    body.cubicTo(x(0.78f), y(0.34f), x(0.82f), y(0.5f), x(0.84f), y(0.86f))
    body.close()
    cables.moveTo(x(0.52f), y(0.64f))
    cables.lineTo(x(0.72f), y(0.34f))
    rect(body, 0.6f, 0.52f, 0.625f, 0.55f)
}

internal fun CitySketch.riyadh() {
    lowCity(0f, 0.76f, 0.14f, 0.15f, 0.7f, 0.3f, 0.84f, 0.74f, 1f)
    body.moveTo(x(0.38f), y(1f))
    body.lineTo(x(0.4f), y(0.08f))
    body.lineTo(x(0.41f), y(0.08f))
    body.quadraticTo(x(0.46f), y(0.5f), x(0.51f), y(0.08f))
    body.lineTo(x(0.52f), y(0.08f))
    body.lineTo(x(0.54f), y(1f))
    body.close()
    rect(body, 0.415f, 0.16f, 0.505f, 0.18f)
    stripes(0.41f, 0.51f, 0.36f, 0.98f, 0.025f, 0.008f)
    poly(body, 0.64f, 1f, 0.71f, 0.2f, 0.78f, 1f)
    circle(detail, 0.71f, 0.42f, 0.032f)
    circle(body, 0.71f, 0.42f, 0.022f)
}

internal fun CitySketch.sanJose() {
    ridge(back, 1f, 0f, 0.7f, 0.2f, 0.5f, 0.36f, 0.38f, 0.42f, 0.38f, 0.56f, 0.48f, 0.8f, 0.42f, 1f, 0.6f)
    rect(body, 0.26f, 0.64f, 0.74f, 1f)
    poly(body, 0.36f, 0.64f, 0.5f, 0.54f, 0.64f, 0.64f)
    rect(body, 0.48f, 0.48f, 0.52f, 0.54f)
    rect(body, 0.36f, 0.6f, 0.38f, 0.64f)
    rect(body, 0.62f, 0.6f, 0.64f, 0.64f)
    dome(body, 0.3f, 0.64f, 0.035f, 0.06f)
    dome(body, 0.7f, 0.64f, 0.035f, 0.06f)
    stripes(0.38f, 0.62f, 0.68f, 0.88f, 0.04f, 0.016f)
    arcade(0.28f, 0.36f, 0.72f, 0.88f, 0.04f, 0.02f)
    arcade(0.64f, 0.72f, 0.72f, 0.88f, 0.04f, 0.02f)
}

internal fun CitySketch.sanJuan() {
    water = 0.88f
    rect(body, 0f, 0.62f, 0.7f, 0.88f)
    poly(body, 0.7f, 0.62f, 0.7f, 0.88f, 0.8f, 0.88f)
    rect(body, 0.5f, 0.44f, 0.6f, 0.62f)
    dome(body, 0.55f, 0.44f, 0.055f, 0.1f)
    circle(body, 0.55f, 0.33f, 0.012f)
    poly(body, 0.5f, 0.62f, 0.55f, 0.7f, 0.6f, 0.62f)
    rect(detail, 0.545f, 0.5f, 0.555f, 0.58f)
    floors(0f, 0.7f, 0.7f, 0.86f, 0.05f, 0.006f)
    palm(0.14f, 0.3f, 0.03f, 0.62f)
    palm(0.28f, 0.38f, -0.03f, 0.62f)
}

internal fun CitySketch.santiago() {
    ridge(back, 1f, 0f, 0.62f, 0.12f, 0.34f, 0.2f, 0.42f, 0.34f, 0.2f, 0.46f, 0.36f, 0.6f, 0.24f, 0.74f, 0.4f, 0.88f, 0.3f, 1f, 0.5f)
    snowcap(0.34f, 0.2f, 0.04f)
    snowcap(0.6f, 0.24f, 0.035f)
    snowcap(0.88f, 0.3f, 0.035f)
    poly(body, 0.56f, 1f, 0.57f, 0.12f, 0.6f, 0.08f, 0.63f, 0.12f, 0.64f, 1f)
    stripes(0.575f, 0.63f, 0.1f, 0.18f, 0.012f, 0.004f)
    floors(0.57f, 0.63f, 0.22f, 0.98f, 0.04f, 0.008f)
    towers(0.3f, 0.6f, 0.36f, 0.38f, 0.5f, 0.44f, 0.7f, 0.62f, 0.76f, 0.78f, 0.56f, 0.84f)
}

internal fun CitySketch.santoDomingo() {
    water = 0.9f
    rect(body, 0.14f, 0.48f, 0.86f, 0.9f)
    rect(body, 0.1f, 0.42f, 0.2f, 0.9f)
    rect(body, 0.8f, 0.42f, 0.9f, 0.9f)
    stripes(0.1f, 0.2f, 0.39f, 0.42f, 0.03f, 0.016f)
    stripes(0.8f, 0.9f, 0.39f, 0.42f, 0.03f, 0.016f)
    arcade(0.22f, 0.78f, 0.54f, 0.66f, 0.08f, 0.05f)
    arcade(0.22f, 0.78f, 0.72f, 0.88f, 0.08f, 0.05f)
    palm(0.95f, 0.36f, -0.03f, 0.9f)
    palm(0.04f, 0.32f, 0.02f, 0.9f)
}

internal fun CitySketch.sapporo() {
    ridge(back, 1f, 0f, 0.6f, 0.2f, 0.42f, 0.42f, 0.56f, 0.66f, 0.38f, 0.9f, 0.5f, 1f, 0.48f)
    snowcap(0.2f, 0.42f, 0.04f)
    snowcap(0.66f, 0.38f, 0.04f)
    poly(body, 0.42f, 1f, 0.47f, 0.42f, 0.53f, 0.42f, 0.58f, 1f, 0.55f, 1f, 0.5f, 0.6f, 0.45f, 1f)
    rect(body, 0.45f, 0.34f, 0.55f, 0.42f)
    circle(detail, 0.5f, 0.38f, 0.025f)
    poly(body, 0.47f, 0.34f, 0.49f, 0.12f, 0.51f, 0.12f, 0.53f, 0.34f)
    rect(body, 0.46f, 0.2f, 0.54f, 0.23f)
    rect(body, 0.497f, 0.04f, 0.503f, 0.12f)
    lowCity(0f, 0.84f, 0.3f, 0.7f, 0.86f, 1f)
}

internal fun CitySketch.sendai() {
    ridge(back, 1f, 0f, 0.8f, 0.3f, 0.72f, 0.7f, 0.74f, 1f, 0.84f)
    lowCity(0f, 0.86f, 0.24f, 0.76f, 0.88f, 1f)
    rect(body, 0.42f, 0.72f, 0.58f, 0.76f)
    poly(body, 0.44f, 0.72f, 0.47f, 0.26f, 0.53f, 0.26f, 0.56f, 0.72f)
    circle(body, 0.5f, 0.21f, 0.035f)
    poly(body, 0.485f, 0.18f, 0.5f, 0.1f, 0.515f, 0.18f)
    poly(detail, 0.47f, 0.4f, 0.5f, 0.46f, 0.53f, 0.4f, 0.5f, 0.43f)
    rect(detail, 0.497f, 0.48f, 0.503f, 0.7f)
}

internal fun CitySketch.seoul() {
    ridge(back, 1f, 0f, 0.84f, 0.12f, 0.64f, 0.28f, 0.58f, 0.44f, 0.66f, 0.6f, 0.86f)
    needleTower(0.28f, 0.08f, 0.32f, 0.59f, 0.05f)
    body.moveTo(x(0.7f), y(1f))
    body.quadraticTo(x(0.71f), y(0.4f), x(0.76f), y(0.04f))
    body.quadraticTo(x(0.81f), y(0.4f), x(0.82f), y(1f))
    body.close()
    rect(detail, 0.758f, 0.1f, 0.762f, 0.98f)
    towers(0.56f, 0.62f, 0.62f, 0.86f, 0.6f, 0.92f, 0.92f, 0.7f, 0.98f)
}

internal fun CitySketch.shanghai() {
    water = 0.88f
    lowCity(0f, 0.7f, 0.1f, 0.36f, 0.62f, 0.44f, 0.84f, 0.66f, 0.94f)
    poly(body, 0.22f, 0.88f, 0.27f, 0.64f, 0.28f, 0.66f, 0.25f, 0.88f)
    poly(body, 0.34f, 0.88f, 0.29f, 0.64f, 0.28f, 0.66f, 0.31f, 0.88f)
    rect(body, 0.272f, 0.1f, 0.288f, 0.88f)
    circle(body, 0.28f, 0.66f, 0.07f)
    circle(body, 0.28f, 0.36f, 0.05f)
    circle(body, 0.28f, 0.17f, 0.02f)
    rect(body, 0.278f, 0.02f, 0.282f, 0.1f)
    rect(body, 0.48f, 0.3f, 0.54f, 0.88f)
    poly(body, 0.48f, 0.3f, 0.51f, 0.12f, 0.54f, 0.3f)
    stripes(0.485f, 0.535f, 0.34f, 0.86f, 0.016f, 0.005f)
    body.moveTo(x(0.58f), y(0.88f))
    body.lineTo(x(0.6f), y(0.06f))
    body.quadraticTo(x(0.64f), y(0.03f), x(0.66f), y(0.08f))
    body.lineTo(x(0.68f), y(0.88f))
    body.close()
    poly(detail, 0.6f, 0.86f, 0.655f, 0.12f, 0.66f, 0.14f, 0.61f, 0.86f)
    poly(body, 0.72f, 0.88f, 0.73f, 0.12f, 0.79f, 0.12f, 0.8f, 0.88f)
    rect(detail, 0.745f, 0.15f, 0.775f, 0.2f)
}

internal fun CitySketch.saoPaulo() {
    lowCity(0f, 0.56f, 0.06f, 0.07f, 0.64f, 0.14f, 0.3f, 0.5f, 0.34f, 0.76f, 0.58f, 0.82f, 0.83f, 0.48f, 0.9f, 0.91f, 0.6f, 1f)
    rect(body, 0.16f, 0.2f, 0.26f, 1f)
    floors(0.17f, 0.25f, 0.24f, 0.98f, 0.035f, 0.01f)
    rect(body, 0.66f, 0.34f, 0.74f, 1f)
    rect(body, 0.68f, 0.24f, 0.72f, 0.34f)
    rect(body, 0.698f, 0.1f, 0.702f, 0.24f)
    rect(body, 0.34f, 0.62f, 0.37f, 1f)
    rect(body, 0.59f, 0.62f, 0.62f, 1f)
    rect(body, 0.34f, 0.58f, 0.62f, 0.62f)
    rect(body, 0.37f, 0.66f, 0.59f, 0.8f)
    stripes(0.38f, 0.58f, 0.68f, 0.78f, 0.03f, 0.012f)
}

internal fun CitySketch.taipei() {
    ridge(back, 1f, 0f, 0.7f, 0.2f, 0.5f, 0.36f, 0.6f, 0.7f, 0.44f, 1f, 0.6f)
    lowCity(0f, 0.84f, 0.3f, 0.7f, 0.82f, 1f)
    poly(body, 0.42f, 1f, 0.44f, 0.72f, 0.56f, 0.72f, 0.58f, 1f)
    repeat(8) { index ->
        val top = 0.72f - (index + 1) * 0.065f
        poly(body, 0.445f, top + 0.065f, 0.43f, top, 0.57f, top, 0.555f, top + 0.065f)
        rect(detail, 0.44f, top + 0.004f, 0.56f, top + 0.01f)
    }
    rect(body, 0.47f, 0.14f, 0.53f, 0.2f)
    rect(body, 0.496f, 0.02f, 0.504f, 0.14f)
    circle(detail, 0.5f, 0.78f, 0.02f)
}

internal fun CitySketch.telAviv() {
    water = 0.86f
    lowCity(0f, 0.56f, 0.08f, 0.09f, 0.62f, 0.16f, 0.17f, 0.5f, 0.24f, 0.25f, 0.6f, 0.32f, 0.82f, 0.6f, 0.9f, 0.91f, 0.66f, 1f)
    rect(back, 0f, 0.82f, 1f, 0.86f)
    rect(body, 0.5f, 0.22f, 0.58f, 0.82f)
    poly(body, 0.6f, 0.82f, 0.6f, 0.28f, 0.66f, 0.26f, 0.66f, 0.82f)
    rect(body, 0.68f, 0.3f, 0.75f, 0.82f)
    floors(0.51f, 0.57f, 0.26f, 0.8f, 0.04f, 0.008f)
    stripes(0.69f, 0.74f, 0.34f, 0.8f, 0.02f, 0.006f)
    palm(0.38f, 0.5f, 0.02f, 0.82f)
}

internal fun CitySketch.toronto() {
    water = 0.88f
    lowCity(0f, 0.64f, 0.08f, 0.09f, 0.56f, 0.16f, 0.17f, 0.68f, 0.26f, 0.62f, 0.5f, 0.68f, 0.69f, 0.6f, 0.76f, 0.77f, 0.44f, 0.83f, 0.84f, 0.58f, 0.92f, 0.93f, 0.66f, 1f)
    poly(body, 0.405f, 0.88f, 0.43f, 0.38f, 0.45f, 0.38f, 0.475f, 0.88f)
    oval(body, 0.405f, 0.34f, 0.475f, 0.4f)
    rect(detail, 0.41f, 0.365f, 0.47f, 0.375f)
    rect(body, 0.434f, 0.2f, 0.446f, 0.34f)
    rect(body, 0.428f, 0.19f, 0.452f, 0.21f)
    poly(body, 0.436f, 0.19f, 0.44f, 0.02f, 0.444f, 0.19f)
    dome(body, 0.58f, 0.88f, 0.08f, 0.13f)
    stripes(0.52f, 0.64f, 0.8f, 0.86f, 0.03f, 0.006f)
}

internal fun CitySketch.vancouver() {
    water = 0.86f
    ridge(back, 0.86f, 0f, 0.5f, 0.16f, 0.3f, 0.3f, 0.42f, 0.5f, 0.24f, 0.7f, 0.38f, 0.86f, 0.28f, 1f, 0.44f)
    snowcap(0.16f, 0.3f, 0.035f)
    snowcap(0.5f, 0.24f, 0.04f)
    snowcap(0.86f, 0.28f, 0.035f)
    towers(0.22f, 0.56f, 0.28f, 0.29f, 0.5f, 0.34f, 0.46f, 0.6f, 0.52f)
    rect(body, 0.37f, 0.44f, 0.42f, 0.86f)
    rect(body, 0.36f, 0.38f, 0.43f, 0.44f)
    rect(body, 0.393f, 0.3f, 0.397f, 0.38f)
    rect(body, 0.56f, 0.8f, 0.92f, 0.86f)
    var peak = 0.56f
    while (peak < 0.9f) {
        poly(body, peak, 0.8f, peak + 0.035f, 0.66f, peak + 0.07f, 0.8f)
        peak += 0.07f
    }
}

internal fun CitySketch.vienna() {
    wheel(0.28f, 0.42f, 0.28f, 1f)
    rect(body, 0.5f, 0.66f, 0.94f, 1f)
    poly(body, 0.5f, 0.66f, 0.54f, 0.5f, 0.9f, 0.5f, 0.94f, 0.66f)
    var zig = 0.56f
    while (zig < 0.88f) {
        poly(detail, zig, 0.62f, zig + 0.02f, 0.56f, zig + 0.04f, 0.62f, zig + 0.02f, 0.6f)
        zig += 0.05f
    }
    rect(body, 0.6f, 0.34f, 0.66f, 1f)
    poly(body, 0.6f, 0.34f, 0.63f, 0.04f, 0.66f, 0.34f)
    spire(body, 0.595f, 0.3f, 0.36f, 0.005f)
    spire(body, 0.665f, 0.3f, 0.36f, 0.005f)
    arch(detail, 0.62f, 0.42f, 0.64f, 0.52f)
    arcade(0.7f, 0.9f, 0.74f, 0.88f, 0.05f, 0.025f)
}

internal fun CitySketch.warsaw() {
    lowCity(0f, 0.76f, 0.2f, 0.8f, 0.74f, 1f)
    rect(body, 0.3f, 0.7f, 0.7f, 1f)
    rect(body, 0.38f, 0.54f, 0.62f, 0.7f)
    rect(body, 0.42f, 0.4f, 0.58f, 0.54f)
    rect(body, 0.45f, 0.28f, 0.55f, 0.4f)
    rect(body, 0.47f, 0.2f, 0.53f, 0.28f)
    poly(body, 0.485f, 0.2f, 0.5f, 0.02f, 0.515f, 0.2f)
    circle(detail, 0.5f, 0.34f, 0.025f)
    listOf(0.32f, 0.39f, 0.61f, 0.68f).forEach { spire(body, it, 0.6f, 0.72f, 0.007f) }
    stripes(0.43f, 0.57f, 0.42f, 0.53f, 0.025f, 0.008f)
    stripes(0.39f, 0.61f, 0.57f, 0.69f, 0.03f, 0.01f)
    stripes(0.32f, 0.68f, 0.74f, 0.98f, 0.035f, 0.012f)
}

internal fun CitySketch.washington() {
    rect(body, 0.1f, 0.72f, 0.7f, 1f)
    rect(body, 0.28f, 0.62f, 0.52f, 0.72f)
    poly(body, 0.3f, 0.62f, 0.4f, 0.56f, 0.5f, 0.62f)
    rect(body, 0.33f, 0.46f, 0.47f, 0.6f)
    dome(body, 0.4f, 0.47f, 0.075f, 0.16f)
    rect(body, 0.392f, 0.24f, 0.408f, 0.31f)
    circle(body, 0.4f, 0.22f, 0.015f)
    stripes(0.34f, 0.46f, 0.48f, 0.59f, 0.02f, 0.008f)
    stripes(0.3f, 0.5f, 0.64f, 0.71f, 0.03f, 0.01f)
    arcade(0.12f, 0.68f, 0.78f, 0.9f, 0.04f, 0.02f)
    obelisk(0.82f, 0.06f, 1f, 0.03f)
}

internal fun CitySketch.winnipeg() {
    water = 0.9f
    lowCity(0f, 0.7f, 0.08f, 0.09f, 0.64f, 0.16f, 0.86f, 0.68f, 0.94f)
    body.moveTo(x(0.2f), y(0.9f))
    body.quadraticTo(x(0.3f), y(0.64f), x(0.5f), y(0.6f))
    body.quadraticTo(x(0.72f), y(0.64f), x(0.82f), y(0.9f))
    body.close()
    body.moveTo(x(0.3f), y(0.64f))
    body.quadraticTo(x(0.38f), y(0.42f), x(0.56f), y(0.44f))
    body.quadraticTo(x(0.66f), y(0.48f), x(0.7f), y(0.64f))
    body.close()
    poly(body, 0.47f, 0.46f, 0.52f, 0.06f, 0.545f, 0.08f, 0.56f, 0.46f)
    floors(0.36f, 0.66f, 0.5f, 0.6f, 0.03f, 0.005f)
    stripes(0.49f, 0.55f, 0.14f, 0.44f, 0.02f, 0.004f)
}

internal fun CitySketch.wuhan() {
    water = 0.88f
    ridge(back, 0.88f, 0f, 0.8f, 0.2f, 0.7f, 0.6f, 0.8f)
    pagoda(0.36f, 0.88f, 5, 0.16f, 0.09f)
    rect(body, 0.62f, 0.7f, 1f, 0.74f)
    var span = 0.62f
    while (span < 1f) {
        rect(body, span, 0.74f, span + 0.016f, 0.88f)
        cables.moveTo(x(span), y(0.82f))
        cables.quadraticTo(x(span + 0.05f), y(0.74f), x(span + 0.1f), y(0.82f))
        span += 0.1f
    }
}

internal fun CitySketch.zurich() {
    water = 0.86f
    ridge(back, 0.86f, 0f, 0.6f, 0.1f, 0.46f, 0.2f, 0.52f, 0.3f, 0.4f, 0.42f, 0.5f, 0.6f, 0.36f, 0.76f, 0.48f, 0.9f, 0.4f, 1f, 0.5f)
    snowcap(0.3f, 0.4f, 0.03f)
    snowcap(0.6f, 0.36f, 0.03f)
    snowcap(0.9f, 0.4f, 0.03f)
    rect(body, 0.3f, 0.56f, 0.62f, 0.86f)
    listOf(0.38f, 0.5f).forEach { cx ->
        rect(body, cx - 0.04f, 0.3f, cx + 0.04f, 0.86f)
        dome(body, cx, 0.3f, 0.04f, 0.08f)
        arch(detail, cx - 0.014f, 0.36f, cx + 0.014f, 0.46f)
    }
    arcade(0.3f, 0.6f, 0.64f, 0.78f, 0.06f, 0.025f)
    rect(body, 0.7f, 0.66f, 0.86f, 0.86f)
    spire(body, 0.78f, 0.24f, 0.86f, 0.012f)
}
