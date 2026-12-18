package com.clipforge.editor

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.FileInputStream
import java.util.Locale

@OptIn(UnstableApi::class)
fun exportProject(
    context: Context,
    project: ClipProject,
    onComplete: (Uri) -> Unit,
    onError: (String) -> Unit
) {
    if (project.clips.isEmpty()) {
        onError("Add at least one video or photo before exporting.")
        return
    }

    val editedItems = runCatching {
        project.clips.map { clip ->
            val uri = Uri.parse(clip.uri)
            val mediaItem = if (clip.isImage) {
                MediaItem.Builder()
                    .setUri(uri)
                    .setImageDurationMs(clip.durationMs)
                    .build()
            } else {
                val clipping = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.startMs)
                    .setEndPositionMs(clip.endMs)
                    .build()
                MediaItem.Builder()
                    .setUri(uri)
                    .setClippingConfiguration(clipping)
                    .build()
            }
            val builder = EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(clip.muted)
            if (clip.isImage) builder.setFrameRate(30)
            builder.build()
        }
    }.getOrElse {
        onError(it.message ?: "Could not prepare the selected media.")
        return
    }

    val composition = runCatching {
        Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)).build()
    }.getOrElse {
        onError(it.message ?: "Could not assemble the project timeline.")
        return
    }

    val output = File(context.cacheDir, "clipforge_${System.currentTimeMillis()}.mp4")
    val listener = object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            runCatching { saveVideoToMovies(context, output, project.name) }
                .onSuccess { savedUri ->
                    output.delete()
                    onComplete(savedUri)
                }
                .onFailure { error ->
                    onError(error.message ?: "The export completed but could not be saved to Movies.")
                }
        }

        override fun onError(
            composition: Composition,
            exportResult: ExportResult,
            exportException: ExportException
        ) {
            output.delete()
            onError(exportException.message ?: "Export failed on this device.")
        }
    }

    runCatching {
        Transformer.Builder(context).addListener(listener).build()
            .start(composition, output.absolutePath)
    }.onFailure {
        output.delete()
        onError(it.message ?: "Could not start export.")
    }
}

private fun saveVideoToMovies(context: Context, source: File, projectName: String): Uri {
    val safeName = projectName
        .replace(Regex("[^A-Za-z0-9_-]"), "_")
        .trim('_')
        .ifBlank { "ClipForge_Export" }
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ClipForge")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Android could not create the output video in Movies.")

    try {
        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            FileInputStream(source).use { input -> input.copyTo(output) }
        } ?: error("Android could not open the output video.")
        val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
        context.contentResolver.update(uri, ready, null, null)
        return uri
    } catch (error: Throwable) {
        context.contentResolver.delete(uri, null, null)
        throw error
    }
}
