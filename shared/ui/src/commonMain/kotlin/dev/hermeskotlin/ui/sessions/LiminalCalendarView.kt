package dev.hermeskotlin.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.composeunstyled.Text
import com.composeunstyled.theme.Theme
import dev.hermeskotlin.core.cron.CronJob
import dev.hermeskotlin.core.settings.AppSettings
import dev.hermeskotlin.designsystem.accent
import dev.hermeskotlin.designsystem.accentSoft
import dev.hermeskotlin.designsystem.accentText
import dev.hermeskotlin.designsystem.bodySmall
import dev.hermeskotlin.designsystem.caption
import dev.hermeskotlin.designsystem.colors
import dev.hermeskotlin.designsystem.components.Icon
import dev.hermeskotlin.designsystem.radii
import dev.hermeskotlin.designsystem.radiusMedium
import dev.hermeskotlin.designsystem.radiusSmall
import dev.hermeskotlin.designsystem.stroke
import dev.hermeskotlin.designsystem.surface
import dev.hermeskotlin.designsystem.surface2
import dev.hermeskotlin.designsystem.text
import dev.hermeskotlin.designsystem.textSecondary
import dev.hermeskotlin.designsystem.textTertiary
import dev.hermeskotlin.designsystem.typography
import dev.hermeskotlin.ui.LocalAppSettings
import dev.hermeskotlin.ui.chat.settingsUpdater

private val WEEKDAYS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

/**
 * Umbral Calendar Strip + Today's Notes (ported from Starsteel):
 * Minimal, bold 7-day cadence overview over Hermes scheduled jobs, with Today's Notes below.
 */
@Composable
internal fun LiminalCalendarStrip(
    jobs: List<CronJob>,
    onSelectJob: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSettings: ((AppSettings) -> AppSettings) -> Unit = settingsUpdater(),
) {
    var selectedDay by remember { mutableStateOf(0) }
    val activeJobs = jobs.filter { it.enabled }
    val todaysNotes = LocalAppSettings.current.quickCaptures

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Theme[radii][radiusMedium]))
            .background(Theme[colors][surface])
            .border(1.dp, Theme[colors][stroke], RoundedCornerShape(Theme[radii][radiusMedium]))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "CALENDAR · ${activeJobs.size} ACTIVE",
                style = Theme[typography][caption].copy(letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold),
                color = Theme[colors][textTertiary],
            )
            Text(
                "Umbral Cadence",
                style = Theme[typography][caption],
                color = Theme[colors][accentText],
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WEEKDAYS.forEachIndexed { idx, label ->
                val selected = selectedDay == idx
                val hasJobs = activeJobs.isNotEmpty()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Theme[radii][radiusSmall]))
                        .background(if (selected) Theme[colors][accentSoft] else Theme[colors][surface2])
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) Theme[colors][accent] else Color.Transparent,
                            shape = RoundedCornerShape(Theme[radii][radiusSmall]),
                        )
                        .clickable { selectedDay = idx }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        label,
                        style = Theme[typography][caption].copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) Theme[colors][accentText] else Theme[colors][textTertiary],
                    )
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (hasJobs) Theme[colors][accent] else Theme[colors][stroke]),
                    )
                }
            }
        }

        if (activeJobs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activeJobs.take(3).forEach { job ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Theme[radii][radiusSmall]))
                            .background(Theme[colors][surface2])
                            .clickable { onSelectJob(job.id) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            job.displayName,
                            style = Theme[typography][bodySmall].copy(fontWeight = FontWeight.Medium),
                            color = Theme[colors][text],
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            job.scheduleDisplay,
                            style = Theme[typography][caption],
                            color = Theme[colors][textTertiary],
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Today's Notes anchored right below the Calendar
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "TODAY'S NOTES · ${todaysNotes.size}",
                style = Theme[typography][caption].copy(letterSpacing = 1.0.sp, fontWeight = FontWeight.Bold),
                color = Theme[colors][textTertiary],
            )
            if (todaysNotes.isEmpty()) {
                Text(
                    "No notes captured yet — tap Umbral in the sidebar to add one.",
                    style = Theme[typography][caption],
                    color = Theme[colors][textTertiary],
                )
            } else {
                todaysNotes.take(4).forEach { note ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Theme[radii][radiusSmall]))
                            .background(Theme[colors][surface2])
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            note.realm,
                            style = Theme[typography][caption].copy(fontWeight = FontWeight.Bold),
                            color = Theme[colors][accentText],
                        )
                        Text(
                            note.text,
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
                                    s.copy(quickCaptures = s.quickCaptures.filterNot { it.id == note.id })
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
