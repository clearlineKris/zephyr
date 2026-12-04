package dev.hermeskotlin.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Send
import com.composables.icons.lucide.X
import com.composables.icons.lucide.Zap
import com.composeunstyled.Text
import com.composeunstyled.theme.Theme
import dev.hermeskotlin.core.settings.AppSettings
import dev.hermeskotlin.core.settings.QuickCapture
import dev.hermeskotlin.designsystem.accent
import dev.hermeskotlin.designsystem.accentText
import dev.hermeskotlin.designsystem.bodySmall
import dev.hermeskotlin.designsystem.caption
import dev.hermeskotlin.designsystem.colors
import dev.hermeskotlin.designsystem.components.BottomSheet
import dev.hermeskotlin.designsystem.components.Button
import dev.hermeskotlin.designsystem.components.ButtonSize
import dev.hermeskotlin.designsystem.components.ButtonVariant
import dev.hermeskotlin.designsystem.components.Chip
import dev.hermeskotlin.designsystem.components.Icon
import dev.hermeskotlin.designsystem.components.TextField
import dev.hermeskotlin.designsystem.radii
import dev.hermeskotlin.designsystem.radiusSmall
import dev.hermeskotlin.designsystem.stroke
import dev.hermeskotlin.designsystem.surface2
import dev.hermeskotlin.designsystem.text
import dev.hermeskotlin.designsystem.textSecondary
import dev.hermeskotlin.designsystem.textTertiary
import dev.hermeskotlin.designsystem.title
import dev.hermeskotlin.designsystem.typography
import dev.hermeskotlin.ui.LocalAppSettings
import kotlin.time.Clock

private val STRL_REALMS = listOf("TVK", "68L", "P95", "KMX")

/**
 * Umbral Quick Capture Sheet (Starsteel-faithful):
 * Simple text capture by default; double-clicking the capture box exposes STRL tags,
 * direct Hermes dispatch, and Today's Notes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuickComposeSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onDispatchToChat: (String) -> Unit,
    onSettings: ((AppSettings) -> AppSettings) -> Unit = settingsUpdater(),
) {
    val input = rememberTextFieldState()
    var realm by remember { mutableStateOf("TVK") }
    var expanded by remember { mutableStateOf(false) }
    val captures = LocalAppSettings.current.quickCaptures

    BottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Today's Note",
                    style = Theme[typography][title],
                    color = Theme[colors][text],
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    if (expanded) "UMBRAL · STRL" else "2× tap box for options",
                    style = Theme[typography][caption].copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.Medium),
                    color = if (expanded) Theme[colors][accentText] else Theme[colors][textTertiary],
                )
            }

            if (expanded) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    STRL_REALMS.forEach { tag ->
                        Chip(text = tag, selected = realm == tag, onClick = { realm = tag })
                    }
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Theme[radii][radiusSmall]))
                    .border(
                        width = 1.dp,
                        color = if (expanded) Theme[colors][accent] else Theme[colors][stroke],
                        shape = RoundedCornerShape(Theme[radii][radiusSmall]),
                    )
                    .combinedClickable(
                        onClick = {},
                        onDoubleClick = { expanded = !expanded },
                    )
                    .padding(4.dp),
            ) {
                TextField(
                    state = input,
                    placeholder = if (expanded) "Capture a directive or note for [$realm]…" else "Capture a note for today…",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    text = "Save to Today's Notes",
                    onClick = {
                        val raw = input.text.toString().trim()
                        if (raw.isNotEmpty()) {
                            val now = Clock.System.now().toEpochMilliseconds()
                            val item = QuickCapture(
                                id = "qc-$now",
                                text = raw,
                                realm = if (expanded) realm else "NOTE",
                                createdAtMillis = now,
                            )
                            onSettings { s -> s.copy(quickCaptures = (listOf(item) + s.quickCaptures).take(30)) }
                            input.clearText()
                            if (!expanded) onDismiss()
                        }
                    },
                    variant = if (expanded) ButtonVariant.Secondary else ButtonVariant.Primary,
                    size = ButtonSize.Small,
                    leadingIcon = Lucide.Zap,
                    modifier = Modifier.weight(1f),
                )
                if (expanded) {
                    Button(
                        text = "Cross to Hermes",
                        onClick = {
                            val raw = input.text.toString().trim()
                            if (raw.isNotEmpty()) {
                                input.clearText()
                                onDismiss()
                                onDispatchToChat("[$realm] $raw")
                            }
                        },
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Small,
                        leadingIcon = Lucide.Send,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (expanded && captures.isNotEmpty()) {
                Text(
                    "TODAY'S NOTES",
                    style = Theme[typography][caption].copy(letterSpacing = 1.0.sp),
                    color = Theme[colors][textTertiary],
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    captures.take(5).forEach { cap ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Theme[radii][radiusSmall]))
                                .background(Theme[colors][surface2])
                                .border(1.dp, Theme[colors][stroke], RoundedCornerShape(Theme[radii][radiusSmall]))
                                .clickable {
                                    onDismiss()
                                    onDispatchToChat("[${cap.realm}] ${cap.text}")
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                cap.realm,
                                style = Theme[typography][caption].copy(fontWeight = FontWeight.Bold),
                                color = Theme[colors][accentText],
                            )
                            Text(
                                cap.text,
                                style = Theme[typography][bodySmall],
                                color = Theme[colors][textSecondary],
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Lucide.X,
                                contentDescription = "Remove note",
                                tint = Theme[colors][textTertiary],
                                modifier = Modifier.clickable {
                                    onSettings { s ->
                                        s.copy(quickCaptures = s.quickCaptures.filterNot { it.id == cap.id })
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
