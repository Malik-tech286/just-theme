package dev.multix.tvhome.core

/**
 * App folders, kept in one preference string: `name|pkg,pkg` per folder,
 * folders separated by `~`. Names are made by the launcher, so they never
 * contain either separator.
 */
object Folders {
    class Folder(val name: String, val apps: List<String>)

    fun list(): List<Folder> {
        val raw = Prefs.getS("folders", "")
        if (raw.isEmpty()) return emptyList()
        return raw.split("~").mapNotNull { part ->
            val i = part.indexOf('|')
            if (i <= 0) return@mapNotNull null
            val name = part.substring(0, i)
            val apps = part.substring(i + 1).split(",").filter { it.isNotEmpty() }
            if (name.isEmpty()) null else Folder(name, apps)
        }
    }

    private fun save(f: List<Folder>) =
        Prefs.putS("folders", f.joinToString("~") { it.name + "|" + it.apps.joinToString(",") })

    fun find(name: String): Folder? = list().firstOrNull { it.name == name }

    fun folderOf(pkg: String): String? = list().firstOrNull { pkg in it.apps }?.name

    /** A folder nobody has yet, named from the count in the UI language. */
    fun newName(): String {
        val used = list().mapTo(HashSet()) { it.name }
        var n = list().size + 1
        while (true) {
            val name = (if (Lang.isArabic) "مجلد " else "Folder ") + n
            if (name !in used) return name
            n++
        }
    }

    /** Adds [pkg] to [name], making the folder when it is new, and takes it out of any other folder. */
    fun add(pkg: String, name: String) {
        val out = list().map { f -> Folder(f.name, f.apps.filter { it != pkg }) }.toMutableList()
        val i = out.indexOfFirst { it.name == name }
        if (i < 0) out.add(Folder(name, listOf(pkg))) else out[i] = Folder(name, out[i].apps + pkg)
        save(out.filter { it.apps.isNotEmpty() })
    }

    fun remove(pkg: String, name: String) {
        save(list().map { if (it.name == name) Folder(it.name, it.apps.filter { it != pkg }) else it }
            .filter { it.apps.isNotEmpty() })
    }

    fun delete(name: String) = save(list().filter { it.name != name })

    /** Drops packages that are no longer installed. */
    fun prune(installed: Set<String>) {
        val before = list()
        val after = before.map { Folder(it.name, it.apps.filter { p -> p in installed }) }
            .filter { it.apps.isNotEmpty() }
        if (after != before) save(after)
    }
}
