package com.example.savvr

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = SavvrDb.get(this).dao()
        if (savedInstanceState == null) handleShare(intent)
        setContent { SavvrApp(dao) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Android share sheet -> Savvr. Reels and videos arrive as text (caption + URL); screenshots as images. */
    @Suppress("DEPRECATION")
    private fun handleShare(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val text = i.getStringExtra(Intent.EXTRA_TEXT)
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33)
            i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else i.getParcelableExtra(Intent.EXTRA_STREAM)
        val dao = SavvrDb.get(this).dao()

        lifecycleScope.launch(Dispatchers.IO) {
            when {
                text != null -> dao.addItem(makeItem(text))
                uri != null -> {
                    val file = File(filesDir, "shot_${System.currentTimeMillis()}.jpg")
                    contentResolver.openInputStream(uri)?.use { inp ->
                        file.outputStream().use { inp.copyTo(it) }
                    }
                    dao.addItem(Item(kind = "image", content = file.absolutePath))
                }
            }
        }
        i.action = null
    }
}

enum class Screen(val label: String) {
    SAVED("Saved"), ADD("Add"), SEARCH("Search"), SETTINGS("Settings")
}

@Composable
fun SavvrApp(dao: SavvrDao) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("savvr", Context.MODE_PRIVATE) }
    var mode by remember { mutableStateOf(prefs.getInt("theme", 0)) }
    var screen by remember { mutableStateOf(Screen.SAVED) }

    SavvrTheme(mode) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { NavBar(screen) { screen = it } }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (screen) {
                    Screen.SAVED -> BoardsScreen(dao)
                    Screen.ADD -> AddScreen(dao)
                    Screen.SEARCH -> SearchScreen(dao)
                    Screen.SETTINGS -> SettingsScreen(mode = mode) { chosen ->
                        mode = chosen
                        prefs.edit().putInt("theme", chosen).apply()
                    }
                }
            }
        }
    }
}

@Composable
fun NavBar(current: Screen, onSelect: (Screen) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        Screen.entries.forEach { s ->
            val selected = s == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(s) },
                icon = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        when (s) {
                            Screen.SAVED -> BookmarkIcon(iconSize = 22.dp, filled = selected)
                            Screen.ADD -> Icon(Icons.Outlined.Add, contentDescription = s.label)
                            Screen.SEARCH -> Icon(Icons.Outlined.Search, contentDescription = s.label)
                            Screen.SETTINGS -> Icon(Icons.Outlined.Settings, contentDescription = s.label)
                        }
                        // Active marker: a small filled bookmark notch, echoing the selected tab.
                        if (selected) {
                            Spacer(Modifier.height(2.dp))
                            BookmarkIcon(iconSize = 6.dp, filled = true)
                        }
                    }
                },
                label = { Text(s.label) }
            )
        }
    }
}

@Composable
fun AddScreen(dao: SavvrDao) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Add", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; status = null },
            label = { Text("Reel or YouTube link") },
            placeholder = { Text("https://www.instagram.com/reel/...") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                val t = text.trim()
                if (t.isEmpty()) {
                    status = "Paste a link first, or type a note."
                    isError = true
                    return@Button
                }
                scope.launch { dao.addItem(makeItem(t)) }
                text = ""
                status = "Added to Saved."
                isError = false
            }) { Text("Add to Saved") }
            Spacer(Modifier.width(12.dp))
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SearchScreen(dao: SavvrDao) {
    val commands = remember { Commands(dao) }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Search", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search Saved, or type a command") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            val q = query.trim()
            if (q.isEmpty()) return@Button
            val lower = q.lowercase()
            val isCommand = listOf("show ", "boards", "new ", "inbox", "help")
                .any { lower.startsWith(it) || lower == it.trim() }
            scope.launch {
                // Plain words are searched, never saved. Commands run as typed.
                result = commands.run(if (isCommand) q else "find $q")
            }
        }) { Text("Search") }
        Spacer(Modifier.height(16.dp))
        result?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
fun SettingsScreen(mode: Int, onMode: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Icon(
            painterResource(R.drawable.savvr_wordmark),
            contentDescription = "Savvr",
            modifier = Modifier.size(width = 140.dp, height = 40.dp),
            tint = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(32.dp))
        Text("Settings", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(24.dp))
        Text(
            "THEME",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        listOf("Follow system" to 0, "Light" to 1, "Dark" to 2).forEach { (label, value) ->
            Row(
                Modifier.fillMaxWidth().clickable { onMode(value) }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (mode == value) BookmarkIcon(iconSize = 16.dp, filled = true)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}
