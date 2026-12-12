package ru.brodsky.daivy.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Genre
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.Volumes

/**
 * Локальная база SQLite на телефоне: кэш битов и жанров.
 * Благодаря ей приложение работает без сервера (оффлайн), а изменения
 * помечаются флагом dirty и отправляются на сервер при появлении связи.
 */
class DaivyDatabase(context: Context) : SQLiteOpenHelper(context, "daivy.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE beats (
                local_id   INTEGER PRIMARY KEY AUTOINCREMENT,
                server_id  INTEGER,
                owner      TEXT NOT NULL,
                title      TEXT NOT NULL,
                genre_id   INTEGER,
                genre_name TEXT,
                bpm        INTEGER NOT NULL,
                swing      INTEGER NOT NULL,
                pattern    TEXT NOT NULL,
                volumes    TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                dirty      INTEGER NOT NULL DEFAULT 0,
                deleted    INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL("CREATE TABLE genres (id INTEGER PRIMARY KEY, name TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS beats")
        db.execSQL("DROP TABLE IF EXISTS genres")
        onCreate(db)
    }
}

/** Запись бита в локальной базе вместе со служебными флагами синхронизации. */
data class LocalBeat(val beat: Beat, val dirty: Boolean, val deleted: Boolean)

/** Все SQL-операции с битами в локальной базе. */
class BeatLocalDataSource(private val helper: DaivyDatabase) {

    private fun Cursor.toLocalBeat(): LocalBeat {
        val dirty = getInt(getColumnIndexOrThrow("dirty")) == 1
        val serverIdIdx = getColumnIndexOrThrow("server_id")
        val genreIdx = getColumnIndexOrThrow("genre_id")
        val beat = Beat(
            localId = getLong(getColumnIndexOrThrow("local_id")),
            serverId = if (isNull(serverIdIdx)) null else getInt(serverIdIdx),
            title = getString(getColumnIndexOrThrow("title")),
            genreId = if (isNull(genreIdx)) null else getInt(genreIdx),
            genreName = getString(getColumnIndexOrThrow("genre_name")),
            bpm = getInt(getColumnIndexOrThrow("bpm")),
            swing = getInt(getColumnIndexOrThrow("swing")),
            pattern = Pattern.decode(getString(getColumnIndexOrThrow("pattern"))),
            volumes = Volumes.decode(getString(getColumnIndexOrThrow("volumes"))),
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
            isSynced = !dirty
        )
        return LocalBeat(beat, dirty, getInt(getColumnIndexOrThrow("deleted")) == 1)
    }

    private fun query(where: String, args: Array<String>): List<LocalBeat> =
        helper.readableDatabase.query("beats", null, where, args, null, null, "updated_at DESC").use { c ->
            buildList { while (c.moveToNext()) add(c.toLocalBeat()) }
        }

    fun visibleBeats(owner: String): List<Beat> = query("owner = ? AND deleted = 0", arrayOf(owner)).map { it.beat }

    fun pending(owner: String): List<LocalBeat> = query("owner = ? AND dirty = 1", arrayOf(owner))

    fun get(localId: Long): LocalBeat? = query("local_id = ?", arrayOf(localId.toString())).firstOrNull()

    private fun values(owner: String, beat: Beat, dirty: Boolean) = ContentValues().apply {
        put("server_id", beat.serverId)
        put("owner", owner)
        put("title", beat.title)
        put("genre_id", beat.genreId)
        put("genre_name", beat.genreName)
        put("bpm", beat.bpm)
        put("swing", beat.swing)
        put("pattern", beat.pattern.encode())
        put("volumes", Volumes.encode(beat.volumes))
        put("created_at", beat.createdAt)
        put("updated_at", beat.updatedAt)
        put("dirty", if (dirty) 1 else 0)
        put("deleted", 0)
    }

    fun insert(owner: String, beat: Beat, dirty: Boolean): Long =
        helper.writableDatabase.insert("beats", null, values(owner, beat, dirty))

    fun update(owner: String, beat: Beat, dirty: Boolean) {
        helper.writableDatabase.update("beats", values(owner, beat, dirty), "local_id = ?", arrayOf(beat.localId.toString()))
    }

    /** Мягкое удаление: бит скрывается, а удаление на сервере произойдёт при синхронизации. */
    fun markDeleted(localId: Long) {
        val cv = ContentValues().apply { put("deleted", 1); put("dirty", 1) }
        helper.writableDatabase.update("beats", cv, "local_id = ?", arrayOf(localId.toString()))
    }

    fun hardDelete(localId: Long) {
        helper.writableDatabase.delete("beats", "local_id = ?", arrayOf(localId.toString()))
    }

    /** Отметить, что запись совпадает с сервером. */
    fun markSynced(localId: Long, serverId: Int) {
        val cv = ContentValues().apply { put("server_id", serverId); put("dirty", 0) }
        helper.writableDatabase.update("beats", cv, "local_id = ?", arrayOf(localId.toString()))
    }

    /**
     * Обновляет кэш данными с сервера. Локальные несинхронизированные изменения не трогаем,
     * а записи, которых больше нет на сервере, удаляем.
     */
    fun mergeFromServer(owner: String, serverBeats: List<Beat>) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val local = query("owner = ?", arrayOf(owner))
            val byServerId = local.filter { it.beat.serverId != null }.associateBy { it.beat.serverId!! }
            for (remote in serverBeats) {
                val existing = byServerId[remote.serverId]
                when {
                    existing == null -> insert(owner, remote, dirty = false)
                    !existing.dirty -> update(owner, remote.copy(localId = existing.beat.localId), dirty = false)
                }
            }
            val remoteIds = serverBeats.mapNotNull { it.serverId }.toSet()
            local.filter { it.beat.serverId != null && !it.dirty && it.beat.serverId !in remoteIds }
                .forEach { hardDelete(it.beat.localId) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

/** Кэш жанров в локальной базе. */
class GenreLocalDataSource(private val helper: DaivyDatabase) {
    fun all(): List<Genre> =
        helper.readableDatabase.query("genres", null, null, null, null, null, "name").use { c ->
            buildList { while (c.moveToNext()) add(Genre(c.getInt(0), c.getString(1))) }
        }

    fun replaceAll(genres: List<Genre>) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete("genres", null, null)
            genres.forEach { g ->
                db.insert("genres", null, ContentValues().apply { put("id", g.id); put("name", g.name) })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
