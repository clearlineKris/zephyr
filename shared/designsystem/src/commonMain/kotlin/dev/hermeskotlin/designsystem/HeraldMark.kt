package dev.hermeskotlin.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

val HeraldBrandBlue = Color(0xFF0053FD)

/** Historical API name retained for callers; the current app identity is Umbral's broken orbit. */
val HeraldMark: ImageVector by lazy {
    ImageVector.Builder(name = "UmbralOrbit", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 108f, viewportHeight = 108f).apply {
        addPath(addPathNodes("M0,0h108v108h-108z"), fill = SolidColor(Color(0xFF111018)))
        addPath(addPathNodes("M75.2,66.2A24.5,24.5 0,1 1,72.2,37.6"), stroke = SolidColor(Color(0xFFCEB5EF)), strokeLineWidth = 5f, strokeLineCap = StrokeCap.Round)
        addPath(addPathNodes("M75.8,46.5a3.5,3.5 0,1 0,7 0a3.5,3.5 0,1 0,-7 0"), fill = SolidColor(Color(0xFFF0E7FF)))
    }.build()
}
