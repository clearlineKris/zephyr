package dev.hermeskotlin.android.umbral

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermeskotlin.ui.LocalAppSettings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

internal enum class Destination(val label: String) { Launch("Launch"), House("House"), Chats("Chats"), Calendar("Calendar"), Notes("Notes") }
private data class Realm(val code: String, val title: String, val detail: String, val color: Color)
private val realms = listOf(
    Realm("TVK", "Personal", "Your personal umbrella", Color(0xFF33B9EB)),
    Realm("68L", "Consulting", "RMX · CLD · PUB · LAB", Color(0xFFB794FF)),
    Realm("P95", "Creative", "Formats, stories, and worlds", Color(0xFFFF9866)),
    Realm("67V", "Media & production", "Make the work visible", Color(0xFFFF68AB)),
    Realm("WTHK", "Withak Stack", "Tools, systems, and builds · TVK", Color(0xFF6ED9B0)),
    Realm("KMX", "Krismaxxing", "Life, care, and momentum · TVK", Color(0xFFE8D56F)),
)
private val stages = listOf("Core", "Move", "Form", "Go", "Seed")
private val ink = Color(0xFF0D0F14)
private val panel = Color(0xFF191D27)
private val blue = Color(0xFF8EA9FF)
private val muted = Color(0xFFB5BED1)

/** The House owns its navigation; capture and the Hermes sidebar cannot replace it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StarsteelShell(
    store: StarsteelStore,
    destination: Destination,
    onDestination: (Destination) -> Unit,
    onHermesSetup: () -> Unit,
    onAppSettings: () -> Unit,
    onSendToHermes: (String) -> Unit,
    chat: @Composable () -> Unit,
) {
    val entries by store.entries.collectAsState()
    val captures = LocalAppSettings.current.quickCaptures
    val scope = rememberCoroutineScope()
    var importError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(captures) {
        runCatching { store.importCaptures(captures) }.onFailure { importError = "Older notes could not be loaded. They remain in app settings." }
    }
    var selectedRealm by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDay by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var stage by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var captureOpen by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var captureRealm by rememberSaveable { mutableStateOf("TVK") }
    var captureStage by rememberSaveable { mutableStateOf("Seed") }
    var task by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val pages = rememberSaveableStateHolder()
    BackHandler(enabled = destination != Destination.Launch || selectedRealm != null) {
        if (selectedRealm != null) selectedRealm = null else onDestination(Destination.Launch)
    }
    val scheme = darkColorScheme(primary = blue, onPrimary = ink, background = ink, surface = panel,
        onSurface = Color(0xFFF4F5FA), onBackground = Color(0xFFF4F5FA), secondary = Color(0xFFFFAD78))
    MaterialTheme(colorScheme = scheme) {
        Surface(color = ink, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Star(Modifier.size(28.dp).clickable { onDestination(Destination.Launch) })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("UMBRAL", fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 3.sp)
                        Text(destination.label + " · Starsteel House", color = muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { captureOpen = true }) { Text("Capture") }
                }
                HorizontalDivider(color = panel)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    pages.SaveableStateProvider(destination.name) {
                    when (destination) {
                        Destination.Chats -> chat()
                        Destination.House -> Page {
                            if (selectedRealm == null) {
                                Heading("The House", "Choose a realm. Your work stays connected.")
                                realms.forEach { realm ->
                                    Card(onClick = { selectedRealm = realm.code }, colors = CardDefaults.cardColors(containerColor = panel)) {
                                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(60.dp).clip(RoundedCornerShape(15.dp)).background(realm.color), contentAlignment = Alignment.Center) {
                                                Text(realm.code, color = ink, fontWeight = FontWeight.Black, fontSize = if (realm.code.length > 3) 14.sp else 18.sp)
                                            }
                                            Column(Modifier.padding(start = 14.dp)) {
                                                Text(realm.title, fontWeight = FontWeight.Bold)
                                                Text(realm.detail, color = muted, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            } else {
                                val realm = realms.first { it.code == selectedRealm }
                                TextButton(onClick = { selectedRealm = null }) { Text("All realms") }
                                Heading(realm.title, realm.detail)
                                Button(onClick = { captureRealm = realm.code; captureOpen = true }) { Text("Capture for ${realm.code}") }
                                EntryList(entries.filter { it.realm == realm.code }, store, onSendToHermes)
                            }
                        }
                        Destination.Calendar -> Page {
                            Heading("Calendar", "Your notes and tasks, by day.")
                            val day = LocalDate.parse(selectedDay)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { selectedDay = day.minusWeeks(1).toString() }) { Text("Earlier") }
                                Text(day.format(DateTimeFormatter.ofPattern("MMM d, yyyy")), fontWeight = FontWeight.Bold)
                                TextButton(onClick = { selectedDay = day.plusWeeks(1).toString() }) { Text("Later") }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                (-3L..3L).forEach { offset ->
                                    val date = day.plusDays(offset)
                                    FilterChip(selected = date == day, onClick = { selectedDay = date.toString() },
                                        label = { Text(date.format(DateTimeFormatter.ofPattern("EEE d"))) })
                                }
                            }
                            TextButton(onClick = { selectedDay = LocalDate.now().toString() }) { Text("Today") }
                            Button(onClick = { captureOpen = true }) { Text("Add for this day") }
                            EntryList(entries.filter { it.day == selectedDay }, store, onSendToHermes)
                        }
                        Destination.Notes -> Page {
                            Heading("Notes & tasks", "Every capture. Kept until you choose what comes next.")
                            OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search notes") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            EntryList(entries.filter { search.isBlank() || it.text.contains(search, true) || it.realm.contains(search, true) }, store, onSendToHermes)
                        }
                        Destination.Launch -> Page {
                            Heading("Your House, in motion.", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d")))
                            Card(colors = CardDefaults.cardColors(containerColor = panel)) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("A place to put the next thing.", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                    Text("Capture a thought, name its realm, then choose where it goes.", color = muted)
                                    Button(onClick = { captureOpen = true }) { Text("New capture") }
                                }
                            }
                            Text("ON90 · Switch Board", fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                stages.forEach { label -> FilterChip(selected = stage == label, onClick = { stage = label.takeUnless { stage == it } }, label = { Text(label) }) }
                            }
                            Text(if (stage == null) "Today" else "$stage · Today", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            EntryList(entries.filter { it.day == LocalDate.now().toString() && (stage == null || it.stage == stage) }, store, onSendToHermes)
                            HorizontalDivider(color = panel)
                            Text("Hermes", fontWeight = FontWeight.Bold)
                            Text("Connect your gateway for chats, models, and bots.", color = muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onDestination(Destination.Chats); onHermesSetup() }) { Text("Connections") }
                                TextButton(onClick = { onDestination(Destination.Chats); onAppSettings() }) { Text("Chat settings") }
                            }
                            importError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                    }
                }
                HorizontalDivider(color = panel)
                Row(Modifier.fillMaxWidth().background(panel).padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Destination.entries.forEach { target ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
                            selectedRealm = null
                            onDestination(target)
                        }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(if (target == destination) blue else Color.Transparent))
                            Spacer(Modifier.height(5.dp))
                            Text(target.label, color = if (target == destination) blue else muted, fontSize = 11.sp,
                                fontWeight = if (target == destination) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
        if (captureOpen) ModalBottomSheet(
            onDismissRequest = { if (!saving) captureOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Capture", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Note or directive") }, minLines = 2, maxLines = 6)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !task, onClick = { task = false }, label = { Text("Note") })
                    FilterChip(selected = task, onClick = { task = true }, label = { Text("Task") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    realms.forEach { realm -> FilterChip(selected = captureRealm == realm.code,
                        onClick = { captureRealm = realm.code }, label = { Text(realm.code) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    stages.forEach { label -> FilterChip(selected = captureStage == label, onClick = { captureStage = label }, label = { Text(label) }) }
                }
                val day = if (destination == Destination.Calendar) selectedDay else LocalDate.now().toString()
                Text("For $day", color = muted, fontSize = 12.sp)
                saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(enabled = draft.isNotBlank() && !saving, onClick = {
                    saving = true
                    saveError = null
                    scope.launch {
                        try {
                            store.add(draft, captureRealm, captureStage, day, task)
                            draft = ""
                            captureOpen = false
                        } catch (_: Exception) { saveError = "Could not save. Your draft is still here." }
                        finally { saving = false }
                    }
                }) { Text(if (saving) "Saving…" else "Save capture") }
            }
        }
    }
}

@Composable
private fun Page(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
private fun Heading(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Text(detail, color = muted, fontSize = 13.sp)
    }
}

@Composable
private fun EntryList(entries: List<HouseEntry>, store: StarsteelStore, send: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    if (entries.isEmpty()) Text("No captures here yet.", color = muted)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    entries.forEach { entry -> key(entry.id) {
        Card(colors = CardDefaults.cardColors(containerColor = panel)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.task) Checkbox(checked = entry.done, onCheckedChange = { done ->
                        scope.launch {
                            runCatching { store.setDone(entry.id, done) }.onFailure { error = "Could not update this task." }
                        }
                    })
                    Text(entry.text, modifier = Modifier.weight(1f), textDecoration = if (entry.done) TextDecoration.LineThrough else null)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${entry.realm} · ${entry.stage} · ${entry.day}", color = muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { send("[${entry.realm}] ${entry.text}") }) { Text("To Hermes", fontSize = 11.sp) }
                }
            }
        }
    } }
}

@Composable
private fun Star(modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = "Starsteel Home" }) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * .5f, 0f); lineTo(w * .63f, h * .37f); lineTo(w, h * .5f); lineTo(w * .63f, h * .63f)
            lineTo(w * .5f, h); lineTo(w * .37f, h * .63f); lineTo(0f, h * .5f); lineTo(w * .37f, h * .37f); close()
        }
        drawPath(path, Color(0xFFE3E7F2))
    }
}
