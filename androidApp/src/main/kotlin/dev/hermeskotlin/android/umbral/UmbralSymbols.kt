package dev.hermeskotlin.android.umbral

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun UmbralOrbit(modifier: Modifier = Modifier, size: Dp = 27.dp) {
    Canvas(modifier.size(size).semantics { contentDescription = "Umbral broken orbit" }) {
        val stroke = this.size.minDimension * .085f
        drawArc(Color(0xFFB58BE9), 28f, 292f, false, topLeft = Offset(stroke, stroke), size = this.size.copy(width = this.size.width-stroke*2, height = this.size.height-stroke*2), style = Stroke(stroke))
        drawCircle(Color(0xFFE4D9F5), stroke * .85f, Offset(this.size.width * .88f, this.size.height * .37f))
    }
}

@Composable
internal fun StarsteelTile(modifier: Modifier = Modifier, size: Dp = 25.dp) {
    Box(modifier.size(size).clip(RoundedCornerShape(6.dp)).background(Color(0xFF99648E)).padding(4.dp)) {
        Canvas(Modifier.size(size).semantics { contentDescription = "Starsteel House" }) {
            val w = this.size.width; val h = this.size.height
            drawPath(Path().apply {
                moveTo(w*.5f,0f);lineTo(w*.61f,h*.39f);lineTo(w,h*.5f);lineTo(w*.61f,h*.61f)
                lineTo(w*.5f,h);lineTo(w*.39f,h*.61f);lineTo(0f,h*.5f);lineTo(w*.39f,h*.39f);close()
            },Color(0xFFFFEAC2))
        }
    }
}

/** Detached carets remain separate paths, including at drawer size. */
@Composable
internal fun On90Icon(stage: String, modifier: Modifier = Modifier, size: Dp = 24.dp, color: Color = Color(0xFFCEB5EF)) {
    Canvas(modifier.size(size).semantics { contentDescription = "ON90 $stage" }) {
        fun pt(x:Float,y:Float)=Offset(this.size.width*x,this.size.height*y)
        val stroke=this.size.minDimension*.075f
        fun line(a:Offset,b:Offset)=drawLine(color,a,b,stroke)
        fun caret(t:Offset,a:Offset,b:Offset) { line(a,t); line(t,b) }
        when(stage) {
            "Core" -> { drawCircle(color,this.size.width*.35f,style=Stroke(stroke));drawCircle(color,this.size.width*.17f,style=Stroke(stroke));drawCircle(color,this.size.width*.045f) }
            "Move" -> { line(pt(.10f,.50f),pt(.64f,.50f));caret(pt(.91f,.50f),pt(.73f,.31f),pt(.73f,.69f)) }
            "Form" -> { caret(pt(.18f,.18f),pt(.18f,.43f),pt(.43f,.18f));caret(pt(.82f,.82f),pt(.57f,.82f),pt(.82f,.57f)) }
            "Go" -> {
                listOf(pt(.33f,.33f),pt(.67f,.33f),pt(.33f,.67f),pt(.67f,.67f)).forEach{line(pt(.5f,.5f),it)}
                caret(pt(.12f,.12f),pt(.12f,.33f),pt(.33f,.12f));caret(pt(.88f,.12f),pt(.67f,.12f),pt(.88f,.33f))
                caret(pt(.12f,.88f),pt(.12f,.67f),pt(.33f,.88f));caret(pt(.88f,.88f),pt(.67f,.88f),pt(.88f,.67f))
            }
            "Seed" -> caret(pt(.68f,.50f),pt(.35f,.17f),pt(.35f,.83f))
        }
    }
}
