package dev.hermeskotlin.android.umbral

import androidx.compose.ui.graphics.Color

/** Ownership and subsection IDs preserved from Starsteel's source registry. WTHK is a TVK shortcut. */
internal data class HouseRealm(val code: String, val name: String, val purpose: String, val color: Color, val owner: String = code)
internal data class HouseSection(val code: String, val realm: String, val name: String, val purpose: String, val parent: String? = null)
internal object HouseRegistry {
    val realms = listOf(
        HouseRealm("STRL", "Starsteel House", "Unify the House while preserving distinct identities.", Color(0xFFAB79A6)),
        HouseRealm("68L", "68th Lat & Lit", "Professional expertise, consulting, and regulatory intelligence.", Color(0xFFC5E32F)),
        HouseRealm("P95", "Polaris 95", "Creative formats, storytelling, venues, and production.", Color(0xFF9B52E8)),
        HouseRealm("TVK", "Technical & Frameworks", "Systems and technology. TVK develops, maintains and integrates the technical environment supporting the House.", Color(0xFFCB3758)),
        HouseRealm("KMX", "Krismaxxing", "Personal life, identity, relationships, and heritage.", Color(0xFF3868FF)),
        HouseRealm("WTHK", "Withak Stack", "A focused route into the TVK technology realm.", Color(0xFFBAC0CB), "TVK"),
    )
    val sections = listOf(
        HouseSection("RMX", "68L", "RegMatrix", "Regulatory intelligence, structured rules, and evidence."),
        HouseSection("CLD", "68L", "Client Delivery", "Apply professional knowledge to client work."),
        HouseSection("PUB", "68L", "Publications & Visibility", "Publish research, explanations, and professional insights."),
        HouseSection("LAB", "68L", "Applied Tools & Experiments", "Develop practical consulting tools and prototypes."),
        HouseSection("FMT", "P95", "Competition Formats", "Original formats, rules, seasons, and playtests."),
        HouseSection("SCR", "P95", "Scripted Works", "Scripts, characters, story bibles, and continuity."),
        HouseSection("VNU", "P95", "Venues & Design", "Spaces, sets, lighting, and physical game apparatus."),
        HouseSection("MCH", "P95", "Mechanics & Standards", "Voting, risk, balance, and the Board Game Standard."),
        HouseSection("67V", "P95", "Media Division", "Produce and deliver assigned media assets."),
        HouseSection("KNS", "TVK", "Knowledge Systems", "Preserve and retrieve intellectual memory."),
        HouseSection("ORC", "TVK", "Operations & Orchestration", "Coordinate work, workflows, and handoffs."),
        HouseSection("AGT", "TVK", "Agents & AI", "Configure agents, models, providers, and skills."),
        HouseSection("GOV", "TVK", "Governance & Protocols", "Implement permissions, provenance, and approval boundaries."),
        HouseSection("INF", "TVK", "Infrastructure & Integrations", "Maintain devices, builds, hosting, storage, and connections."),
        HouseSection("IDN", "KMX", "Identity & Reflection", "Personal identity, values, and reflection."),
        HouseSection("LFV", "KMX", "Life & Living", "Everyday routines, responsibilities, rest, and recreation."),
        HouseSection("NTW", "KMX", "Networks & Relationships", "Relationships, communities, and human context."),
        HouseSection("HNC", "KMX", "Heritage & Ancestry", "Preserve family history and research its evidence."),
        HouseSection("PPG", "68L", "Penumbrant Pages", "Detailed regulatory analysis.", "RMX"),
        HouseSection("PPR", "68L", "Penumbrant Papers", "Concise regulatory explanations.", "RMX"),
        HouseSection("CTX", "68L", "Context Maps", "Historical and legislative context.", "RMX"),
        HouseSection("ACT", "68L", "Action Maps", "Practical boundaries and compliance guidance.", "RMX"),
        HouseSection("MTX", "68L", "Statutory & Rule Matrix", "Rules, thresholds, and supporting evidence.", "RMX"),
        HouseSection("NND", "P95", "Neighbors Next Door", "Competition format records.", "FMT"),
        HouseSection("LOC", "P95", "La Otra Casa", "Competition format records.", "FMT"),
        HouseSection("SESTO", "P95", "Secret Story USA", "Competition format records.", "FMT"),
        HouseSection("OCULESS", "P95", "OCULESS", "Competition format records.", "FMT"),
        HouseSection("FLOM", "P95", "For Love Or More", "Competition format records.", "FMT"),
        HouseSection("PRISM", "P95", "PRISM", "Preserved format records.", "FMT"),
    )
    fun realm(code: String?) = realms.firstOrNull { it.code == code }
    fun owner(code: String) = realm(code)?.owner ?: if (code == "67V") "P95" else code
    fun children(realm: String, parent: String? = null) = sections.filter { it.realm == owner(realm) && it.parent == parent }
    fun color(code: String) = if (code == "RMX") Color(0xFFB8BDC7) else realm(code)?.color ?: Color(0xFF86828D)
}

internal enum class Xanadu(val label: String, val color: Color) {
    Self("Self", Color(0xFFE678A9)), Work("Work", Color(0xFF67CB8C)), Money("Money", Color(0xFFCD8B60)),
    Life("Life", Color(0xFF5B9FE8)), Create("Create", Color(0xFFB77EF2)), Time("Time", Color(0xFFE2BF55)),
    Neutral("Neutral", Color(0xFFAFB1BD));
}
internal val on90Stages = listOf("Core", "Move", "Form", "Go", "Seed")
