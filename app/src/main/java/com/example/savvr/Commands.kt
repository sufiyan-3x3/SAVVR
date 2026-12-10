package com.example.savvr

private val HELP = """
Commands:
boards                    list boards and sections
new board <name>
new section <name> in <board>
show <board>              everything in a board
show <board>/<section>    one section
inbox                     unsorted saves
find <word>               search everything
Anything else is saved to Inbox.
""".trimIndent()

class Commands(private val dao: SavvrDao) {

    suspend fun run(raw: String): String {
        val t = raw.trim()
        val l = t.lowercase()
        return when {
            l == "help" -> HELP
            l == "boards" -> boardsOverview()
            l == "inbox" -> list(dao.inbox(), "Inbox is empty.")
            l.startsWith("new board ") -> newBoard(t.substring(10).trim())
            l.startsWith("new section ") -> newSection(t.substring(12).trim())
            l.startsWith("show ") -> show(t.substring(5).trim())
            l.startsWith("find ") -> list(dao.search(t.substring(5).trim()), "Nothing matches.")
            else -> {
                dao.addItem(makeItem(t))
                "Saved to Inbox. File it from Saved."
            }
        }
    }

    private suspend fun boardsOverview(): String {
        val boards = dao.boards()
        if (boards.isEmpty()) return "No boards yet. Try: new board travel"
        val parts = mutableListOf<String>()
        for (b in boards) {
            val secs = dao.sections(b.id)
            if (secs.isEmpty()) {
                parts.add(b.name)
            } else {
                val secLines = secs.joinToString("\n") { "  • ${it.name}" }
                parts.add("${b.name}\n$secLines")
            }
        }
        return parts.joinToString("\n\n")
    }

    private suspend fun newBoard(name: String): String {
        if (name.isBlank()) return "Usage: new board <name>"
        if (dao.boardNamed(name) != null) return "'$name' already exists."
        dao.addBoard(Board(name = name))
        return "Created board '$name'."
    }

    private suspend fun newSection(arg: String): String {
        val m = Regex("(.+?)\\s+in\\s+(.+)", RegexOption.IGNORE_CASE).find(arg)
            ?: return "Usage: new section <name> in <board>"
        val sectionName = m.groupValues[1].trim()
        val boardName = m.groupValues[2].trim()
        val board = dao.boardNamed(boardName) ?: return "No board '$boardName'. Create it first."
        if (dao.sectionNamed(board.id, sectionName) != null) {
            return "'$sectionName' already exists in ${board.name}."
        }
        dao.addSection(Section(boardId = board.id, name = sectionName))
        return "Added '$sectionName' to ${board.name}."
    }

    private suspend fun show(arg: String): String {
        if (arg.equals("inbox", ignoreCase = true)) return list(dao.inbox(), "Inbox is empty.")
        val parts = arg.split("/", limit = 2).map { it.trim() }
        val board = dao.boardNamed(parts[0]) ?: return "No board '${parts[0]}'."
        if (parts.size == 2) {
            val sec = dao.sectionNamed(board.id, parts[1])
                ?: return "No section '${parts[1]}' in ${board.name}."
            return list(dao.itemsInSection(sec.id), "${board.name} / ${sec.name} is empty.")
        }
        val secs = dao.sections(board.id)
        if (secs.isEmpty()) return "${board.name} has no sections yet."
        val blocks = mutableListOf<String>()
        for (s in secs) {
            val itemsText = list(dao.itemsInSection(s.id), "  Empty.")
            blocks.add("${s.name}\n$itemsText")
        }
        return blocks.joinToString("\n\n")
    }

    private fun list(items: List<Item>, empty: String): String =
        if (items.isEmpty()) empty else items.joinToString("\n") { previewOf(it) }
}
