package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore.Audio.Media as Audio
import android.system.Os
import com.aman.auramusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

internal enum class TagField(val label: String, val numeric: Boolean = false) {
    TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), ALBUM_ARTIST("Album artist"), GENRE("Genre"),
    YEAR("Year", true), COMPOSER("Composer"), DISC("Disc number", true), TRACK("Track number", true);

    fun accepts(value: String): Boolean = if (numeric) {
        value.length <= 4 && value.all { it in '0'..'9' }
    } else value.length <= 512 && '\n' !in value && '\r' !in value
}

internal fun Song.tagFields() = TagField.entries.associateWith { field ->
    when (field) {
        TagField.TITLE -> title
        TagField.ARTIST -> artist
        TagField.ALBUM -> album
        TagField.ALBUM_ARTIST -> albumArtist
        TagField.GENRE -> genre
        TagField.YEAR -> year.takeIf { it > 0 }?.toString().orEmpty()
        TagField.COMPOSER -> composer
        TagField.DISC -> discNumber.takeIf { it > 0 }?.toString().orEmpty()
        TagField.TRACK -> trackNumber.takeIf { it > 0 }?.toString().orEmpty()
    }
}

internal fun Song.withTagFields(fields: Map<TagField, String>): Song {
    require(fields[TagField.TITLE]?.isNotBlank() == true)
    require(TagField.entries.all { it.accepts(fields.getValue(it)) })
    return copy(
        title = fields.getValue(TagField.TITLE), artist = fields.getValue(TagField.ARTIST),
        album = fields.getValue(TagField.ALBUM), albumArtist = fields.getValue(TagField.ALBUM_ARTIST),
        genre = fields.getValue(TagField.GENRE), composer = fields.getValue(TagField.COMPOSER),
        year = fields.getValue(TagField.YEAR).toIntOrNull() ?: 0,
        discNumber = fields.getValue(TagField.DISC).toIntOrNull() ?: 0,
        trackNumber = fields.getValue(TagField.TRACK).toIntOrNull() ?: 0
    )
}

internal fun Song.canEditTags(selection: AudioFolderSelection) = !isOnline && id > 0 &&
    uri == "content://media/external/audio/media/$id" && selection.isVisible(audioFolder(filePath))

internal fun Song.canEditTags(hidden: Set<String>) =
    canEditTags(AudioFolderSelection(paths = hidden, legacyExclusionMode = true))

internal fun Song.tagIdentity() = "$uri|$dateAdded|$duration|$sizeBytes|$modifiedSeconds|$filePath"

private val editLock = Mutex()
internal suspend fun <T> withLocalTagEditLock(block: suspend () -> T): T = editLock.withLock { block() }
private val coverName = Regex("[0-9a-f-]{36}\\.jpg")
private fun Context.tagFolder() = File(noBackupFilesDir, "library-tags")
private fun Context.folderSelection() =
    AudioFolderSelection.readFrom(getSharedPreferences("aura_player_studio", Context.MODE_PRIVATE))

private fun Context.checkCurrentSong(song: Song) {
    val selection = folderSelection()
    require(song.canEditTags(selection))
    val columns = arrayOf(Audio.DATE_ADDED, Audio.DURATION, Audio.SIZE, Audio.DATE_MODIFIED, Audio.DATA)
    val current = contentResolver.query(Uri.parse(song.uri), columns, null, null, null)?.use { cursor ->
        cursor.moveToFirst() && cursor.getLong(0) == song.dateAdded && cursor.getLong(1) == song.duration &&
            cursor.getLong(2) == song.sizeBytes && cursor.getLong(3) == song.modifiedSeconds &&
            cursor.getString(4).orEmpty() == song.filePath
    }
    check(current == true)
}

private fun File.record(): JSONObject? = try {
    if (length() in 1L..65536L) JSONObject(readText()) else null
} catch (_: IOException) {
    null
} catch (_: JSONException) {
    null
}

private fun JSONObject.coverFile(folder: File): File? = optString("cover")
    .takeIf { it.matches(coverName) }?.let { File(folder, it) }

private fun Song.applyRecord(record: JSONObject, folder: File): Song {
    if (record.optString("identity") != tagIdentity()) return this
    return try {
        val fields = TagField.entries.associateWith { record.getString(it.name) }
        val cover = record.coverFile(folder)?.takeIf { it.isFile }
        withTagFields(fields).copy(artworkUri = cover?.let { Uri.fromFile(it).toString() } ?: artworkUri)
    } catch (_: JSONException) {
        this
    } catch (_: IllegalArgumentException) {
        this
    }
}

internal suspend fun applyLibraryEdits(context: Context, songs: List<Song>): List<Song> = withContext(Dispatchers.IO) {
    editLock.withLock {
        val folder = context.tagFolder()
        val names = folder.list()?.toHashSet() ?: return@withLock songs
        if (names.isEmpty()) return@withLock songs
        val selection = context.folderSelection()
        songs.map { song ->
            currentCoroutineContext().ensureActive()
            val name = "${song.id}.json"
            if (name !in names || !song.canEditTags(selection)) song
            else File(folder, name).record()?.let { song.applyRecord(it, folder) } ?: song
        }
    }
}

internal suspend fun saveTagFields(context: Context, song: Song, fields: Map<TagField, String>?, artwork: Bitmap?) =
    withContext(Dispatchers.IO) {
        editLock.withLock {
            context.checkCurrentSong(song)
            val folder = context.tagFolder()
            check(folder.isDirectory || folder.mkdirs())
            val target = File(folder, "${song.id}.json")
            val old = target.record()
            val oldCover = old?.coverFile(folder)
            if (fields == null) {
                if (old != null) require(old.optString("identity") == song.tagIdentity())
                check(!target.exists() || target.delete())
                oldCover?.delete()
                return@withLock
            }
            song.withTagFields(fields)
            val newCover = artwork?.let { File(folder, "${UUID.randomUUID()}.jpg") }
            val selected = newCover ?: oldCover?.takeIf { old?.optString("identity") == song.tagIdentity() && it.isFile }
            val temp = File.createTempFile("tags", ".tmp", folder)
            var committed = false
            try {
                if (newCover != null && artwork != null) newCover.outputStream().use { output ->
                    check(artwork.compress(Bitmap.CompressFormat.JPEG, 92, output))
                }
                val json = JSONObject().put("identity", song.tagIdentity()).put("cover", selected?.name)
                fields.forEach { (field, value) -> json.put(field.name, value) }
                temp.writeText(json.toString())
                require(temp.length() <= 65536L)
                currentCoroutineContext().ensureActive()
                Os.rename(temp.path, target.path)
                committed = true
                if (oldCover != selected) oldCover?.delete()
            } finally {
                temp.delete()
                if (!committed) newCover?.delete()
            }
        }
    }

private const val MAX_COVER_BYTES = 12 * 1024 * 1024

internal fun artworkSample(width: Int, height: Int): Int {
    require(width in 1..32768 && height in 1..32768)
    var sample = 1
    while (maxOf(width, height) > 1536 * sample) sample *= 2
    return sample
}

private fun decodeCover(bytes: ByteArray): Bitmap {
    require(bytes.size in 1..MAX_COVER_BYTES)
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    options.inSampleSize = artworkSample(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
}

internal suspend fun pickedCover(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
    require(uri.scheme == "content")
    val temp = File.createTempFile("picked-art", ".tmp", context.cacheDir)
    try {
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            temp.outputStream().use { output ->
                val buffer = ByteArray(16384)
                var total = 0
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(count > 0 && total <= MAX_COVER_BYTES)
                    output.write(buffer, 0, count)
                }
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(temp.path, options)
        options.inSampleSize = artworkSample(options.outWidth, options.outHeight)
        options.inJustDecodeBounds = false
        requireNotNull(BitmapFactory.decodeFile(temp.path, options))
    } finally {
        temp.delete()
    }
}

internal suspend fun embeddedCover(context: Context, song: Song): Bitmap? = withContext(Dispatchers.IO) {
    context.checkCurrentSong(song)
    val retriever = MediaMetadataRetriever()
    val bytes = try {
        retriever.setDataSource(context, Uri.parse(song.uri))
        retriever.embeddedPicture
    } finally {
        retriever.release()
    }
    bytes?.let(::decodeCover)
}
