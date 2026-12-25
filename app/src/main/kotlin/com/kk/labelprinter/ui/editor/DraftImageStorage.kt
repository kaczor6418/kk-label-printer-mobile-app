package com.kk.labelprinter.ui.editor

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Persists picked gallery images inside app-private draft storage so temp Photo Picker URIs are never retained. */
interface DraftImageStorage {
    /** Copies bytes opened by [openStream] into app-private draft storage and returns the local file path. */
    suspend fun importStream(openStream: () -> InputStream?): Result<String>

    /** Deletes [localPath] only if it resides inside the draft storage directory. */
    suspend fun deleteIfOwned(localPath: String)
}

/** File-backed [DraftImageStorage] rooted at [draftImagesDir] (typically `filesDir/draft_images`). */
class FileDraftImageStorage(
    private val draftImagesDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : DraftImageStorage {

    override suspend fun importStream(openStream: () -> InputStream?): Result<String> = withContext(ioDispatcher) {
        var targetFile: File? = null
        try {
            if (!draftImagesDir.exists() && !draftImagesDir.mkdirs()) {
                return@withContext Result.failure(IOException("Could not create ${draftImagesDir.absolutePath}"))
            }
            val destination = File(draftImagesDir, "draft_${UUID.randomUUID()}.img")
            targetFile = destination
            val stream = openStream()
                ?: return@withContext Result.failure(IOException("Selected image stream is unavailable."))
            stream.use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destination.length() == 0L) {
                destination.delete()
                return@withContext Result.failure(IOException("Selected image stream is empty."))
            }
            Result.success(destination.absolutePath)
        } catch (cancelled: CancellationException) {
            targetFile?.delete()
            throw cancelled
        } catch (error: IOException) {
            targetFile?.delete()
            Result.failure(error)
        } catch (error: SecurityException) {
            targetFile?.delete()
            Result.failure(error)
        }
    }

    override suspend fun deleteIfOwned(localPath: String) {
        withContext(ioDispatcher) {
            try {
                val baseDir = draftImagesDir.canonicalFile
                val candidate = File(localPath).canonicalFile
                if (candidate.parentFile == baseDir && candidate.isFile && !candidate.delete()) {
                    Log.w(TAG, "Failed to delete draft image ${candidate.name}")
                }
            } catch (error: IOException) {
                Log.w(TAG, "Could not resolve draft image path for deletion", error)
            }
        }
    }

    private companion object {
        const val TAG: String = "FileDraftImageStorage"
    }
}

/** Imports a Photo Picker [uri] stream using [context]'s `ContentResolver`. */
suspend fun DraftImageStorage.importFromContentUri(context: Context, uri: Uri): Result<String> = importStream(
    openStream = { context.contentResolver.openInputStream(uri) }
)
