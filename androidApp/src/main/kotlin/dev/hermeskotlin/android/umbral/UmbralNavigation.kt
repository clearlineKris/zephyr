package dev.hermeskotlin.android.umbral

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

internal enum class Destination(val label: String) {
    Launch("Launch"), House("House"), SwitchBoard("ON90 Switch Board"), Inbox("Inbox"), Calendar("Calendar"),
    Chats("Chats"), Agents("Agents"), Settings("Settings")
}

/** Only stable destination/record IDs are saved; no screen object is serialized. */
internal class UmbralNavigation(private val saved: SavedStateHandle) : ViewModel() {
    val destination = saved.getStateFlow("destination", Destination.Launch.name)
    val realm = saved.getStateFlow<String?>("realm", null)
    val subsection = saved.getStateFlow<String?>("subsection", null)
    val record = saved.getStateFlow<String?>("record", null)
    val capsule = saved.getStateFlow<String?>("capsule", null)
    val stage = saved.getStateFlow("stage", "Seed")
    val selectedDay = saved.getStateFlow("day", LocalDate.now().toString())
    private val _drawer = MutableStateFlow(false)
    val drawer = _drawer.asStateFlow()
    fun openDrawer() { _drawer.value = true }
    fun closeDrawer() { _drawer.value = false }
    fun navigate(target: Destination) {
        saved["destination"] = target.name; saved["record"] = null; saved["subsection"] = null; saved["realm"] = null
        closeDrawer()
    }
    fun openRealm(code: String, section: String? = null) {
        saved["destination"] = Destination.House.name; saved["realm"] = HouseRegistry.owner(code); saved["subsection"] = section
    }
    fun openRecord(id: String) { saved["record"] = id }
    fun showCapsule(code: String?) { saved["capsule"] = code }
    fun selectStage(stage: String) { require(stage in on90Stages); saved["stage"] = stage }
    fun about() { navigate(Destination.Settings); saved["subsection"] = "about" }
    fun selectDay(day: String) { LocalDate.parse(day); saved["day"] = day }
    fun back() {
        when {
            _drawer.value -> closeDrawer()
            record.value != null -> saved["record"] = null
            subsection.value != null -> saved["subsection"] = null
            realm.value != null -> saved["realm"] = null
            else -> navigate(Destination.Launch)
        }
    }
}
