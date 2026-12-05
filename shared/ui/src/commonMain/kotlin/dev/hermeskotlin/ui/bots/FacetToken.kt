package dev.hermeskotlin.ui.bots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hermeskotlin.core.bots.Bot
import dev.hermeskotlin.core.bots.FacetCut
import dev.hermeskotlin.core.bots.facetIdentity
import dev.hermeskotlin.core.bots.FacetPreferences
import dev.hermeskotlin.core.bots.facetKey

val LocalFacetPreferences = staticCompositionLocalOf<FacetPreferences?> { null }
val LocalFacetGateway = staticCompositionLocalOf { "" }

@Composable
fun FacetToken(bot: Bot, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val prefs = LocalFacetPreferences.current
    val saved = prefs?.identities?.collectAsState()?.value
    val identity = saved?.get(facetKey(LocalFacetGateway.current, bot.name)) ?: bot.facetIdentity()
    FacetToken(identity.cut, Color(0xFF000000 or identity.color.toLong()), bot.label, modifier, size)
}

@Composable
fun FacetToken(cut: FacetCut, color: Color, name: String, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Canvas(modifier.size(size).semantics { contentDescription = "$name, ${cut.name} Facet token" }) {
        val points = when (cut) {
            FacetCut.Shard -> listOf(.96f to .03f, .68f to .67f, .05f to .98f, .33f to .37f)
            FacetCut.Prism -> listOf(.22f to .29f, .77f to .14f, .97f to .67f, .60f to .91f, .06f to .80f)
            FacetCut.Kite -> listOf(.07f to .10f, .98f to .47f, .13f to .94f, .29f to .48f)
            FacetCut.Hex -> listOf(.27f to .06f, .76f to .06f, .99f to .50f, .76f to .94f, .25f to .94f, .01f to .50f)
            FacetCut.Cushion -> listOf(.21f to .04f, .79f to .04f, .97f to .23f, .97f to .77f, .79f to .96f, .21f to .96f, .03f to .77f, .03f to .23f)
            FacetCut.Octahedron -> listOf(.50f to .02f, .98f to .50f, .50f to .98f, .02f to .50f)
        }.map { Offset(it.first * this.size.width, it.second * this.size.height) }
        val outline = Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) }; close() }
        drawPath(outline, color)
        val center = Offset(this.size.width * .50f, this.size.height * .48f)
        if (size < 16.dp) {
            val simple = Path().apply { moveTo(points.first().x, points.first().y); lineTo(center.x, center.y); lineTo(points.last().x, points.last().y); close() }
            drawPath(simple, Color.White.copy(alpha = .32f))
        } else {
            points.forEachIndexed { i, point ->
                val next = points[(i + 1) % points.size]
                val plane = Path().apply { moveTo(point.x, point.y); lineTo(next.x, next.y); lineTo(center.x, center.y); close() }
                drawPath(plane, if (i < points.size / 2) Color.White.copy(alpha = .12f + .07f * i) else Color.Black.copy(alpha = .12f + .04f * (i % 3)))
            }
        }
        drawPath(outline, Color.White.copy(alpha = .22f), style = Stroke(width = .7.dp.toPx()))
    }
}
