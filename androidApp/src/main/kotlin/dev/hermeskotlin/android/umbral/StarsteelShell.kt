package dev.hermeskotlin.android.umbral

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.hermeskotlin.android.BuildConfig
import dev.hermeskotlin.core.gateway.SavedGateway
import dev.hermeskotlin.ui.LocalAppSettings
import dev.hermeskotlin.ui.LocalAppDrawer
import dev.hermeskotlin.ui.LocalShortcuts
import dev.hermeskotlin.ui.Shortcut
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val HouseInk = Color(0xFF09090C)
internal val HousePanel = Color(0xFF17171D)
internal val HouseViolet = Color(0xFFB58BE9)
internal val HouseMuted = Color(0xFFB7B1C4)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StarsteelShell(
    store: StarsteelStore, navigation: UmbralNavigation,
    onHermesSetup: () -> Unit, onAppSettings: () -> Unit,
    onOpenGateway: (SavedGateway, String?) -> Unit, onManageBots: () -> Unit,
    onSendToHermes: (String) -> Unit, chat: @Composable () -> Unit,
) {
    val entries by store.entries.collectAsState()
    val destinationName by navigation.destination.collectAsState()
    val destination = Destination.valueOf(destinationName)
    val realmCode by navigation.realm.collectAsState()
    val subsection by navigation.subsection.collectAsState()
    val recordId by navigation.record.collectAsState()
    val capsuleId by navigation.capsule.collectAsState()
    val selectedDay by navigation.selectedDay.collectAsState()
    val selectedStage by navigation.stage.collectAsState()
    val drawerRequested by navigation.drawer.collectAsState()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val pages = rememberSaveableStateHolder()
    val shortcuts = LocalShortcuts.current
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    val focus = remember { HouseRegistry.realms.associate { it.code to FocusRequester() } }
    val captures = LocalAppSettings.current.quickCaptures
    LaunchedEffect(captures) { runCatching { store.importCaptures(captures) }.onFailure { problem = "Older captures remain in settings; import could not finish." } }
    LaunchedEffect(Unit) { while (true) { delay(30_000); today = LocalDate.now() } }
    LaunchedEffect(drawerRequested) { if (drawerRequested) drawer.open() else drawer.close() }
    LaunchedEffect(drawer.currentValue) { if (drawer.currentValue == DrawerValue.Closed) navigation.closeDrawer() }
    BackHandler(enabled = drawerRequested || recordId != null || subsection != null || realmCode != null || destination != Destination.Launch || searchOpen) {
        if (searchOpen) { searchOpen = false; search = "" } else navigation.back()
    }
    fun go(target: Destination) { search = ""; searchOpen = false; navigation.navigate(target) }
    fun dismissCapsule(restore: Boolean) {
        val was = capsuleId
        navigation.showCapsule(null)
        if (restore && was != null) scope.launch { withFrameNanos { }; runCatching { focus[was]?.requestFocus() } }
    }
    val colors = darkColorScheme(primary = HouseViolet, onPrimary = HouseInk, background = HouseInk, surface = HousePanel,
        onSurface = Color(0xFFF4EFF9), onBackground = Color(0xFFF4EFF9), secondary = Color(0xFFE5C56F))
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalAppDrawer provides { navigation.openDrawer() }) {
            ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = drawerRequested, drawerContent = {
                ModalDrawerSheet(drawerContainerColor = HousePanel, modifier = Modifier.widthIn(max = 320.dp)) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UmbralOrbit(); Text("Umbral", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        }
                        Destination.entries.forEach { target ->
                            NavigationDrawerItem(selected = target == destination, onClick = { go(target) }, label = { Text(target.label) },
                                icon = { if (target == Destination.SwitchBoard) On90Icon("Core") else if (target == Destination.House) StarsteelTile() else Text(when(target) {
                                    Destination.Launch -> "L"; Destination.Inbox -> "I"; Destination.Calendar -> "C"; Destination.Chats -> "C"; Destination.Agents -> "A"; else -> "S"
                                }, color = HouseViolet) },
                                badge = if (target == Destination.Inbox) ({ Text(entries.count { it.inbox }.toString()) }) else null)
                        }
                    }
                }
            }) {
                Surface(color = HouseInk, modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = navigation::openDrawer, modifier = Modifier.semantics { contentDescription = "Open navigation drawer" }) { Text("☰", fontSize = 23.sp) }
                            UmbralOrbit(size = 22.dp)
                            Text(if (destination == Destination.Launch) "Starsteel Launch" else destination.label,
                                fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 9.dp))
                            TextButton(onClick = {
                                if (destination != Destination.Chats || !shortcuts.fire(Shortcut.SearchChats)) searchOpen = !searchOpen
                            }) { Text("Search", fontSize = 12.sp) }
                        }
                        HorizontalDivider(color = HousePanel)
                        if (searchOpen) OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search Umbral") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            pages.SaveableStateProvider(destination.name) {
                                val record = recordId?.let { id -> entries.firstOrNull { it.id == id } }
                                when {
                                    recordId != null && record == null -> HousePage { Text("This record is unavailable."); TextButton(onClick = navigation::back) { Text("Back") } }
                                    record != null -> key(record.id) { RecordEditor(record, store, onBack = navigation::back, send = onSendToHermes) }
                                    search.isNotBlank() && destination != Destination.Agents -> HousePage {
                                        HouseHeading("Search", "Matching local records")
                                        RecordRows(entries.filter { it.text.contains(search, true) || it.realm.contains(search, true) || it.subsection?.contains(search, true) == true }, navigation::openRecord)
                                    }
                                    destination == Destination.Chats -> chat()
                                    destination == Destination.Agents -> AgentOracle(store, search, onOpenGateway, onManageBots)
                                    destination == Destination.Settings -> SettingsPage(subsection == "about", onAbout = navigation::about,
                                        onBack = navigation::back, onConnections = { go(Destination.Chats); onHermesSetup() },
                                        onSettings = { go(Destination.Chats); onAppSettings() }, onAgents = { go(Destination.Agents) })
                                    destination == Destination.Launch -> HousePage {
                                        Text("Today", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                        WeekCalendar(selectedDay, entries, navigation::selectDay)
                                        QuickEntry(store, selectedDay)
                                        HouseHeading("Agenda", LocalDate.parse(selectedDay).format(DateTimeFormatter.ofPattern("EEEE, MMMM d")))
                                        RecordRows(entries.filter { it.day == selectedDay }, navigation::openRecord)
                                        HouseHeading("Pinned", "Your shortcuts, in your order")
                                        val pins = entries.filter { it.pinOrder != null }.sortedBy { it.pinOrder }
                                        if (pins.isEmpty()) Text("Pin a record from its detail page.", color = HouseMuted)
                                        pins.forEach { pin ->
                                            RecordCard(pin, { navigation.openRecord(pin.id) }) {
                                                TextButton(onClick = { scope.launch { store.movePin(pin.id, -1) } }) { Text("Up") }
                                                TextButton(onClick = { scope.launch { store.movePin(pin.id, 1) } }) { Text("Down") }
                                            }
                                        }
                                        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                    }
                                    destination == Destination.Calendar -> HousePage {
                                        HouseHeading("Calendar", "Xanadu and House remain independent.")
                                        WeekCalendar(selectedDay, entries, navigation::selectDay)
                                        TextButton(onClick = { navigation.selectDay(today.toString()) }) { Text("Today") }
                                        HouseHeading("Agenda", selectedDay)
                                        RecordRows(entries.filter { it.day == selectedDay }, navigation::openRecord)
                                    }
                                    destination == Destination.Inbox -> HousePage {
                                        HouseHeading("Inbox", "Capture first. Route it when you are ready.")
                                        RecordRows(entries.filter { it.inbox }, navigation::openRecord)
                                    }
                                    destination == Destination.SwitchBoard -> HousePage {
                                        HouseHeading("ON90 Switch Board", "Browse the same House records through a different lens.")
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            on90Stages.forEach { stage -> FilterChip(selected = stage == selectedStage, onClick = { navigation.selectStage(stage) },
                                                label = { Text(stage) }, leadingIcon = { On90Icon(stage, size = 19.dp) }) }
                                        }
                                        RecordRows(entries.filter { it.stage == selectedStage }, navigation::openRecord)
                                    }
                                    destination == Destination.House -> HousePage {
                                        if (realmCode == null) {
                                            HouseHeading("House", "One House. Four realms. Eighteen subrealms.")
                                            HouseRegistry.realms.forEach { realm ->
                                                Card(onClick = { navigation.showCapsule(realm.code) }, colors = CardDefaults.cardColors(containerColor = HousePanel),
                                                    modifier = Modifier.focusRequester(focus.getValue(realm.code)).focusable()) {
                                                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        RealmBadge(realm.code, size = 56.dp)
                                                        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Text(realm.name, fontWeight = FontWeight.Bold)
                                                            Text(realm.purpose, fontSize = 12.sp, color = HouseMuted)
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            TextButton(onClick = navigation::back) { Text(if (subsection == null) "All realms" else "Realm overview") }
                                            val realm = HouseRegistry.realm(realmCode)
                                            val section = HouseRegistry.sections.firstOrNull { it.code == subsection }
                                            HouseHeading(section?.name ?: realm?.name ?: realmCode.orEmpty(), section?.purpose ?: realm?.purpose.orEmpty())
                                            if (section?.code == "RMX") RealmBadge("RMX", size = 42.dp)
                                            HouseRegistry.children(realmCode.orEmpty(), subsection).forEach { child ->
                                                Card(onClick = { navigation.openRealm(realmCode.orEmpty(), child.code) }, colors = CardDefaults.cardColors(containerColor = HousePanel)) {
                                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text("${child.code} · ${child.name}", fontWeight = FontWeight.Bold)
                                                        Text(child.purpose, color = HouseMuted, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                            RecordRows(entries.filter { it.realm == realmCode && (subsection == null || it.subsection == subsection) }, navigation::openRecord)
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = HousePanel)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            listOf(Destination.Launch, Destination.Agents, Destination.Chats).forEach { target ->
                                TextButton(onClick = { go(target) }) { Text(target.label, color = if (destination == target) HouseViolet else HouseMuted) }
                            }
                        }
                    }
                }
            }
        }
        capsuleId?.let { code -> HouseRegistry.realm(code)?.let { realm ->
            Dialog(onDismissRequest = { dismissCapsule(true) }) {
                Surface(shape = RoundedCornerShape(24.dp), color = HousePanel) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(Brush.verticalGradient(listOf(realm.color.copy(alpha = .9f), realm.color.copy(alpha = .24f)))).padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(realm.code, color = if (realm.code == "68L") HouseInk else Color(0xFFFFE7AB), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                        }
                        Text(realm.name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text(realm.purpose, color = HouseMuted)
                        if (realm.code == "STRL") {
                            TextButton(onClick = { dismissCapsule(false); go(Destination.Launch) }) { Text("Starsteel Launch · Calendar, capture, and agenda") }
                            TextButton(onClick = { dismissCapsule(false); go(Destination.SwitchBoard) }) { Text("ON90 Switch Board · Browse by lens") }
                        } else HouseRegistry.children(realm.owner).forEach { child ->
                            TextButton(onClick = { dismissCapsule(false); navigation.openRealm(realm.owner, child.code) }) {
                                Column(Modifier.fillMaxWidth()) { Text("${child.code} · ${child.name}"); Text(child.purpose, color = HouseMuted, fontSize = 11.sp) }
                            }
                        }
                        Button(onClick = { dismissCapsule(false); navigation.openRealm(realm.owner) }, modifier = Modifier.fillMaxWidth()) { Text("Open ${realm.code}") }
                        TextButton(onClick = { dismissCapsule(true) }, modifier = Modifier.align(Alignment.End)) { Text("Close") }
                    }
                }
            }
        } }
    }
}

@Composable
internal fun HousePage(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(15.dp), content = content)
}
@Composable
internal fun HouseHeading(title: String, detail: String = "") {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 25.sp)
        if (detail.isNotBlank()) Text(detail, color = HouseMuted, fontSize = 12.sp)
    }
}
@Composable
internal fun RealmBadge(code: String, size: androidx.compose.ui.unit.Dp = 24.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .19f)).background(HouseRegistry.color(code)).semantics { contentDescription = "House $code" }, contentAlignment = Alignment.Center) {
        Text(code, color = if (code == "68L" || code == "WTHK" || code == "RMX") HouseInk else Color.White,
            fontSize = if (size < 30.dp) 7.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun WeekCalendar(selected: String, entries: List<HouseEntry>, select: (String) -> Unit) {
    val day = LocalDate.parse(selected)
    val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
    Card(colors = CardDefaults.cardColors(containerColor = HousePanel)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(day.format(DateTimeFormatter.ofPattern("MMMM yyyy")), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { select(day.minusWeeks(1).toString()) }) { Text("‹", fontSize = 22.sp, modifier = Modifier.semantics { contentDescription = "Previous week" }) }
                TextButton(onClick = { select(day.plusWeeks(1).toString()) }) { Text("›", fontSize = 22.sp, modifier = Modifier.semantics { contentDescription = "Next week" }) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Column(Modifier.width(43.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StarsteelTile(size = 25.dp)
                    Text("Xanadu", color = HouseMuted, fontSize = 9.sp)
                    Text("House", color = HouseMuted, fontSize = 9.sp)
                }
                repeat(7) { offset ->
                    val date = monday.plusDays(offset.toLong())
                    val records = entries.filter { it.day == date.toString() }
                    val categories = Xanadu.entries.filter { c -> records.any { it.category == c.name } }
                    val owners = HouseRegistry.realms.filter { it.code == it.owner && records.any { e -> e.realm == it.code } }
                    val label = "${date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))}; Xanadu ${categories.joinToString { it.label }.ifEmpty { "unclassified" }}; House ${owners.joinToString { it.code }.ifEmpty { "unassigned" }}; ${records.size} records"
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (date == day) Color(0xFF362348) else Color.Transparent)
                        .clickable { select(date.toString()) }.semantics(mergeDescendants = true) { contentDescription = label }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(date.format(DateTimeFormatter.ofPattern("EEE")), fontSize = 8.sp)
                        Text(date.dayOfMonth.toString(), fontSize = 12.sp)
                        Row(Modifier.height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            categories.take(2).forEach { c -> Box(Modifier.size(5.dp).clip(CircleShape).background(c.color)) }
                            if (categories.size > 2) Text("+${categories.size - 2}", fontSize = 7.sp)
                        }
                        Column(Modifier.heightIn(min = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            owners.take(1).forEach { RealmBadge(it.code, size = 21.dp) }
                            if (owners.size > 1) Text("+${owners.size - 1}", fontSize = 8.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickEntry(store: StarsteelStore, selectedDay: String) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(store.draft("quick-entry")) }
    val options = remember { runCatching { org.json.JSONObject(store.draft("quick-entry-options")) }.getOrNull() }
    var expanded by rememberSaveable { mutableStateOf(options?.optBoolean("expanded") ?: false) }
    var realm by rememberSaveable { mutableStateOf(options?.optString("realm").orEmpty()) }
    var subsection by rememberSaveable { mutableStateOf(options?.optString("subsection")?.takeIf { it.isNotBlank() }) }
    var category by rememberSaveable { mutableStateOf(options?.optString("category")?.takeIf { it.isNotBlank() }) }
    var stage by rememberSaveable { mutableStateOf(options?.optString("stage")?.takeIf { it in on90Stages } ?: "Seed") }
    var day by rememberSaveable { mutableStateOf(options?.optString("day")?.takeIf { it.isNotBlank() } ?: selectedDay) }
    var lastSelectedDay by rememberSaveable { mutableStateOf(selectedDay) }
    LaunchedEffect(selectedDay) { if (selectedDay != lastSelectedDay) { day = selectedDay; lastSelectedDay = selectedDay } }
    var task by rememberSaveable { mutableStateOf(options?.optBoolean("task") ?: false) }
    SideEffect {
        runCatching { store.saveDraft("quick-entry-options", org.json.JSONObject().apply {
            put("expanded", expanded); put("realm", realm); put("subsection", subsection.orEmpty()); put("category", category.orEmpty())
            put("stage", stage); put("day", day); put("task", task)
        }.toString()) }
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Card(colors = CardDefaults.cardColors(containerColor = HousePanel)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick Entry", fontWeight = FontWeight.Bold)
            OutlinedTextField(value = text, onValueChange = {
                text = it
                runCatching { store.saveDraft("quick-entry", it) }.onFailure { error = "The draft is on screen, but could not be stored yet." }
            }, label = { Text("Capture something…") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 5)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.weight(1f)) { Text(if (expanded) "Less" else "Route & date") }
                Button(enabled = text.isNotBlank() && !saving, onClick = {
                    val captured = text
                    saving = true; error = null
                    scope.launch {
                        try {
                            store.add(captured, realm, stage, day, task, category, subsection, inbox = realm.isBlank())
                            text = ""; store.saveDraft("quick-entry", "")
                        } catch (_: Exception) { error = "Could not save. Your draft is still here. Check the date and try again." }
                        finally { saving = false }
                    }
                }) { Text(if (saving) "Saving…" else if (realm.isBlank()) "Save to Inbox" else "Save entry") }
            }
            if (expanded) {
                Text("House ownership", color = HouseMuted, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FilterChip(selected = realm.isBlank(), onClick = { realm = ""; subsection = null }, label = { Text("Unassigned") })
                    HouseRegistry.realms.filter { it.code == it.owner }.forEach { r -> FilterChip(selected = realm == r.code,
                        onClick = { realm = r.code; subsection = null }, label = { Text(r.code) }) }
                }
                if (realm.isNotBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HouseRegistry.children(realm).forEach { section -> FilterChip(selected = subsection == section.code,
                        onClick = { subsection = section.code.takeUnless { subsection == it } }, label = { Text(section.code) }) }
                }
                Text("Xanadu category · optional", color = HouseMuted, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Xanadu.entries.forEach { c -> FilterChip(selected = category == c.name, onClick = { category = c.name.takeUnless { category == it } },
                        label = { Text(c.label) }, leadingIcon = { Box(Modifier.size(7.dp).clip(CircleShape).background(c.color)) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    on90Stages.forEach { s -> FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s) }, leadingIcon = { On90Icon(s, size = 16.dp) }) }
                }
                OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Date · YYYY-MM-DD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = task, onCheckedChange = { task = it }); Text("Task") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun RecordRows(records: List<HouseEntry>, open: (String) -> Unit) {
    if (records.isEmpty()) Text("Nothing here yet.", color = HouseMuted)
    records.forEach { record -> key(record.id) { RecordCard(record, { open(record.id) }) } }
}
@Composable
private fun RecordCard(record: HouseEntry, open: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Card(onClick = open, colors = CardDefaults.cardColors(containerColor = HousePanel)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(record.text, maxLines = 3, overflow = TextOverflow.Ellipsis, textDecoration = if (record.done) TextDecoration.LineThrough else null)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                record.category?.let { c -> Xanadu.entries.firstOrNull { it.name == c }?.let { Box(Modifier.size(7.dp).clip(CircleShape).background(it.color)) } }
                if (record.realm.isNotBlank()) RealmBadge(record.realm)
                Text(listOfNotNull(record.subsection, record.stage, record.day).joinToString(" · "), fontSize = 10.sp, color = HouseMuted, modifier = Modifier.weight(1f))
                actions()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordEditor(record: HouseEntry, store: StarsteelStore, onBack: () -> Unit, send: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(record.text) }
    var realm by rememberSaveable { mutableStateOf(record.realm) }
    var section by rememberSaveable { mutableStateOf(record.subsection) }
    var category by rememberSaveable { mutableStateOf(record.category) }
    var stage by rememberSaveable { mutableStateOf(record.stage) }
    var day by rememberSaveable { mutableStateOf(record.day) }
    var task by rememberSaveable { mutableStateOf(record.task) }
    var done by rememberSaveable { mutableStateOf(record.done) }
    var inbox by rememberSaveable { mutableStateOf(record.inbox) }
    var error by remember { mutableStateOf<String?>(null) }
    HousePage {
        TextButton(onClick = onBack) { Text("Back to records") }
        HouseHeading("Record", "Edit the entry, date, and route.")
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Entry") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(selected = realm.isBlank(), onClick = { realm = ""; section = null }, label = { Text("Unassigned") })
            HouseRegistry.realms.filter { it.code == it.owner }.forEach { r -> FilterChip(selected = realm == r.code,
                onClick = { realm = r.code; section = null }, label = { Text(r.code) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HouseRegistry.sections.filter { it.realm == realm }.forEach { s -> FilterChip(selected = section == s.code,
                onClick = { section = s.code.takeUnless { section == it } }, label = { Text(s.code) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Xanadu.entries.forEach { c -> FilterChip(selected = category == c.name, onClick = { category = c.name.takeUnless { category == it } }, label = { Text(c.label) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            on90Stages.forEach { s -> FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s) }, leadingIcon = { On90Icon(s, size = 16.dp) }) }
        }
        OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Date · YYYY-MM-DD") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inbox, onCheckedChange = { inbox = it }); Text("Keep in Inbox") }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = task, onCheckedChange = { task = it }); Text("Task"); Checkbox(checked = done, onCheckedChange = { done = it }); Text("Done") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { scope.launch {
            try { store.update(record.copy(text = text, realm = realm, subsection = section, category = category, stage = stage, day = day, task = task, done = done, inbox = inbox)); onBack() }
            catch (_: Exception) { error = "Could not save. Check the date and keep your draft here." }
        } }, enabled = text.isNotBlank()) { Text("Save record") }
        TextButton(onClick = { scope.launch { store.pin(record.id, record.pinOrder == null) } }) { Text(if (record.pinOrder == null) "Pin record" else "Unpin record") }
        TextButton(onClick = { send("[${realm.ifBlank { "Inbox" }}] $text") }) { Text("Open as Hermes draft") }
    }
}

@Composable
private fun SettingsPage(about: Boolean, onAbout: () -> Unit, onBack: () -> Unit, onConnections: () -> Unit, onSettings: () -> Unit, onAgents: () -> Unit) {
    val uri = LocalUriHandler.current
    HousePage {
        if (!about) {
            HouseHeading("Settings")
            Button(onClick = onAbout, modifier = Modifier.fillMaxWidth()) { Text("About Umbral") }
            TextButton(onClick = onConnections) { Text("Hermes connections") }
            TextButton(onClick = onSettings) { Text("Chat and provider settings") }
            TextButton(onClick = onAgents) { Text("Agent Oracle · connections and profiles") }
        } else {
            TextButton(onClick = onBack) { Text("Back to Settings") }
            UmbralOrbit(size = 60.dp)
            HouseHeading("Umbral", "A home for Starsteel work and conversations.")
            Text("Version ${BuildConfig.VERSION_NAME}", color = HouseMuted)
            listOf(
                Triple("Zephyr", "Starsteel's foundation fork of Kyllene. Session continuity, notifications, authorization checks, and diagnostics carry into Umbral.", "https://github.com/clearlineKris/zephyr"),
                Triple("Kyllene", "Giton22 and contributors · MIT. Hermes Agent client and the source reference for the bot picker, gateway protocol, and chat interface. Inspired by the Hermes Desktop remote-gateway flow.", "https://github.com/Giton22/kyllene"),
                Triple("Herald", "The earlier name of Kyllene, recorded in its roadmap. The retained Android host, notification, and push code document this predecessor's contribution.", "https://github.com/clearlineKris/zephyr/blob/main/docs/ROADMAP.md"),
            ).forEach { (name, description, source) ->
                Card(colors = CardDefaults.cardColors(containerColor = HousePanel)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(name, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text(description, color = HouseMuted)
                        TextButton(onClick = { uri.openUri(source) }) { Text("Source and credits") }
                    }
                }
            }
            Text("Upstream MIT license · Copyright © 2026 Giton22", fontSize = 12.sp, color = HouseMuted)
            TextButton(onClick = { uri.openUri("https://github.com/clearlineKris/zephyr/blob/main/LICENSE") }) { Text("Read the MIT license") }
        }
    }
}
