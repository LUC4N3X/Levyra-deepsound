package com.luc4n3x.levyra.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import java.text.Normalizer
import java.util.Locale

private const val LANDMARK_MAX_ASPECT = 1.9f
private const val LANDMARK_DRIFT = 0.06f

internal enum class CityLandmark(val keys: List<String>) {
    Duomo(listOf("milano", "milan", "mailand", "milao")),
    Colosseum(listOf("roma", "rome", "rom")),
    Vesuvius(listOf("napoli", "naples", "napoles", "neapel")),
    Mole(listOf("torino", "turin")),
    Cupola(listOf("firenze", "florence", "florencia", "florenz")),
    Venice(listOf("venezia", "venice", "venecia", "venedig", "venise")),
    TwoTowers(listOf("bologna", "bolonia", "bologne")),
    Eiffel(listOf("paris", "parigi")),
    BigBen(listOf("london", "londra", "londres", "londen")),
    EmpireState(listOf("new york", "nueva york", "nyc", "new york city")),
    Palms(listOf("los angeles", "hollywood")),
    Beach(listOf("miami", "vice city")),
    TokyoTower(listOf("tokyo", "tokio")),
    GoldenGate(listOf("san francisco")),
    Chicago(listOf("chicago")),
    TvTower(listOf("berlin", "berlino")),
    Sagrada(listOf("barcelona", "barcellona", "barcelone")),
    Opera(listOf("sydney")),
    Needle(listOf("seattle")),
    Accra(listOf("accra")),
    Almaty(listOf("almaty", "alma ata")),
    Atlanta(listOf("atlanta")),
    Auckland(listOf("auckland")),
    Austin(listOf("austin")),
    Bangkok(listOf("bangkok")),
    Beijing(listOf("beijing", "pechino", "pekin", "peking")),
    Bengaluru(listOf("bengaluru", "bangalore")),
    Birmingham(listOf("birmingham")),
    Bogota(listOf("bogota")),
    Bordeaux(listOf("bordeaux", "burdeos")),
    Brisbane(listOf("brisbane")),
    Budapest(listOf("budapest")),
    BuenosAires(listOf("buenos aires")),
    Busan(listOf("busan", "pusan")),
    Calgary(listOf("calgary")),
    CapeTown(listOf("cape town", "citta del capo", "ciudad del cabo", "kapstadt", "le cap")),
    Chengdu(listOf("chengdu")),
    Cologne(listOf("cologne", "koln", "colonia")),
    Copenhagen(listOf("copenhagen", "copenaghen", "kobenhavn", "copenhague", "kopenhagen")),
    Dallas(listOf("dallas")),
    Delhi(listOf("delhi")),
    Dubai(listOf("dubai")),
    Dublin(listOf("dublin", "dublino")),
    Durban(listOf("durban")),
    Edmonton(listOf("edmonton")),
    Frankfurt(listOf("frankfurt", "francoforte", "francfort", "frankfort")),
    Fukuoka(listOf("fukuoka")),
    Glasgow(listOf("glasgow")),
    Guadalajara(listOf("guadalajara")),
    Guatemala(listOf("guatemala")),
    Hamburg(listOf("hamburg", "amburgo", "hamburgo", "hambourg")),
    Houston(listOf("houston")),
    Istanbul(listOf("istanbul", "estambul")),
    Jakarta(listOf("jakarta", "giacarta", "yakarta")),
    Johannesburg(listOf("johannesburg", "johannesburgo")),
    Kingston(listOf("kingston")),
    KualaLumpur(listOf("kuala lumpur")),
    Kyiv(listOf("kyiv", "kiev", "kiew", "kijow")),
    Kyoto(listOf("kyoto")),
    Lagos(listOf("lagos")),
    Lima(listOf("lima")),
    Liverpool(listOf("liverpool")),
    Lyon(listOf("lyon", "lione")),
    Madrid(listOf("madrid")),
    Manchester(listOf("manchester")),
    Manila(listOf("manila", "manille")),
    Marseille(listOf("marseille", "marsiglia", "marsella")),
    Medellin(listOf("medellin")),
    Melbourne(listOf("melbourne")),
    MexicoCity(listOf("mexico city", "ciudad de mexico", "citta del messico", "mexiko stadt", "cdmx")),
    Monterrey(listOf("monterrey")),
    Montreal(listOf("montreal")),
    Mumbai(listOf("mumbai", "bombay")),
    Munich(listOf("munich", "munchen", "monaco di baviera", "munique")),
    Nagoya(listOf("nagoya")),
    Naha(listOf("naha", "okinawa")),
    Nairobi(listOf("nairobi")),
    Nashville(listOf("nashville")),
    Osaka(listOf("osaka")),
    Ottawa(listOf("ottawa")),
    Prague(listOf("prague", "praga", "praha", "prag")),
    Quebec(listOf("quebec")),
    Rio(listOf("rio de janeiro", "rio")),
    Riyadh(listOf("riyadh", "riad", "riyad")),
    SanJose(listOf("san jose")),
    SanJuan(listOf("san juan")),
    Santiago(listOf("santiago")),
    SantoDomingo(listOf("santo domingo")),
    Sapporo(listOf("sapporo")),
    Sendai(listOf("sendai")),
    Seoul(listOf("seoul", "seul")),
    Shanghai(listOf("shanghai", "shangai", "schanghai", "xangai")),
    SaoPaulo(listOf("sao paulo", "san paolo")),
    Taipei(listOf("taipei")),
    TelAviv(listOf("tel aviv")),
    Toronto(listOf("toronto")),
    Vancouver(listOf("vancouver")),
    Vienna(listOf("vienna", "wien", "viena", "vienne")),
    Warsaw(listOf("warsaw", "varsavia", "warszawa", "varsovia", "varsovie", "warschau")),
    Washington(listOf("washington")),
    Winnipeg(listOf("winnipeg")),
    Wuhan(listOf("wuhan")),
    Zurich(listOf("zurich", "zurigo"));

    companion object {
        private val marks = Regex("\\p{M}+")
        private val separators = Regex("[^a-z0-9]+")

        fun match(name: String): CityLandmark? {
            val plain = Normalizer.normalize(name, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)
            val padded = " " + plain.replace(separators, " ").trim() + " "
            return entries.firstOrNull { landmark -> landmark.keys.any { key -> padded.contains(" $key ") } }
        }
    }
}

internal class CitySketch(val width: Float, val height: Float) {
    val back = Path()
    val body = Path()
    val detail = Path()
    val cables = Path()
    var water = 0f
    val ground: Float get() = if (water > 0f) water else 1f

    fun x(value: Float) = value * width
    fun y(value: Float) = value * height

    fun rect(path: Path, left: Float, top: Float, right: Float, bottom: Float) {
        path.addRect(Rect(x(left), y(top), x(right), y(bottom)))
    }

    fun poly(path: Path, vararg points: Float) {
        path.moveTo(x(points[0]), y(points[1]))
        var index = 2
        while (index < points.size) {
            path.lineTo(x(points[index]), y(points[index + 1]))
            index += 2
        }
        path.close()
    }

    fun oval(path: Path, left: Float, top: Float, right: Float, bottom: Float) {
        path.addOval(Rect(x(left), y(top), x(right), y(bottom)))
    }

    fun circle(path: Path, cx: Float, cy: Float, radius: Float) {
        path.addOval(Rect(Offset(x(cx), y(cy)), radius * height))
    }

    fun arch(path: Path, left: Float, top: Float, right: Float, bottom: Float) {
        val round = CornerRadius((x(right) - x(left)) / 2f)
        path.addRoundRect(RoundRect(x(left), y(top), x(right), y(bottom), topLeftCornerRadius = round, topRightCornerRadius = round))
    }

    fun spire(path: Path, cx: Float, tip: Float, base: Float, half: Float) {
        rect(path, cx - half, tip + half * 4f, cx + half, base)
        poly(path, cx - half * 1.4f, tip + half * 4f, cx, tip, cx + half * 1.4f, tip + half * 4f)
    }
}

internal fun Modifier.cityLandmark(landmark: CityLandmark, canvas: Color, accent: Color, travel: () -> Float = NoChartTravel): Modifier =
    drawWithCache {
        val sketchWidth = minOf(size.width, size.height * LANDMARK_MAX_ASPECT)
        val offsetX = (size.width - sketchWidth) / 2f
        val sketch = CitySketch(sketchWidth, size.height)
        sketch.draw(landmark)
        val backColor = lerp(canvas, accent, 0.22f)
        val bodyColor = lerp(canvas, accent, 0.62f)
        val detailColor = lerp(canvas, Color.Black, 0.28f)
        val waterColor = lerp(canvas, Color.Black, 0.22f)
        val ripple = accent.copy(alpha = 0.32f)
        val cable = Stroke(1.4f * density, cap = StrokeCap.Round)
        val waterTop = sketch.y(sketch.water)
        val driftLimit = 22f * density
        onDrawBehind {
            if (sketch.water > 0f) {
                drawRect(waterColor, Offset(0f, waterTop), Size(size.width, size.height - waterTop))
                val step = (size.height - waterTop) / 3f
                drawLine(ripple, Offset(size.width * 0.12f, waterTop + step), Offset(size.width * 0.34f, waterTop + step), density * 1.5f, StrokeCap.Round)
                drawLine(ripple, Offset(size.width * 0.58f, waterTop + step * 2f), Offset(size.width * 0.86f, waterTop + step * 2f), density * 1.5f, StrokeCap.Round)
            }
            val drift = (-travel() * LANDMARK_DRIFT).coerceIn(-driftLimit, driftLimit)
            translate(left = offsetX + drift * 1.8f) {
                drawPath(sketch.back, backColor)
            }
            translate(left = offsetX + drift) {
                drawPath(sketch.cables, bodyColor, style = cable)
                drawPath(sketch.body, bodyColor)
                drawPath(sketch.detail, detailColor)
            }
        }
    }

private fun CitySketch.draw(landmark: CityLandmark) {
    when (landmark) {
        CityLandmark.Duomo -> duomo()
        CityLandmark.Colosseum -> colosseum()
        CityLandmark.Vesuvius -> vesuvius()
        CityLandmark.Mole -> mole()
        CityLandmark.Cupola -> cupola()
        CityLandmark.Venice -> venice()
        CityLandmark.TwoTowers -> twoTowers()
        CityLandmark.Eiffel -> eiffel()
        CityLandmark.BigBen -> bigBen()
        CityLandmark.EmpireState -> empireState()
        CityLandmark.Palms -> palms(beach = false)
        CityLandmark.Beach -> palms(beach = true)
        CityLandmark.TokyoTower -> tokyoTower()
        CityLandmark.GoldenGate -> goldenGate()
        CityLandmark.Chicago -> chicago()
        CityLandmark.TvTower -> tvTower()
        CityLandmark.Sagrada -> sagrada()
        CityLandmark.Opera -> opera()
        CityLandmark.Needle -> needle()
        CityLandmark.Accra -> accra()
        CityLandmark.Almaty -> almaty()
        CityLandmark.Atlanta -> atlanta()
        CityLandmark.Auckland -> auckland()
        CityLandmark.Austin -> austin()
        CityLandmark.Bangkok -> bangkok()
        CityLandmark.Beijing -> beijing()
        CityLandmark.Bengaluru -> bengaluru()
        CityLandmark.Birmingham -> birmingham()
        CityLandmark.Bogota -> bogota()
        CityLandmark.Bordeaux -> bordeaux()
        CityLandmark.Brisbane -> brisbane()
        CityLandmark.Budapest -> budapest()
        CityLandmark.BuenosAires -> buenosAires()
        CityLandmark.Busan -> busan()
        CityLandmark.Calgary -> calgary()
        CityLandmark.CapeTown -> capeTown()
        CityLandmark.Chengdu -> chengdu()
        CityLandmark.Cologne -> cologne()
        CityLandmark.Copenhagen -> copenhagen()
        CityLandmark.Dallas -> dallas()
        CityLandmark.Delhi -> delhi()
        CityLandmark.Dubai -> dubai()
        CityLandmark.Dublin -> dublin()
        CityLandmark.Durban -> durban()
        CityLandmark.Edmonton -> edmonton()
        CityLandmark.Frankfurt -> frankfurt()
        CityLandmark.Fukuoka -> fukuoka()
        CityLandmark.Glasgow -> glasgow()
        CityLandmark.Guadalajara -> guadalajara()
        CityLandmark.Guatemala -> guatemala()
        CityLandmark.Hamburg -> hamburg()
        CityLandmark.Houston -> houston()
        CityLandmark.Istanbul -> istanbul()
        CityLandmark.Jakarta -> jakarta()
        CityLandmark.Johannesburg -> johannesburg()
        CityLandmark.Kingston -> kingston()
        CityLandmark.KualaLumpur -> kualaLumpur()
        CityLandmark.Kyiv -> kyiv()
        CityLandmark.Kyoto -> kyoto()
        CityLandmark.Lagos -> lagos()
        CityLandmark.Lima -> lima()
        CityLandmark.Liverpool -> liverpool()
        CityLandmark.Lyon -> lyon()
        CityLandmark.Madrid -> madrid()
        CityLandmark.Manchester -> manchester()
        CityLandmark.Manila -> manila()
        CityLandmark.Marseille -> marseille()
        CityLandmark.Medellin -> medellin()
        CityLandmark.Melbourne -> melbourne()
        CityLandmark.MexicoCity -> mexicoCity()
        CityLandmark.Monterrey -> monterrey()
        CityLandmark.Montreal -> montreal()
        CityLandmark.Mumbai -> mumbai()
        CityLandmark.Munich -> munich()
        CityLandmark.Nagoya -> nagoya()
        CityLandmark.Naha -> naha()
        CityLandmark.Nairobi -> nairobi()
        CityLandmark.Nashville -> nashville()
        CityLandmark.Osaka -> osaka()
        CityLandmark.Ottawa -> ottawa()
        CityLandmark.Prague -> prague()
        CityLandmark.Quebec -> quebec()
        CityLandmark.Rio -> rio()
        CityLandmark.Riyadh -> riyadh()
        CityLandmark.SanJose -> sanJose()
        CityLandmark.SanJuan -> sanJuan()
        CityLandmark.Santiago -> santiago()
        CityLandmark.SantoDomingo -> santoDomingo()
        CityLandmark.Sapporo -> sapporo()
        CityLandmark.Sendai -> sendai()
        CityLandmark.Seoul -> seoul()
        CityLandmark.Shanghai -> shanghai()
        CityLandmark.SaoPaulo -> saoPaulo()
        CityLandmark.Taipei -> taipei()
        CityLandmark.TelAviv -> telAviv()
        CityLandmark.Toronto -> toronto()
        CityLandmark.Vancouver -> vancouver()
        CityLandmark.Vienna -> vienna()
        CityLandmark.Warsaw -> warsaw()
        CityLandmark.Washington -> washington()
        CityLandmark.Winnipeg -> winnipeg()
        CityLandmark.Wuhan -> wuhan()
        CityLandmark.Zurich -> zurich()
    }
}

internal fun CitySketch.lowCity(vararg blocks: Float) {
    var index = 0
    while (index < blocks.size) {
        rect(back, blocks[index], blocks[index + 1], blocks[index + 2], ground)
        index += 3
    }
}

private fun CitySketch.duomo() {
    lowCity(0f, 0.8f, 0.12f, 0.88f, 0.78f, 1f)
    rect(body, 0.14f, 0.6f, 0.86f, 1f)
    poly(body, 0.34f, 0.6f, 0.5f, 0.4f, 0.66f, 0.6f)
    val spires = floatArrayOf(0.15f, 0.42f, 0.24f, 0.34f, 0.33f, 0.28f, 0.42f, 0.4f, 0.58f, 0.4f, 0.67f, 0.28f, 0.76f, 0.34f, 0.85f, 0.42f)
    var index = 0
    while (index < spires.size) {
        spire(body, spires[index], spires[index + 1], 0.62f, 0.011f)
        index += 2
    }
    spire(body, 0.5f, 0.1f, 0.44f, 0.009f)
    circle(body, 0.5f, 0.085f, 0.03f)
    arch(detail, 0.46f, 0.76f, 0.54f, 1f)
    arch(detail, 0.32f, 0.8f, 0.37f, 1f)
    arch(detail, 0.63f, 0.8f, 0.68f, 1f)
    arch(detail, 0.2f, 0.83f, 0.24f, 1f)
    arch(detail, 0.76f, 0.83f, 0.8f, 1f)
    circle(detail, 0.5f, 0.55f, 0.04f)
    arch(detail, 0.25f, 0.66f, 0.28f, 0.74f)
    arch(detail, 0.72f, 0.66f, 0.75f, 0.74f)
}

private fun CitySketch.colosseum() {
    lowCity(0f, 0.84f, 0.06f, 0.94f, 0.86f, 1f)
    val edge = floatArrayOf(0.06f, 0.4f, 0.6f, 0.38f, 0.7f, 0.46f, 0.78f, 0.5f, 0.85f, 0.62f, 0.94f, 0.68f)
    poly(body, 0.06f, 1f, 0.06f, 0.4f, 0.6f, 0.38f, 0.7f, 0.46f, 0.78f, 0.5f, 0.85f, 0.62f, 0.94f, 0.68f, 0.94f, 1f)
    fun edgeAt(px: Float): Float {
        var index = 0
        while (index < edge.size - 2) {
            val x0 = edge[index]
            val x1 = edge[index + 2]
            if (px <= x1) return edge[index + 1] + (edge[index + 3] - edge[index + 1]) * ((px - x0) / (x1 - x0))
            index += 2
        }
        return edge.last()
    }
    val rows = floatArrayOf(0.5f, 0.62f, 0.67f, 0.79f, 0.84f, 1f)
    var row = 0
    while (row < rows.size) {
        var px = 0.1f
        while (px < 0.9f) {
            if (rows[row] > edgeAt(px + 0.02f) + 0.04f) arch(detail, px, rows[row], px + 0.04f, rows[row + 1])
            px += 0.068f
        }
        row += 2
    }
    var attic = 0.1f
    while (attic < 0.56f) {
        rect(detail, attic, 0.43f, attic + 0.02f, 0.46f)
        attic += 0.07f
    }
}

private fun CitySketch.vesuvius() {
    water = 0.84f
    poly(back, 0f, 0.84f, 0f, 0.72f, 0.18f, 0.7f, 0.3f, 0.74f, 0.3f, 0.84f)
    poly(body, 0.06f, 0.84f, 0.2f, 0.66f, 0.3f, 0.52f, 0.36f, 0.5f, 0.44f, 0.56f, 0.56f, 0.34f, 0.66f, 0.34f, 0.8f, 0.56f, 0.94f, 0.74f, 1f, 0.78f, 1f, 0.84f)
    poly(detail, 0.57f, 0.345f, 0.61f, 0.385f, 0.65f, 0.345f)
    poly(detail, 0.44f, 0.56f, 0.5f, 0.66f, 0.47f, 0.56f)
    poly(body, 0.115f, 0.84f, 0.135f, 0.62f, 0.15f, 0.62f, 0.13f, 0.84f)
    oval(body, 0.03f, 0.56f, 0.25f, 0.64f)
    oval(body, 0.07f, 0.52f, 0.21f, 0.6f)
}

private fun CitySketch.mole() {
    lowCity(0.02f, 0.82f, 0.16f, 0.18f, 0.76f, 0.32f, 0.68f, 0.8f, 0.8f, 0.82f, 0.86f, 0.98f)
    rect(body, 0.38f, 0.66f, 0.62f, 1f)
    body.moveTo(x(0.38f), y(0.66f))
    body.quadraticTo(x(0.4f), y(0.5f), x(0.465f), y(0.38f))
    body.lineTo(x(0.535f), y(0.38f))
    body.quadraticTo(x(0.6f), y(0.5f), x(0.62f), y(0.66f))
    body.close()
    rect(body, 0.465f, 0.29f, 0.535f, 0.38f)
    poly(body, 0.475f, 0.29f, 0.5f, 0.02f, 0.525f, 0.29f)
    var px = 0.4f
    while (px < 0.6f) {
        arch(detail, px, 0.72f, px + 0.025f, 0.82f)
        px += 0.045f
    }
    arch(detail, 0.47f, 0.86f, 0.53f, 1f)
    rect(detail, 0.48f, 0.31f, 0.49f, 0.36f)
    rect(detail, 0.51f, 0.31f, 0.52f, 0.36f)
}

private fun CitySketch.cupola() {
    lowCity(0f, 0.84f, 0.1f, 0.9f, 0.82f, 1f)
    rect(body, 0.16f, 0.68f, 0.78f, 1f)
    poly(body, 0.16f, 0.68f, 0.24f, 0.6f, 0.34f, 0.68f)
    rect(body, 0.36f, 0.56f, 0.64f, 0.68f)
    body.moveTo(x(0.36f), y(0.56f))
    body.cubicTo(x(0.36f), y(0.36f), x(0.44f), y(0.3f), x(0.5f), y(0.28f))
    body.cubicTo(x(0.56f), y(0.3f), x(0.64f), y(0.36f), x(0.64f), y(0.56f))
    body.close()
    rect(body, 0.48f, 0.21f, 0.52f, 0.28f)
    poly(body, 0.48f, 0.21f, 0.5f, 0.15f, 0.52f, 0.21f)
    rect(body, 0.8f, 0.3f, 0.88f, 1f)
    rect(body, 0.795f, 0.28f, 0.885f, 0.31f)
    rect(detail, 0.497f, 0.31f, 0.503f, 0.56f)
    rect(detail, 0.43f, 0.36f, 0.436f, 0.56f)
    rect(detail, 0.564f, 0.36f, 0.57f, 0.56f)
    arch(detail, 0.82f, 0.36f, 0.86f, 0.46f)
    arch(detail, 0.82f, 0.52f, 0.86f, 0.62f)
    arch(detail, 0.82f, 0.68f, 0.86f, 0.78f)
    circle(detail, 0.47f, 0.84f, 0.04f)
    arch(detail, 0.44f, 0.9f, 0.5f, 1f)
}

private fun CitySketch.venice() {
    water = 0.8f
    rect(back, 0f, 0.7f, 0.18f, 0.8f)
    rect(body, 0.2f, 0.66f, 0.58f, 0.8f)
    oval(body, 0.23f, 0.58f, 0.31f, 0.7f)
    oval(body, 0.33f, 0.53f, 0.45f, 0.7f)
    oval(body, 0.47f, 0.58f, 0.55f, 0.7f)
    spire(body, 0.39f, 0.44f, 0.56f, 0.008f)
    rect(body, 0.66f, 0.32f, 0.74f, 0.8f)
    rect(body, 0.655f, 0.3f, 0.745f, 0.33f)
    poly(body, 0.655f, 0.3f, 0.7f, 0.12f, 0.745f, 0.3f)
    rect(back, 0.78f, 0.68f, 1f, 0.8f)
    arch(detail, 0.675f, 0.34f, 0.69f, 0.42f)
    arch(detail, 0.71f, 0.34f, 0.725f, 0.42f)
    var px = 0.23f
    while (px < 0.56f) {
        arch(detail, px, 0.72f, px + 0.04f, 0.8f)
        px += 0.065f
    }
    body.moveTo(x(0.16f), y(0.86f))
    body.quadraticTo(x(0.4f), y(0.97f), x(0.66f), y(0.85f))
    body.lineTo(x(0.68f), y(0.82f))
    body.quadraticTo(x(0.4f), y(0.93f), x(0.15f), y(0.84f))
    body.close()
    poly(body, 0.15f, 0.84f, 0.13f, 0.8f, 0.165f, 0.85f)
    rect(body, 0.56f, 0.7f, 0.565f, 0.88f)
    circle(body, 0.5f, 0.8f, 0.025f)
    rect(body, 0.492f, 0.82f, 0.508f, 0.89f)
}

private fun CitySketch.twoTowers() {
    lowCity(0f, 0.78f, 0.14f, 0.15f, 0.82f, 0.3f, 0.66f, 0.8f, 0.82f, 0.83f, 0.76f, 1f)
    poly(back, 0f, 0.78f, 0.07f, 0.72f, 0.14f, 0.78f)
    poly(back, 0.83f, 0.76f, 0.915f, 0.7f, 1f, 0.76f)
    rect(body, 0.42f, 0.08f, 0.5f, 1f)
    rect(body, 0.41f, 0.06f, 0.51f, 0.1f)
    poly(body, 0.55f, 1f, 0.585f, 0.4f, 0.645f, 0.42f, 0.62f, 1f)
    rect(body, 0.3f, 0.82f, 0.66f, 1f)
    var px = 0.32f
    while (px < 0.64f) {
        arch(detail, px, 0.88f, px + 0.035f, 1f)
        px += 0.06f
    }
    rect(detail, 0.45f, 0.2f, 0.47f, 0.25f)
    rect(detail, 0.45f, 0.4f, 0.47f, 0.45f)
}

private fun CitySketch.eiffel() {
    lowCity(0f, 0.8f, 0.22f, 0.78f, 0.82f, 1f)
    poly(back, 0f, 0.8f, 0.04f, 0.74f, 0.18f, 0.74f, 0.22f, 0.8f)
    poly(back, 0.78f, 0.82f, 0.82f, 0.76f, 0.96f, 0.76f, 1f, 0.82f)
    body.moveTo(x(0.3f), y(1f))
    body.quadraticTo(x(0.42f), y(0.72f), x(0.465f), y(0.42f))
    body.lineTo(x(0.485f), y(0.12f))
    body.lineTo(x(0.5f), y(0.02f))
    body.lineTo(x(0.515f), y(0.12f))
    body.lineTo(x(0.535f), y(0.42f))
    body.quadraticTo(x(0.58f), y(0.72f), x(0.7f), y(1f))
    body.lineTo(x(0.62f), y(1f))
    body.quadraticTo(x(0.5f), y(0.78f), x(0.38f), y(1f))
    body.close()
    rect(body, 0.37f, 0.7f, 0.63f, 0.735f)
    rect(body, 0.44f, 0.42f, 0.56f, 0.445f)
    rect(body, 0.475f, 0.16f, 0.525f, 0.18f)
    poly(detail, 0.47f, 0.69f, 0.5f, 0.46f, 0.53f, 0.69f)
    poly(detail, 0.488f, 0.4f, 0.5f, 0.2f, 0.512f, 0.4f)
}

private fun CitySketch.bigBen() {
    water = 0.9f
    rect(body, 0.06f, 0.66f, 0.56f, 0.9f)
    var turret = 0.08f
    while (turret < 0.56f) {
        spire(body, turret, 0.56f, 0.66f, 0.01f)
        turret += 0.08f
    }
    rect(body, 0.56f, 0.38f, 0.66f, 0.9f)
    rect(body, 0.55f, 0.24f, 0.67f, 0.38f)
    poly(body, 0.55f, 0.24f, 0.61f, 0.04f, 0.67f, 0.24f)
    rect(back, 0.68f, 0.72f, 0.98f, 0.9f)
    circle(detail, 0.61f, 0.31f, 0.045f)
    var window = 0.1f
    while (window < 0.54f) {
        arch(detail, window, 0.72f, window + 0.02f, 0.82f)
        window += 0.05f
    }
    arch(detail, 0.595f, 0.44f, 0.625f, 0.54f)
    arch(detail, 0.595f, 0.6f, 0.625f, 0.7f)
}

private fun CitySketch.empireState() {
    lowCity(0.04f, 0.62f, 0.15f, 0.16f, 0.5f, 0.26f, 0.27f, 0.7f, 0.37f, 0.63f, 0.56f, 0.73f, 0.74f, 0.66f, 0.83f, 0.84f, 0.46f, 0.94f)
    poly(back, 0.84f, 0.46f, 0.89f, 0.36f, 0.94f, 0.46f)
    rect(body, 0.39f, 0.6f, 0.61f, 1f)
    rect(body, 0.42f, 0.4f, 0.58f, 0.6f)
    rect(body, 0.455f, 0.26f, 0.545f, 0.4f)
    rect(body, 0.475f, 0.17f, 0.525f, 0.26f)
    rect(body, 0.495f, 0.02f, 0.505f, 0.17f)
    var px = 0.41f
    while (px < 0.59f) {
        rect(detail, px, 0.64f, px + 0.012f, 0.98f)
        px += 0.035f
    }
    rect(detail, 0.44f, 0.44f, 0.452f, 0.58f)
    rect(detail, 0.494f, 0.44f, 0.506f, 0.58f)
    rect(detail, 0.548f, 0.44f, 0.56f, 0.58f)
    rect(detail, 0.494f, 0.29f, 0.506f, 0.38f)
}

private fun CitySketch.frond(cx: Float, cy: Float, dx: Float, dy: Float) {
    body.moveTo(x(cx), y(cy))
    body.quadraticTo(x(cx + dx * 0.5f), y(cy + dy * 0.5f - 0.1f), x(cx + dx), y(cy + dy))
    body.quadraticTo(x(cx + dx * 0.5f), y(cy + dy * 0.5f - 0.03f), x(cx), y(cy + 0.03f))
    body.close()
}

internal fun CitySketch.palm(base: Float, top: Float, lean: Float, ground: Float) {
    body.moveTo(x(base - 0.012f), y(ground))
    body.quadraticTo(x(base + lean * 0.3f), y((ground + top) / 2f), x(base + lean - 0.008f), y(top))
    body.lineTo(x(base + lean + 0.008f), y(top))
    body.quadraticTo(x(base + lean * 0.3f + 0.02f), y((ground + top) / 2f), x(base + 0.012f), y(ground))
    body.close()
    val cx = base + lean
    frond(cx, top, -0.13f, 0.1f)
    frond(cx, top, 0.13f, 0.1f)
    frond(cx, top, -0.09f, 0.16f)
    frond(cx, top, 0.09f, 0.16f)
    frond(cx, top, -0.02f, -0.06f)
}

private fun CitySketch.palms(beach: Boolean) {
    val ground = if (beach) 0.82f else 1f
    if (beach) {
        water = 0.82f
        circle(back, 0.72f, 0.34f, 0.14f)
        lowCity(0.4f, 0.6f, 0.47f, 0.48f, 0.52f, 0.55f, 0.56f, 0.66f, 0.62f)
    } else {
        back.moveTo(0f, y(1f))
        back.lineTo(0f, y(0.66f))
        back.quadraticTo(x(0.25f), y(0.5f), x(0.5f), y(0.64f))
        back.quadraticTo(x(0.72f), y(0.52f), x(1f), y(0.62f))
        back.lineTo(x(1f), y(1f))
        back.close()
        lowCity(0.4f, 0.78f, 0.46f, 0.47f, 0.7f, 0.53f, 0.54f, 0.82f, 0.6f)
    }
    palm(0.18f, 0.3f, 0.04f, ground)
    palm(0.3f, 0.42f, -0.02f, ground)
    palm(0.82f, 0.36f, -0.05f, ground)
}

private fun CitySketch.tokyoTower() {
    lowCity(0f, 0.78f, 0.12f, 0.13f, 0.7f, 0.24f, 0.25f, 0.84f, 0.34f, 0.66f, 0.82f, 0.76f, 0.77f, 0.72f, 0.88f, 0.89f, 0.8f, 1f)
    body.moveTo(x(0.34f), y(1f))
    body.quadraticTo(x(0.44f), y(0.72f), x(0.47f), y(0.48f))
    body.lineTo(x(0.49f), y(0.18f))
    body.lineTo(x(0.51f), y(0.18f))
    body.lineTo(x(0.53f), y(0.48f))
    body.quadraticTo(x(0.56f), y(0.72f), x(0.66f), y(1f))
    body.lineTo(x(0.6f), y(1f))
    body.quadraticTo(x(0.5f), y(0.82f), x(0.4f), y(1f))
    body.close()
    rect(body, 0.42f, 0.48f, 0.58f, 0.54f)
    rect(body, 0.465f, 0.27f, 0.535f, 0.31f)
    rect(body, 0.496f, 0.02f, 0.504f, 0.18f)
    rect(detail, 0.43f, 0.5f, 0.57f, 0.515f)
    poly(detail, 0.475f, 0.46f, 0.5f, 0.33f, 0.525f, 0.46f)
    poly(detail, 0.44f, 0.86f, 0.5f, 0.6f, 0.56f, 0.86f)
}

private fun CitySketch.goldenGate() {
    water = 0.82f
    back.moveTo(0f, y(0.82f))
    back.quadraticTo(x(0.08f), y(0.6f), x(0.2f), y(0.66f))
    back.lineTo(x(0.2f), y(0.82f))
    back.close()
    back.moveTo(x(0.78f), y(0.82f))
    back.quadraticTo(x(0.9f), y(0.56f), x(1f), y(0.64f))
    back.lineTo(x(1f), y(0.82f))
    back.close()
    listOf(0.26f, 0.72f).forEach { tower ->
        rect(body, tower - 0.03f, 0.14f, tower + 0.03f, 0.9f)
        rect(detail, tower - 0.012f, 0.2f, tower + 0.012f, 0.32f)
        rect(detail, tower - 0.012f, 0.36f, tower + 0.012f, 0.5f)
        rect(detail, tower - 0.012f, 0.68f, tower + 0.012f, 0.82f)
    }
    rect(body, 0f, 0.6f, 1f, 0.64f)
    cables.moveTo(0f, y(0.5f))
    cables.quadraticTo(x(0.14f), y(0.42f), x(0.26f), y(0.15f))
    cables.quadraticTo(x(0.49f), y(0.72f), x(0.72f), y(0.15f))
    cables.quadraticTo(x(0.86f), y(0.42f), x(1f), y(0.5f))
    var hanger = 0.32f
    while (hanger < 0.68f) {
        val t = (hanger - 0.26f) / 0.46f
        val sag = (1f - t) * (1f - t) * 0.15f + 2f * (1f - t) * t * 0.72f + t * t * 0.15f
        cables.moveTo(x(hanger), y(sag))
        cables.lineTo(x(hanger), y(0.6f))
        hanger += 0.06f
    }
}

private fun CitySketch.chicago() {
    water = 0.92f
    lowCity(0f, 0.7f, 0.08f, 0.31f, 0.6f, 0.39f, 0.64f, 0.54f, 0.72f, 0.73f, 0.66f, 0.82f, 0.83f, 0.76f, 0.92f, 0.93f, 0.68f, 1f)
    rect(body, 0.42f, 0.3f, 0.5f, 0.92f)
    rect(body, 0.5f, 0.2f, 0.56f, 0.92f)
    rect(body, 0.56f, 0.36f, 0.62f, 0.92f)
    rect(body, 0.505f, 0.05f, 0.511f, 0.2f)
    rect(body, 0.545f, 0.08f, 0.551f, 0.2f)
    poly(body, 0.13f, 0.92f, 0.16f, 0.3f, 0.24f, 0.3f, 0.27f, 0.92f)
    rect(body, 0.175f, 0.12f, 0.181f, 0.3f)
    rect(body, 0.219f, 0.12f, 0.225f, 0.3f)
    poly(detail, 0.16f, 0.4f, 0.24f, 0.56f, 0.24f, 0.6f, 0.16f, 0.44f)
    poly(detail, 0.24f, 0.4f, 0.16f, 0.56f, 0.16f, 0.6f, 0.24f, 0.44f)
    var px = 0.435f
    while (px < 0.61f) {
        rect(detail, px, 0.42f, px + 0.01f, 0.9f)
        px += 0.03f
    }
}

private fun CitySketch.tvTower() {
    lowCity(0.64f, 0.8f, 0.76f, 0.78f, 0.74f, 0.9f, 0.91f, 0.82f, 1f)
    poly(body, 0.485f, 1f, 0.49f, 0.32f, 0.51f, 0.32f, 0.515f, 1f)
    circle(body, 0.5f, 0.32f, 0.11f)
    rect(body, 0.488f, 0.42f, 0.512f, 0.46f)
    rect(body, 0.496f, 0.02f, 0.504f, 0.22f)
    rect(detail, 0.42f, 0.3f, 0.58f, 0.315f)
    rect(body, 0.05f, 0.68f, 0.35f, 0.72f)
    rect(body, 0.15f, 0.62f, 0.25f, 0.68f)
    oval(body, 0.18f, 0.56f, 0.22f, 0.62f)
    var column = 0.06f
    while (column < 0.35f) {
        rect(body, column, 0.72f, column + 0.022f, 1f)
        column += 0.054f
    }
}

private fun CitySketch.sagrada() {
    lowCity(0f, 0.8f, 0.16f, 0.84f, 0.78f, 1f)
    rect(body, 0.2f, 0.72f, 0.8f, 1f)
    val towers = floatArrayOf(0.26f, 0.28f, 0.36f, 0.2f, 0.64f, 0.2f, 0.74f, 0.28f, 0.44f, 0.3f, 0.56f, 0.3f)
    var index = 0
    while (index < towers.size) {
        val cx = towers[index]
        body.moveTo(x(cx - 0.035f), y(0.8f))
        body.quadraticTo(x(cx - 0.03f), y(towers[index + 1] + 0.12f), x(cx), y(towers[index + 1]))
        body.quadraticTo(x(cx + 0.03f), y(towers[index + 1] + 0.12f), x(cx + 0.035f), y(0.8f))
        body.close()
        circle(body, cx, towers[index + 1] - 0.015f, 0.018f)
        index += 2
    }
    body.moveTo(x(0.46f), y(0.8f))
    body.quadraticTo(x(0.47f), y(0.14f), x(0.5f), y(0.04f))
    body.quadraticTo(x(0.53f), y(0.14f), x(0.54f), y(0.8f))
    body.close()
    arch(detail, 0.45f, 0.82f, 0.55f, 1f)
    arch(detail, 0.3f, 0.86f, 0.36f, 1f)
    arch(detail, 0.64f, 0.86f, 0.7f, 1f)
}

private fun CitySketch.opera() {
    water = 0.84f
    cables.moveTo(x(0.62f), y(0.84f))
    cables.quadraticTo(x(0.82f), y(0.34f), x(1.02f), y(0.84f))
    rect(back, 0.6f, 0.62f, 1f, 0.64f)
    rect(body, 0.1f, 0.78f, 0.82f, 0.84f)
    val sails = floatArrayOf(0.14f, 0.4f, 0.33f, 0.42f, 0.3f, 0.5f, 0.44f, 0.34f, 0.44f, 0.62f, 0.55f, 0.46f, 0.6f, 0.76f, 0.7f, 0.56f)
    var index = 0
    while (index < sails.size) {
        val left = sails[index]
        val right = sails[index + 1]
        val peakX = sails[index + 2]
        val peakY = sails[index + 3]
        body.moveTo(x(left), y(0.78f))
        body.quadraticTo(x(peakX - 0.06f), y(peakY + 0.06f), x(peakX), y(peakY))
        body.quadraticTo(x(peakX + 0.03f), y(0.62f), x(right), y(0.78f))
        body.close()
        index += 4
    }
}

private fun CitySketch.needle() {
    poly(back, 0.6f, 1f, 0.82f, 0.48f, 0.88f, 0.46f, 1f, 0.7f, 1f, 1f)
    lowCity(0f, 0.74f, 0.08f, 0.09f, 0.64f, 0.17f, 0.18f, 0.8f, 0.26f, 0.68f, 0.82f, 0.76f)
    poly(body, 0.4f, 1f, 0.48f, 0.34f, 0.52f, 0.34f, 0.6f, 1f, 0.56f, 1f, 0.5f, 0.56f, 0.44f, 1f)
    oval(body, 0.36f, 0.24f, 0.64f, 0.32f)
    poly(body, 0.42f, 0.25f, 0.5f, 0.17f, 0.58f, 0.25f)
    rect(body, 0.496f, 0.02f, 0.504f, 0.18f)
    rect(body, 0.42f, 0.7f, 0.58f, 0.72f)
    rect(detail, 0.38f, 0.275f, 0.62f, 0.29f)
}
