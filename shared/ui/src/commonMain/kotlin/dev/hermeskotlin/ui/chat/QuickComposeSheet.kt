package dev.hermeskotlin.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Send
import com.composables.icons.lucide.Zap
import com.composeunstyled.Text
import com.composeunstyled.theme.Theme
import dev.hermeskotlin.core.settings.AppSettings
import dev.hermeskotlin.core.settings.QuickCapture
import dev.hermeskotlin.designsystem.accent
import dev.hermeskotlin.designsystem.accentSoft
import dev.hermeskotlin.designsystem.accentText
import dev.hermeskotlin.designsystem.bodySmall
import dev.hermeskotlin.designsystem.caption
import dev.hermeskotlin.designsystem.colors
import dev.hermeskotlin.designsystem.components.BottomSheet
import dev.hermeskotlin.designsystem.components.Button
import dev.hermeskotlin.designsystem.components.ButtonSize
import dev.hermeskotlin.designsystem.components.ButtonVariant
import dev.hermeskotlin.designsystem.components.Chip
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
import io.ktor.util.date.getTimeMillis

private val STRL_REALMS = listOf("TVK", "68L", "P95", "KMX")

/**
 * Liminal Quick Compose Sheet (ported from Starsteel Command Center):
 * Minimal, bold capture for tagging a thought by STRL Realm or dispatching straight to Hermes.
 */
@Composable
internal fun QuickComposeSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onDispatchToChat: (String) -> Unit,
    onSettings: ((AppSettings) -> AppSettings) -> Unit = settingsUpdater(),
) {
    val input = rememberTextFieldState()
    var realm by remember { mutableStateOf("TVK") }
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
                    "Quick Compose",
                    style = Theme[typography][title],
                    color = Theme[colors][text],
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "LIMINAL · STRL",
                    style = Theme[typography][caption].copy(letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold),
                    color = Theme[colors][accentText],
                )
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                STRL_REALMS.forEach { tag ->
                    Chip(selected = realm == tag, onClick = { realm = tag }) {
                        Text(tag, style = Theme[typography][caption].copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            TextField(
                state = input,
                placeholder = "Capture a directive, note, or prompt for [$realm]…",
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    text = "Save to Inbox",
                    onClick = {
                        val raw = input.text.toString().trim()
                        if (raw.isNotEmpty()) {
                            val now = getTimeMillis()
                            val item = QuickCapture(id = "qc-$now", text = raw, realm = realm, createdAtMillis = now)
                            onSettings { s -> s.copy(quickCaptures = (listOf(item) + s.quickCaptures).take(30)) }
                            input.clearText()
                        }
                    },
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Small,
                    leadingIcon = Lucide.Zap,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    text = "Send to Hermes",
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

            if (captures.isNotEmpty()) {
                Text(
                    "RECENT CAPTURES",
                    style = Theme[typography][caption].copy(letterSpacing = 1.0.sp),
                    color = Theme[colors][textTertiary],
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    captures.take(4).forEach { cap ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(Theme[radii][radiusSmall])
                                .background(Theme[colors][surface2])
                                .border(1.dp, Theme[colors][stroke], Theme[radii][radiusSmall])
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
                        }
                    }
                }
            }
        }
    }
}
