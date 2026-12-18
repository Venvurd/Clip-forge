package com.clipforge.editor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** All project data stays on-device. Content URIs are retained by the photo picker. */
data class MediaClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val kind: String,
    val sourceDurationMs: Long,
    val startMs: Long = 0L,
    val endMs: Long = sourceDurationMs,
    val muted: Boolean = false,
    val volume: Float = 1f,
    val speed: Float = 1f,
    val opacity: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val filter: String = "Original",
    val crop: String = "Original"
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)
    val isImage: Boolean get() = kind == "image"
}

data class ClipProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val clips: List<MediaClip>,
    val updatedAt: Long = System.currentTimeMillis(),
    val aspectRatio: String = "Original",
    val textLayers: List<String> = emptyList()
) {
    val durationMs: Long get() = clips.sumOf { it.durationMs }
}

object ProjectStore {
    private const val PREFS = "clipforge_local_projects"
    private const val KEY_PROJECTS = "projects_json"

    fun load(context: Context): List<ClipProject> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROJECTS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) add(array.getJSONObject(i).toProject())
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, projects: List<ClipProject>) {
        val array = JSONArray()
        projects.forEach { array.put(it.toJson()) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PROJECTS, array.toString()).apply()
    }

    private fun ClipProject.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("updatedAt", updatedAt)
        put("aspectRatio", aspectRatio)
        put("textLayers", JSONArray(textLayers))
        put("clips", JSONArray().apply { clips.forEach { put(it.toJson()) } })
    }

    private fun MediaClip.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uri)
        put("name", name)
        put("kind", kind)
        put("sourceDurationMs", sourceDurationMs)
        put("startMs", startMs)
        put("endMs", endMs)
        put("muted", muted)
        put("volume", volume.toDouble())
        put("speed", speed.toDouble())
        put("opacity", opacity.toDouble())
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("filter", filter)
        put("crop", crop)
    }

    private fun JSONObject.toProject(): ClipProject {
        val clipArray = optJSONArray("clips") ?: JSONArray()
        val textArray = optJSONArray("textLayers") ?: JSONArray()
        val parsedClips = buildList {
            for (i in 0 until clipArray.length()) add(clipArray.getJSONObject(i).toClip())
        }
        val text = buildList {
            for (i in 0 until textArray.length()) add(textArray.optString(i))
        }
        return ClipProject(
            id = optString("id", UUID.randomUUID().toString()),
            name = optString("name", "Untitled project"),
            clips = parsedClips,
            updatedAt = optLong("updatedAt", System.currentTimeMillis()),
            aspectRatio = optString("aspectRatio", "Original"),
            textLayers = text
        )
    }

    private fun JSONObject.toClip(): MediaClip {
        val duration = optLong("sourceDurationMs", 5_000L).coerceAtLeast(1L)
        return MediaClip(
            id = optString("id", UUID.randomUUID().toString()),
            uri = optString("uri"),
            name = optString("name", "Media"),
            kind = optString("kind", "video"),
            sourceDurationMs = duration,
            startMs = optLong("startMs", 0L).coerceAtLeast(0L),
            endMs = optLong("endMs", duration).coerceAtLeast(1L),
            muted = optBoolean("muted", false),
            volume = optDouble("volume", 1.0).toFloat().coerceIn(0f, 1f),
            speed = optDouble("speed", 1.0).toFloat().coerceIn(0.25f, 4f),
            opacity = optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
            brightness = optDouble("brightness", 0.0).toFloat().coerceIn(-1f, 1f),
            contrast = optDouble("contrast", 1.0).toFloat().coerceIn(0f, 2f),
            saturation = optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2f),
            filter = optString("filter", "Original"),
            crop = optString("crop", "Original")
        )
    }
}

fun createMediaClip(context: Context, uri: Uri): MediaClip {
    val mime = context.contentResolver.getType(uri).orEmpty()
    val isImage = mime.startsWith("image/")
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull() ?: if (isImage) "Photo" else "Video"

    val duration = if (isImage) {
        5_000L
    } else {
        runCatching {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 5_000L
            }
        }.getOrDefault(5_000L).coerceAtLeast(1L)
    }

    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    return MediaClip(
        uri = uri.toString(),
        name = name,
        kind = if (isImage) "image" else "video",
        sourceDurationMs = duration,
        endMs = duration
    )
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
