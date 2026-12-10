package com.example.savvr

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** Monochrome tones only, matching the Savvr mark. Used as bookmark tints on boards/sections. */
val PALETTE = listOf(
    0xFFF5F5F2L, // paper
    0xFFB5B5B0L, // silver
    0xFF8A8A8AL, // graphite
    0xFF555555L, // slate
    0xFF2A2A2AL  // ink
)

@Entity(tableName = "boards")
data class Board(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long = PALETTE[0]
)

@Entity(
    tableName = "sections",
    foreignKeys = [ForeignKey(
        entity = Board::class, parentColumns = arrayOf("id"),
        childColumns = arrayOf("boardId"), onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("boardId")]
)
data class Section(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val boardId: Long,
    val name: String,
    val color: Long = PALETTE[0]
)

/** kind: "link", "text" or "image". content: the shared text, or the saved screenshot's file path. */
@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(
        entity = Section::class, parentColumns = arrayOf("id"),
        childColumns = arrayOf("sectionId"), onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index("sectionId")]
)
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val content: String,
    val sectionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface SavvrDao {
    @Insert suspend fun addItem(i: Item): Long
    @Insert suspend fun addBoard(b: Board): Long
    @Insert suspend fun addSection(s: Section): Long
    @Update suspend fun updateBoard(b: Board)
    @Update suspend fun updateSection(s: Section)

    @Query("DELETE FROM items WHERE id = :id") suspend fun deleteItem(id: Long)
    @Query("UPDATE items SET sectionId = :sectionId WHERE id = :id")
    suspend fun moveItem(id: Long, sectionId: Long?)

    @Query("UPDATE items SET sectionId = NULL WHERE sectionId = :sectionId")
    suspend fun orphanSectionItems(sectionId: Long)
    @Query("UPDATE items SET sectionId = NULL WHERE sectionId IN (SELECT id FROM sections WHERE boardId = :boardId)")
    suspend fun orphanBoardItems(boardId: Long)
    @Query("DELETE FROM sections WHERE id = :id") suspend fun deleteSection(id: Long)
    @Query("DELETE FROM sections WHERE boardId = :boardId") suspend fun deleteSectionsOfBoard(boardId: Long)
    @Query("DELETE FROM boards WHERE id = :id") suspend fun deleteBoard(id: Long)

    @Query("SELECT * FROM boards ORDER BY name COLLATE NOCASE") fun boardsFlow(): Flow<List<Board>>
    @Query("SELECT * FROM boards ORDER BY name COLLATE NOCASE") suspend fun boards(): List<Board>
    @Query("SELECT * FROM boards WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun boardNamed(name: String): Board?

    @Query("SELECT * FROM sections WHERE boardId = :boardId ORDER BY name COLLATE NOCASE")
    fun sectionsFlow(boardId: Long): Flow<List<Section>>
    @Query("SELECT * FROM sections WHERE boardId = :boardId ORDER BY name COLLATE NOCASE")
    suspend fun sections(boardId: Long): List<Section>
    @Query("SELECT * FROM sections WHERE boardId = :boardId AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun sectionNamed(boardId: Long, name: String): Section?
    @Query("SELECT * FROM sections ORDER BY name COLLATE NOCASE")
    fun allSectionsFlow(): Flow<List<Section>>

    @Query("SELECT * FROM items WHERE sectionId IS NULL ORDER BY createdAt DESC")
    fun inboxFlow(): Flow<List<Item>>
    @Query("SELECT * FROM items WHERE sectionId IS NULL ORDER BY createdAt DESC")
    suspend fun inbox(): List<Item>
    @Query("SELECT * FROM items WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    fun itemsFlow(sectionId: Long): Flow<List<Item>>
    @Query("SELECT * FROM items WHERE sectionId = :sectionId ORDER BY createdAt DESC")
    suspend fun itemsInSection(sectionId: Long): List<Item>
    @Query("SELECT * FROM items WHERE content LIKE '%' || :q || '%' ORDER BY createdAt DESC")
    suspend fun search(q: String): List<Item>
}

/** Deleting a board or section never deletes saved items: they return to the Inbox first. */
suspend fun SavvrDao.removeBoard(id: Long) {
    orphanBoardItems(id)
    deleteSectionsOfBoard(id)
    deleteBoard(id)
}

suspend fun SavvrDao.removeSection(id: Long) {
    orphanSectionItems(id)
    deleteSection(id)
}

@Database(entities = [Board::class, Section::class, Item::class], version = 1)
abstract class SavvrDb : RoomDatabase() {
    abstract fun dao(): SavvrDao

    companion object {
        @Volatile private var instance: SavvrDb? = null
        fun get(c: Context): SavvrDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(c.applicationContext, SavvrDb::class.java, "savvr.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}

private val URL_REGEX = Regex("https?://\\S+")

fun firstUrl(s: String): String? = URL_REGEX.find(s)?.value

fun makeItem(text: String) =
    Item(kind = if (URL_REGEX.containsMatchIn(text)) "link" else "text", content = text)

/** Source label, so rows read clearly with no icons needed. */
fun sourceLabel(i: Item): String = when {
    i.kind == "image" -> "Screenshot"
    i.kind == "text" -> "Note"
    i.content.contains("instagram.com", ignoreCase = true) -> "Reel"
    i.content.contains("youtube.com", ignoreCase = true) ||
        i.content.contains("youtu.be", ignoreCase = true) -> "YouTube"
    else -> "Link"
}

/** Label plus the first line of the caption or text, for scanning a list quickly. */
fun previewOf(i: Item): String =
    if (i.kind == "image") "Screenshot"
    else sourceLabel(i) + "  ·  " + i.content.lineSequence().first().take(80)
