package com.example.savvr

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Eyebrow: small, letter-spaced uppercase. The only place uppercase is used. */
@Composable
fun Eyebrow(text: String) {
    Text(
        text.uppercase(),
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun BoardsScreen(dao: SavvrDao) {
    val scope = rememberCoroutineScope()
    val boards by dao.boardsFlow().collectAsState(initial = emptyList())
    val inbox by dao.inboxFlow().collectAsState(initial = emptyList())
    var openId by remember { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }

    val current = boards.find { it.id == openId }
    if (current != null) {
        BoardDetail(dao, current) { openId = null }
        return
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Saved", Modifier.weight(1f), style = MaterialTheme.typography.displaySmall)
            OutlinedButton(onClick = { creating = true }) { Text("New board") }
        }

        if (boards.isEmpty() && inbox.isEmpty()) {
            EmptyState()
        } else {
            LazyColumn(Modifier.weight(1f)) {
                item { Eyebrow("Inbox · ${inbox.size}") }
                items(inbox, key = { it.id }) { ItemRow(dao, it) }
                item { Eyebrow("Boards") }
                items(boards, key = { it.id }) { b ->
                    BoardRow(dao, b) { openId = b.id }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (creating) EditDialog(
        title = "New board",
        initialName = "",
        initialColor = PALETTE[0],
        onDismiss = { creating = false }
    ) { name, color ->
        scope.launch { dao.addBoard(Board(name = name, color = color)) }
        creating = false
    }
}

@Composable
fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BookmarkIcon(iconSize = 48.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Nothing saved yet. Paste a Reel or YouTube link to keep it for later.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BoardRow(dao: SavvrDao, board: Board, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookmarkIcon(iconSize = 18.dp, filled = true, color = Color(board.color))
        Spacer(Modifier.width(12.dp))
        Text(board.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        ManageMenu(
            kind = "board",
            name = board.name,
            color = board.color,
            onSave = { n, c -> scope.launch { dao.updateBoard(board.copy(name = n, color = c)) } },
            onDelete = { scope.launch { dao.removeBoard(board.id) } }
        )
    }
}

@Composable
fun BoardDetail(dao: SavvrDao, board: Board, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sections by dao.sectionsFlow(board.id).collectAsState(initial = emptyList())
    var creating by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Saved") }
            Text(board.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            ManageMenu(
                kind = "board",
                name = board.name,
                color = board.color,
                onSave = { n, c -> scope.launch { dao.updateBoard(board.copy(name = n, color = c)) } },
                onDelete = {
                    scope.launch { dao.removeBoard(board.id) }
                    onBack()
                }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "SECTIONS",
                Modifier.weight(1f).padding(vertical = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { creating = true }) { Text("New section") }
        }
        if (sections.isEmpty()) {
            Text(
                "No sections yet. Add one, like Delhi inside Travel.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            items(sections, key = { it.id }) { SectionBlock(dao, it) }
        }
    }

    if (creating) EditDialog(
        title = "New section in ${board.name}",
        initialName = "",
        initialColor = PALETTE[0],
        onDismiss = { creating = false }
    ) { name, color ->
        scope.launch { dao.addSection(Section(boardId = board.id, name = name, color = color)) }
        creating = false
    }
}

@Composable
fun SectionBlock(dao: SavvrDao, section: Section) {
    val scope = rememberCoroutineScope()
    val list by dao.itemsFlow(section.id).collectAsState(initial = emptyList())
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookmarkIcon(iconSize = 14.dp, filled = list.isNotEmpty(), color = Color(section.color))
            Spacer(Modifier.width(10.dp))
            Text(
                "${section.name}  (${list.size})",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            ManageMenu(
                kind = "section",
                name = section.name,
                color = section.color,
                onSave = { n, c -> scope.launch { dao.updateSection(section.copy(name = n, color = c)) } },
                onDelete = { scope.launch { dao.removeSection(section.id) } }
            )
        }
        Spacer(Modifier.height(8.dp))
        list.forEach {
            ItemRow(dao, it)
            Spacer(Modifier.height(8.dp))
        }
        if (list.isEmpty()) {
            Text(
                "Empty. Long-press an Inbox item to move it here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** The menu behind each board/section: Edit and Delete, with a confirmation step for delete. */
@Composable
fun ManageMenu(
    kind: String,
    name: String,
    color: Long,
    onSave: (name: String, color: Long) -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { menu = true }) {
            Text("⋯", style = MaterialTheme.typography.titleLarge)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; editing = true })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; confirmDelete = true })
        }
    }

    if (editing) EditDialog(
        title = "Edit $kind",
        initialName = name,
        initialColor = color,
        onDismiss = { editing = false }
    ) { n, c ->
        onSave(n, c)
        editing = false
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete '$name'?") },
        text = { Text("Items inside move to Inbox. Nothing you saved is deleted.") },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

@Composable
fun EditDialog(
    title: String,
    initialName: String,
    initialColor: Long,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true
                )
                Text(
                    "TONE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PALETTE.forEach { c ->
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    if (c == color) 2.dp else 1.dp,
                                    if (c == color) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                                .clickable { color = c }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim(), color) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemRow(dao: SavvrDao, item: Item) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val boards by dao.boardsFlow().collectAsState(initial = emptyList())
    val sections by dao.allSectionsFlow().collectAsState(initial = emptyList())
    var menu by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                .combinedClickable(
                    onClick = {
                        firstUrl(item.content)?.let {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it)))
                        }
                    },
                    onLongClick = { menu = true }
                )
        ) {
            Text(previewOf(item), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Move to") }, onClick = { menu = false; moving = true })
            DropdownMenuItem(
                text = { Text("Delete") },
                onClick = { menu = false; scope.launch { dao.deleteItem(item.id) } }
            )
        }
    }

    if (moving) AlertDialog(
        onDismissRequest = { moving = false },
        title = { Text("Move to") },
        text = {
            Column {
                TextButton(onClick = { scope.launch { dao.moveItem(item.id, null) }; moving = false }) {
                    Text("Inbox")
                }
                sections.forEach { s ->
                    val boardName = boards.find { it.id == s.boardId }?.name ?: ""
                    TextButton(onClick = { scope.launch { dao.moveItem(item.id, s.id) }; moving = false }) {
                        Text("$boardName / ${s.name}")
                    }
                }
                if (sections.isEmpty()) Text("Create a section in Saved first.")
            }
        },
        confirmButton = { TextButton(onClick = { moving = false }) { Text("Cancel") } }
    )
}
