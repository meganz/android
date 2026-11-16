package mega.privacy.android.data.facade

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap.CompressFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.DATA
import android.provider.MediaStore.MediaColumns.DATE_ADDED
import android.provider.MediaStore.MediaColumns.DATE_MODIFIED
import android.provider.MediaStore.MediaColumns.DATE_TAKEN
import android.provider.MediaStore.MediaColumns.DISPLAY_NAME
import android.provider.MediaStore.MediaColumns.SIZE
import android.provider.MediaStore.VOLUME_EXTERNAL
import android.provider.MediaStore.VOLUME_INTERNAL
import android.provider.OpenableColumns
import android.system.Os
import android.system.OsConstants
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.core.net.toFile
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import mega.privacy.android.data.constant.CacheFolderConstant
import mega.privacy.android.data.extensions.toUri
import mega.privacy.android.data.facade.FileFacade.Companion.EXTERNAL_STORAGE_AUTHORITY
import mega.privacy.android.data.facade.FileFacade.Companion.isDirectQuerySupported
import mega.privacy.android.data.filewrapper.ChildMetadata
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.mapper.file.DocumentFileMapper
import mega.privacy.android.data.model.ChildRow
import mega.privacy.android.data.wrapper.DocumentFileWrapper
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.document.DocumentFolder
import mega.privacy.android.domain.entity.document.DocumentMetadata
import mega.privacy.android.domain.entity.file.FileStorageType
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.exception.FileNotCreatedException
import mega.privacy.android.domain.exception.NotEnoughStorageException
import nz.mega.sdk.AndroidGfxProcessor
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.BasicFileAttributes
import java.util.Stack
import javax.inject.Inject
import kotlin.Result.Companion.failure
import kotlin.Result.Companion.success
import kotlin.math.sqrt
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Intent extra data for node handle
 */
const val INTENT_EXTRA_NODE_HANDLE = "NODE_HANDLE"

/**
 * File facade
 *
 * Refer to [mega.privacy.android.app.utils.FileUtil]
 */
internal class FileFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentFileMapper: DocumentFileMapper,
    private val deviceGateway: DeviceGateway,
    private val documentFileWrapper: DocumentFileWrapper,
) : FileGateway {

    override val localDCIMFolderPath: String
        get() = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DCIM
        )?.absolutePath ?: ""

    override suspend fun getTotalSize(file: File?): Long {
        file ?: return -1L
        return file.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    override suspend fun getTotalSizeRecursive(folderPath: UriPath): Long {
        return try {
            val documentFolder = getFilesInDocumentFolder(folderPath)
            calculateRecursiveSize(documentFolder.files)
        } catch (e: Exception) {
            Timber.e(e, "Failed to calculate recursive size for $folderPath")
            0L
        }
    }

    private suspend fun calculateRecursiveSize(files: List<DocumentEntity>): Long {
        var totalSize = 0L
        for (file in files) {
            if (file.isFolder) {
                // Skip tmp folders as they contain temporary files that shouldn't be counted as debris
                if (file.name.lowercase() != TMP_FOLDER_NAME) {
                    // Recursively calculate size for subdirectories
                    totalSize += getTotalSizeRecursive(file.uri)
                }
            } else {
                // Add file size
                totalSize += file.size
            }
        }
        return totalSize
    }

    override fun deleteFolderAndSubFolders(folder: File?): Boolean {
        folder ?: return false
        Timber.d("deleteFolderAndSubFolders: ${folder.absolutePath}")
        return folder.deleteRecursively().also {
            Timber.d("Folder delete success $it for ${folder.absolutePath}")
        }
    }

    @Deprecated("File already exposes exists() function", ReplaceWith("file?.exists() == true"))
    override suspend fun isFileAvailable(file: File?): Boolean = file?.exists() == true
    override suspend fun isFileAvailable(fileString: String): Boolean = File(fileString).exists()
    override suspend fun isDocumentFileAvailable(documentFile: DocumentFile?) =
        documentFile?.exists() == true

    override suspend fun doesExternalStorageDirectoryExists(): Boolean =
        Environment.getExternalStorageDirectory() != null

    override suspend fun getExternalStorageDirectoryPath(): String {
        return Environment.getExternalStorageDirectory().absolutePath
    }

    override suspend fun buildDefaultDownloadDir(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            ?.let { downloadsDir ->
                File(downloadsDir, DOWNLOAD_DIR)
            } ?: context.filesDir

    @RequiresApi(Build.VERSION_CODES.Q)
    override suspend fun getLocalFiles(
        fileName: String,
        fileSize: Long,
        lastModifiedDate: Long,
    ) = runCatching {
        val selectionArgs = arrayOf(
            fileName,
            fileSize.toString(),
            lastModifiedDate.toString()
        )
        (getFilesFromVolume(MediaStore.Files.getContentUri(VOLUME_EXTERNAL), selectionArgs)
                + getFilesFromVolume(MediaStore.Files.getContentUri(VOLUME_INTERNAL), selectionArgs))
            .distinct()
    }.getOrDefault(emptyList())

    override suspend fun getFileByPath(path: String): File? {
        val file = File(path)
        return if (file.exists()) {
            file
        } else {
            null
        }
    }

    override suspend fun readTextFromPath(path: String): String =
        File(path).readText()

    override fun readLinesFromPathInChunks(
        path: String,
        chunkSizeLines: Int,
        encoding: TextEncoding,
    ): Flow<List<String>> =
        flow {
            File(path).inputStream().use { stream ->
                stream.skipFully(encoding.bomLength.toLong())
                stream.bufferedReader(charset(encoding.charsetName)).useLines { lines ->
                    lines.chunked(chunkSizeLines).forEach { emit(it) }
                }
            }
        }

    // skip() may stop short of the count, and a byte order mark left behind shows as a stray
    // character at the start of the text.
    private fun InputStream.skipFully(count: Long) {
        var remaining = count
        while (remaining > 0) {
            val skipped = skip(remaining)
            if (skipped <= 0) {
                if (read() == -1) return
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    override suspend fun writeTextToPath(path: String, text: String) {
        File(path).writeText(text)
    }

    // U+FEFF encoded in the charset of the file is the byte order mark of that charset. The
    // writer encodes the text in buffer-sized parts, so that a large file is not copied into
    // one more string or byte array.
    override suspend fun writeTextToPath(path: String, text: String, encoding: TextEncoding) {
        File(path).bufferedWriter(charset(encoding.charsetName)).use { out ->
            if (encoding.bomLength > 0) out.write(BYTE_ORDER_MARK)
            out.write(text)
        }
    }

    override suspend fun readBytesFromPath(path: String): ByteArray? =
        File(path).takeIf { it.exists() }?.readBytes()

    override suspend fun readFirstBytesFromPath(path: String, length: Int): ByteArray? {
        if (length <= 0) return ByteArray(0)
        val file = File(path).takeIf { it.exists() && it.isFile } ?: return null
        return file.inputStream().use { stream ->
            val buffer = ByteArray(length)
            var total = 0
            while (total < length) {
                val read = stream.read(buffer, total, length - total)
                if (read == -1) break
                total += read
            }
            buffer.copyOf(total)
        }
    }

    override suspend fun writeBytesToPath(path: String, bytes: ByteArray) {
        File(path).writeBytes(bytes)
    }

    /**
     * Looks up the files on one MediaStore volume by name, size and modification date.
     *
     * A cursor returned by MediaStore keeps an observer registered inside MediaProvider until it is
     * closed, and the system kills a provider that accumulates too many of them, so the cursor is
     * closed on every path here, including the ones where the column is missing or holds null.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun getFilesFromVolume(
        volumeUri: Uri,
        selectionArgs: Array<String>,
    ): List<File> =
        context.contentResolver.query(
            /* uri = */
            volumeUri,
            /* projection = */
            arrayOf(DATA),
            /* selection = */
            "$DISPLAY_NAME = ? AND $SIZE = ? AND $DATE_MODIFIED = ?",
            /* selectionArgs = */
            selectionArgs,
            /* sortOrder = */
            null,
        )?.use { cursor ->
            val pathColumn = cursor.getColumnIndex(DATA)
            if (pathColumn < 0) return@use emptyList()
            buildList {
                while (cursor.moveToNext()) {
                    cursor.getString(pathColumn)
                        ?.let { path -> File(path).takeIf { it.exists() } }
                        ?.let { add(it) }
                }
            }
        }.orEmpty()

    override suspend fun getOfflineFilesRootPath() =
        context.filesDir.absolutePath + File.separator + OFFLINE_DIR

    override suspend fun getOfflineFilesBackupsRootPath() =
        context.filesDir.absolutePath + File.separator + OFFLINE_DIR + File.separator + "in"

    override suspend fun removeGPSCoordinates(filePath: String) {
        try {
            val exif = ExifInterface(filePath)
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, LAT_LNG)
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, REF_LAT_LNG)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, LAT_LNG)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, REF_LAT_LNG)
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, LAT_LNG)
            exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, REF_LAT_LNG)
            exif.saveAttributes()
        } catch (e: IOException) {
            Timber.e(e)
        }
    }

    override suspend fun copyFile(source: File, destination: File) {
        if (source.absolutePath != destination.absolutePath) {
            source.inputStream().use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    override suspend fun copyFileToFolder(source: File, destination: File): Int {
        return copyFilesToDocumentFolder(source, DocumentFile.fromFile(destination))
    }

    override suspend fun createTempFile(rootPath: String, localPath: String, newPath: String) {
        val srcFile = File(localPath)
        if (!srcFile.exists()) {
            Timber.e("Source File doesn't exist")
            throw FileNotFoundException()
        }
        val hasEnoughSpace = hasEnoughStorage(rootPath, srcFile)
        if (!hasEnoughSpace) {
            Timber.e("Not Enough Storage")
            throw NotEnoughStorageException()
        }
        val destinationFile = File(newPath)
        try {
            copyFile(srcFile, destinationFile)
        } catch (e: IOException) {
            Timber.e(e)
            throw FileNotCreatedException()
        }
    }

    override suspend fun hasEnoughStorage(rootPath: String, file: File) =
        runCatching { hasEnoughStorage(rootPath, file.length()) }.onFailure { Timber.e(it) }
            .getOrDefault(false)

    override suspend fun hasEnoughStorage(rootPath: String, length: Long) =
        runCatching { StatFs(rootPath).availableBytes >= length }.onFailure { Timber.e(it) }
            .getOrDefault(false)

    override suspend fun deleteFile(file: File): Boolean {
        return try {
            file.delete()
        } catch (e: Exception) {
            Timber.e(e)
            false
        }
    }

    override suspend fun createDirectory(path: String) = run {
        val directory = File(path)
        if (!directory.exists()) {
            directory.mkdirs()
        }
        directory
    }

    override suspend fun deleteDirectory(path: String) = run {
        val directory = File(path)
        directory.deleteRecursively()
    }

    override fun scanMediaFile(paths: Array<String>, mimeTypes: Array<String>) {
        MediaScannerConnection.scanFile(
            context,
            paths,
            mimeTypes,
            null
        )
    }

    override suspend fun getExternalPathByUri(uriString: String) =
        getExternalPathByUriSync(uriString)

    override fun getExternalPathByUriSync(uriString: String): String? = with(uriString) {
        if (startsWith(File.separator)) {
            uriString
        } else {
            toUri().let { uri ->
                documentFileWrapper.getAbsolutePathFromContentUri(uri)
            }
        }
    }

    override suspend fun deleteFilesInDirectory(directory: File) {
        directory.listFiles()?.forEach {
            it.delete()
        }
    }

    override suspend fun buildExternalStorageFile(filePath: String): File =
        File(Environment.getExternalStorageDirectory().absolutePath + filePath)

    override suspend fun renameFile(oldFile: File, newName: String): Boolean {
        if (oldFile.exists()) {
            val newRKFile = File(oldFile.parentFile, newName)
            return oldFile.renameTo(newRKFile)
        }
        return false
    }

    override suspend fun moveFileToNewFolder(
        source: File,
        destinationFolder: File,
        newFilename: String,
    ): File = placeFileInNewFolder(destinationFolder, newFilename) { source.renameTo(it) }

    override suspend fun copyFileToNewFolder(
        source: File,
        destinationFolder: File,
        newFilename: String,
    ): File = placeFileInNewFolder(destinationFolder, newFilename) { destination ->
        runCatching { source.copyTo(destination) }.isSuccess
    }

    private fun placeFileInNewFolder(
        destinationFolder: File,
        newFilename: String,
        place: (destination: File) -> Boolean,
    ): File {
        val destination = File(destinationFolder, newFilename)
        if (!destinationFolder.mkdirs() || !place(destination)) {
            destination.delete()
            destinationFolder.delete()
            throw IOException("Unable to place $newFilename in a new folder")
        }
        return destination
    }

    override suspend fun getAbsolutePath(path: String) =
        File(path).takeIf { it.exists() }?.absolutePath

    override suspend fun setLastModified(path: String, timestamp: Long) =
        File(path).takeIf { it.exists() }?.setLastModified(timestamp)

    override suspend fun saveTextOnContentUri(uri: String, text: String): Boolean {
        val contentUri = uri.toUri()
        val bytes = text.toByteArray()
        return withContext(Dispatchers.IO) {
            val descriptor = openToWrite(contentUri, MODE_WRITE_TRUNCATE)
                ?: openToWrite(contentUri, MODE_WRITE)
                ?: return@withContext false
            descriptor.use { writeWholeContent(it, bytes) }
        }
    }

    /**
     * Opens [uri] for writing in [mode].
     *
     * [MODE_WRITE_TRUNCATE] is optional in the DocumentsProvider contract, so a provider that
     * rejects it has to be retried in [MODE_WRITE]; the rejected mode is logged to keep that
     * diagnosable. Only a refused open is worth retrying - once a descriptor is handed over the
     * mode is supported, and reopening would just discard what has already been written.
     */
    private fun openToWrite(uri: Uri, mode: String): ParcelFileDescriptor? = runCatching {
        context.contentResolver.openFileDescriptor(uri, mode)
            ?: error("Provider returned no file descriptor")
    }.onFailure {
        Timber.w(it, "Could not open $uri in mode \"$mode\"")
    }.getOrNull()

    /**
     * Makes [bytes] the whole content of [descriptor].
     *
     * Neither [MODE_WRITE] nor a provider that accepts [MODE_WRITE_TRUNCATE] without honouring it
     * shortens the file, so whatever a previous, longer content left past [bytes] is dropped once
     * the write is through. Truncating afterwards rather than upfront keeps the file intact until
     * the new content is in: descriptors that cannot seek have no such tail to drop, and their
     * refusal must not fail an otherwise complete write.
     *
     * @return true if and only if [bytes] were written.
     */
    private fun writeWholeContent(
        descriptor: ParcelFileDescriptor,
        bytes: ByteArray,
    ) = runCatching {
        FileOutputStream(descriptor.fileDescriptor).use { stream ->
            stream.write(bytes)
            runCatching { stream.channel.truncate(bytes.size.toLong()) }
                .onFailure { Timber.w(it, "Could not drop the content past ${bytes.size} bytes") }
        }
        true
    }.onFailure {
        Timber.w(it, "Could not write the content uri")
    }.getOrDefault(false)

    override suspend fun getUriForFile(file: File, authority: String): Uri =
        withContext(Dispatchers.IO) {
            FileProvider.getUriForFile(context, authority, file)
        }

    override suspend fun getOfflineFolder() =
        createDirectory(context.filesDir.toString() + File.separator + OFFLINE_DIR)

    override suspend fun createNewImageUri(fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            // use default location for below Android Q
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DCIM}/$PHOTO_DIR"
                )
            }
        }

        val contentResolver = context.contentResolver
        return contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
    }

    override suspend fun createNewVideoUri(fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DCIM}/$PHOTO_DIR"
                )
            }
        }

        val contentResolver = context.contentResolver
        return contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
    }

    override suspend fun isFileUri(uriString: String) = isFileUri(uriString.toUri())

    override suspend fun isFolderContentUri(uriString: String) =
        getDocumentFileFromUri(uriString.toUri())?.isDirectory == true

    private fun isFileUri(uri: Uri) = uri.scheme == "file"

    override suspend fun isFilePath(path: String) = File(path).isFile

    override suspend fun isFolderPath(path: String) = File(path).isDirectory

    override suspend fun getFileFromUriFile(uriString: String): File =
        uriString.toUri().toFile()

    override suspend fun isContentUri(uriString: String) = uriString.toUri().scheme == "content"

    override suspend fun isDocumentUri(uri: UriPath): Boolean =
        DocumentsContract.isDocumentUri(context, uri.value.toUri())

    override suspend fun isExternalStorageContentUri(uriString: String) =
        with(uriString.toUri()) {
            scheme == "content" && authority?.startsWith("com.android.externalstorage") == true
        }

    override suspend fun getFileNameFromUri(uriString: String): String? = with(uriString.toUri()) {
        getDocumentFileFromUri(this)?.let { documentFile ->
            documentFile.name
        } ?: getFileNameFromContentResolver(this)
    }

    override suspend fun getFileSizeFromUri(uriString: String): Long? =
        runCatching {
            getFileSizeFromContentResolver(uriString.toUri())
        }.onFailure { Timber.e(it, "Error getting file size from Uri $uriString") }
            .getOrNull()

    override suspend fun copyContentUriToFile(sourceUri: UriPath, targetFile: File) {
        val uri = sourceUri.value.toUri()
        require(uri.scheme == "content")
        val isTreeUri = DocumentsContract.isTreeUri(uri)
        val document = if (isTreeUri) {
            DocumentFile.fromTreeUri(context, uri)
        } else {
            DocumentFile.fromSingleUri(context, uri)
        } ?: run {
            Timber.e("Content uri doesn't exist: $sourceUri")
            return
        }
        if (document.isDirectory) {
            copyDirectory(document, targetFile)
        } else {
            copyFile(document, targetFile)
        }
    }

    private suspend fun copyDirectory(sourceDir: DocumentFile, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        sourceDir.listFiles().forEach { file ->
            val newFile = File(targetDir, file.name ?: return@forEach)
            if (file.isDirectory) {
                copyDirectory(file, newFile)
            } else {
                copyFile(file, newFile)
            }
        }
    }

    private suspend fun copyFile(sourceFile: DocumentFile, targetFile: File) {
        context.contentResolver.openInputStream(sourceFile.uri)?.use { inputStream ->
            targetFile.outputStream().use { output ->
                inputStream.copyToCancellable(output)
            }
            (sourceFile.lastModified().takeIf { it > 0 }
                ?: getLastModifiedFromContentResolver(sourceFile.uri)).let { lastModified ->
                lastModified.takeIf { it > 0 }?.let {
                    targetFile.setLastModified(lastModified)
                }
            }
        }
    }

    // copyTo() does not stop when the coroutine is cancelled, so a cancelled copy of a large
    // file continues to write until the end of the file.
    private suspend fun InputStream.copyToCancellable(output: OutputStream) {
        val context = currentCoroutineContext()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = read(buffer)
        while (count >= 0) {
            context.ensureActive()
            output.write(buffer, 0, count)
            count = read(buffer)
        }
    }

    private fun getLastModifiedFromContentResolver(uri: Uri) = runCatching {
        context.contentResolver.acquireContentProviderClient(uri)
            ?.use { client ->
                client.query(uri, null, null, null, null)
                    ?.use { cursor ->
                        var lastModified = 0L

                        cursor.moveToFirst()
                        cursor.getColumnIndex(DATE_MODIFIED).takeIf { it != -1 }?.let { index ->
                            /* As MediaStore documentation states, the date is in seconds.
                            As we work with this property using milliseconds, we need to convert it. */
                            lastModified = cursor.getLong(index) * 1000
                        } ?: cursor.getColumnIndex(DATE_ADDED).takeIf { it != -1 }?.let { index ->
                            /* As MediaStore documentation states, the date is in seconds.
                            As we work with this property using milliseconds, we need to convert it. */
                            lastModified = cursor.getLong(index) * 1000
                        } ?: cursor.getColumnIndex(DATE_TAKEN).takeIf { it != -1 }?.let { index ->
                            lastModified = cursor.getLong(index)
                        }

                        if (lastModified > getCurrentTimeWithToleranceMultiplier(10)) {
                            /* Some OS does not follow MediaStore documentation and implements the values using
                            their own units. This ensures we set the date to the correct value in case the OS
                            does not follow it. */
                            lastModified /= 1000
                        }

                        Timber.d("Last modified: %s", lastModified);
                        lastModified
                    } ?: 0
            } ?: 0
    }.onFailure { Timber.e("Error getting last modified from Uri: $uri") }.getOrElse { 0L }

    private fun getCurrentTimeWithToleranceMultiplier(toleranceMultiplier: Int) =
        System.currentTimeMillis() * toleranceMultiplier

    override suspend fun downscaleImage(original: UriPath, destination: File, maxPixels: Long) {
        val orientation = AndroidGfxProcessor.getExifOrientation(original.value)
        val fileRect = AndroidGfxProcessor.getImageDimensions(original.value, orientation)
        val fileBitmap = AndroidGfxProcessor.getBitmap(
            original.value,
            fileRect,
            orientation,
            fileRect.right,
            fileRect.bottom
        )
        if (fileBitmap == null) {
            Timber.e("Bitmap NULL when decoding image file for upload it to chat.")
            return
        }

        var width = fileBitmap.width
        var height = fileBitmap.height
        val totalPixels = width * height
        if (totalPixels == 0) {
            Timber.e("Bitmap is not valid, it has 0 pixels")
            return
        }
        val division: Float = maxPixels.toFloat() / totalPixels.toFloat()
        val factor = sqrt(division.toDouble()).coerceAtMost(1.0).toFloat()
        if (factor < 1) {
            width = (width * factor).toInt()
            height = (height * factor).toInt()
            Timber.d(
                "DATA connection factor<1\n" +
                        "totalPixels: $totalPixels\n" +
                        "width: $width\n" +
                        "height: $height\n" +
                        "DOWNSCALE_IMAGES_PX/totalPixels: $division\n" +
                        "Math.sqrt(DOWNSCALE_IMAGES_PX/totalPixels): ${sqrt(division)}"
            )
            val scaleBitmap =
                fileBitmap.scale(width, height)

            val fOut: FileOutputStream
            try {
                fOut = FileOutputStream(destination)
                scaleBitmap.compress(original.getCompressFormat(), 100, fOut)
                fOut.flush()
                fOut.close()
            } catch (e: java.lang.Exception) {
                Timber.e(e, "Exception compressing image file for upload it to chat.")
            } finally {
                scaleBitmap.recycle()
            }

        } else {
            Timber.d("No need to scale the image as it is smaller than the target")
        }
        fileBitmap.recycle()
    }

    override suspend fun deleteFileByUri(uri: Uri): Boolean =
        context.contentResolver.delete(uri, null, null) > 0

    override suspend fun getFilesInDocumentFolder(folder: UriPath): DocumentFolder {
        val uri = folder.toUri()
        val semaphore = Semaphore(10)
        val document = if (isFileUri(uri)) {
            DocumentFile.fromFile(uri.toFile())
        } else {
            DocumentFile.fromTreeUri(context, uri)
        } ?: throw FileNotFoundException()
        // Single ContentResolver.query() for all children — 1 IPC instead of 1 + N.
        val rows = mapDocumentChildren(document) { it }

        // For each subfolder, run a single child query to get its (numFiles, numFolders)
        // counts. Done in parallel to overlap IPCs.
        val countMap = coroutineScope {
            rows.filter { it.isFolder }.map { row ->
                async {
                    semaphore.withPermit {
                        val grandChildren = countChildrenByUri(row.uri)
                        row.uri to grandChildren
                    }
                }
            }.awaitAll()
        }.toMap()

        val entities = rows.map { row ->
            val (numFiles, numFolders) = countMap[row.uri] ?: (0 to 0)
            documentFileMapper(
                uri = row.uri,
                name = row.name,
                size = row.size,
                lastModified = row.lastModified,
                isFolder = row.isFolder,
                numFiles = numFiles,
                numFolders = numFolders,
            )
        }
        return DocumentFolder(entities)
    }

    /**
     * Returns `(numFiles, numFolders)` for the children of [parentUri]. Issues a
     * single SAF query (or `listFiles()` for `file://` URIs).
     */
    private fun countChildrenByUri(parentUri: Uri): Pair<Int, Int> {
        val parent = getDocumentFileFromUri(parentUri) ?: return 0 to 0
        var files = 0
        var folders = 0
        mapDocumentChildren(parent) { row ->
            if (row.isFolder) folders++ else files++
            null
        }
        return files to folders
    }

    override fun searchFilesInDocumentFolderRecursive(
        folder: UriPath,
        query: String,
    ): Flow<DocumentFolder> = flow {
        // using stack to avoid recursive call and optimize memory usage
        val stack = Stack<ChildRow>()
        val uri = folder.value.toUri()
        val document = if (isFileUri(folder.value)) {
            DocumentFile.fromFile(uri.toFile())
        } else {
            DocumentFile.fromTreeUri(context, uri)
        } ?: throw FileNotFoundException()
        // Single query per visited folder, 1 IPC instead of 1 + N * fields.
        stack.addAll(mapDocumentChildren(document) { it })
        val result = mutableListOf<DocumentEntity>()
        while (stack.isNotEmpty() && currentCoroutineContext().isActive) {
            val row = stack.pop()
            val childRows = if (row.isFolder) {
                getDocumentFileFromUri(row.uri)
                    ?.let { mapDocumentChildren(it) { child -> child } }
                    .orEmpty()
            } else emptyList()
            if (row.name.contains(other = query, ignoreCase = true)) {
                result.add(
                    documentFileMapper(
                        uri = row.uri,
                        name = row.name,
                        size = row.size,
                        lastModified = row.lastModified,
                        isFolder = row.isFolder,
                        numFiles = childRows.count { !it.isFolder },
                        numFolders = childRows.count { it.isFolder },
                    )
                )
                emit(DocumentFolder(result))
            }
            if (row.isFolder) {
                stack.addAll(childRows)
            }
        }
        emit(DocumentFolder(result))
    }

    @Suppress("Deprecation")
    private suspend fun UriPath.getCompressFormat(): CompressFormat = when (
        (if (this.isPath()) this.value else getFileNameFromUri(this.value))?.substringAfterLast(".")) {
        "jpeg", "jpg" -> CompressFormat.JPEG
        "png" -> CompressFormat.PNG
        // CompressFormat.WEBP is deprecated in API Level 30. Update function to handle both
        // CompressFormat.WEB_LOSSY and CompressFormat.WEB_LOSSLESS
        "webp" -> CompressFormat.WEBP
        else -> CompressFormat.JPEG
    }

    override suspend fun copyFilesToDocumentFolder(
        source: File,
        destination: DocumentFile,
    ): Int {
        if (!destination.isDirectory) throw IllegalArgumentException("Destination is not a directory")
        var totalFile = 0
        if (source.isDirectory) {
            val files = source.listFiles()
            val newFolder = destination.createDirectory(source.name) ?: return 0
            files?.forEach {
                totalFile += copyFilesToDocumentFolder(it, newFolder)
            }
        } else {
            val fileName = getFileNameIfHasNameCollision(destination, source.name)
            val fileNameWithoutExtension = documentDisplayName(fileName)
            val mimeType = getMimeTypeFromExtension(source.extension)
            val newFile = destination.createFile(mimeType, fileNameWithoutExtension)
            newFile?.uri?.let { newUri ->
                context.contentResolver.openOutputStream(newUri)?.use { output ->
                    source.inputStream().use { input ->
                        input.copyTo(output)
                    }
                }
            }
            totalFile = 1
        }
        return totalFile
    }

    override suspend fun copyUriToDocumentFolder(
        name: String,
        source: Uri,
        destination: DocumentFile,
    ) {
        val fileName = getFileNameIfHasNameCollision(destination, name)
        val fileNameWithoutExtension = documentDisplayName(fileName)
        val mimeType = context.contentResolver.getType(source)
            ?: getMimeTypeFromFileName(fileName)
        val newFile = destination.createFile(mimeType, fileNameWithoutExtension)
        newFile?.uri?.let { newUri ->
            context.contentResolver.openInputStream(source)?.use { input ->
                context.contentResolver.openOutputStream(newUri)?.use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun getFileNameIfHasNameCollision(folder: DocumentFile, fileName: String): String {
        // Snapshot child names with a single SAF query — avoids the per-name IPC
        // cost the previous listFiles()/find loop incurred on every collision probe.
        val existingNames = mapDocumentChildren(folder) { it.name }.toHashSet()
        if (fileName !in existingNames) return fileName
        val fileNameWithoutExtension = documentDisplayName(fileName)
        val extension = documentExtension(fileName)
        for (i in 1..Int.MAX_VALUE) {
            val newFileName = if (extension.isNotEmpty()) {
                "$fileNameWithoutExtension ($i).${extension}"
            } else {
                "$fileNameWithoutExtension ($i)"
            }
            if (newFileName !in existingNames) return newFileName
        }
        return fileName
    }

    override suspend fun findFileInDirectory(
        directoryPath: UriPath,
        fileNameToFind: String,
    ): DocumentFile? {
        val parentUri = directoryPath.toUri()
        // Both branches return URIs built via DocumentsContract.buildDocumentUriUsingTree,
        // so the resulting DocumentFile must be a TreeDocumentFile. fromSingleUri here
        // would silently break listFiles()/createFile()/createDirectory() on the result —
        // the only reason the existing caller (SyncDebrisRepositoryImpl) doesn't notice
        // is that it only reads .uri off the returned DocumentFile.

        // Fast path: 1-row query for ExternalStorageProvider (~5ms vs ~2000ms full scan)
        queryChildDocumentDirect(parentUri, fileNameToFind)?.let {
            return documentFileWrapper.fromTreeUri(it)
        }
        // Fallback: full scan for other providers
        val parent = documentFileWrapper.getDocumentFileForSyncContentUri(directoryPath.value)
            ?: return null
        val childUri = firstChildMatching(parent) { row ->
            row.uri.takeIf { row.name == fileNameToFind }
        } ?: return null
        return documentFileWrapper.fromTreeUri(childUri)
    }

    override fun isPathInsecure(path: String): Boolean = path.contains("../")
            || APP_PRIVATE_DIR_REGEX.containsMatchIn(path)

    override fun isMalformedPathFromExternalApp(action: String?, path: String): Boolean {
        val isDataFromExternalApp = action != null &&
                (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE)
        if (!isDataFromExternalApp) return false

        return resolvedSharedPaths(path).any { isPathInsecure(it) }
    }

    /**
     * The concrete filesystem paths a shared `file://` [rawPath] can resolve to,
     * mirroring the resolver's percent-decoding and [File] canonicalization so an
     * encoded or non-canonical path cannot slip a private-dir reference past
     * [isPathInsecure].
     */
    private fun resolvedSharedPaths(rawPath: String): List<String> {
        val decoded = runCatching {
            URLDecoder.decode(rawPath.replace("+", "%2B"), Charsets.UTF_8.name())
        }.getOrDefault(rawPath).replace(" ", "")
        val filePath = decoded.removePrefix("file://")
        val canonicalPath = runCatching { File(filePath).canonicalPath }.getOrNull()

        return listOfNotNull(decoded, filePath, canonicalPath)
    }

    /**
     * Authoritative guard, independent of the caller: a `file://` [uri] whose resolved
     * (decoded, canonicalized) path is inside the app private dir, or a `content://` [uri] of the
     * app's own FileProvider that serves a file from the app private dir, must never be
     * materialized for upload, regardless of which share flow supplied it.
     */
    private fun resolvesIntoAppPrivateDir(uri: Uri): Boolean = when (uri.scheme) {
        "file" -> uri.path?.let { path ->
            val canonicalPath = runCatching { File(path).canonicalPath }.getOrNull()
            listOfNotNull(path, canonicalPath).any { isPathInsecure(it) }
        } ?: false

        "content" -> isAppFileProviderUri(uri) && isAppFileProviderUriInPrivateDir(uri)
        else -> false
    }

    /**
     * [ContentResolver] removes a `<userId>@` prefix from the authority before it finds the
     * provider, so the prefix must not prevent the match.
     */
    private fun isAppFileProviderUri(uri: Uri): Boolean =
        uri.authority?.substringAfterLast('@') ==
                context.packageName + FILE_PROVIDER_AUTHORITY_SUFFIX

    /**
     * The first path segment of [uri] is the root name from `filepaths.xml`. Every root other than
     * [FILE_PROVIDER_EXTERNAL_ROOTS] and [FILE_PROVIDER_CACHE_ROOT] is treated as the app private
     * dir, so that a root added to `filepaths.xml` later cannot expose the app private dir.
     */
    private fun isAppFileProviderUriInPrivateDir(uri: Uri): Boolean {
        val segments = uri.pathSegments
        return when (segments.firstOrNull()) {
            in FILE_PROVIDER_EXTERNAL_ROOTS -> false
            FILE_PROVIDER_CACHE_ROOT -> !isInUploadableCacheFolder(segments.drop(1))
            else -> true
        }
    }

    /**
     * Canonicalizes the path in the same way as FileProvider, so that `..` or an encoded separator
     * in [relativeSegments] cannot point the file outside a folder of [UPLOADABLE_CACHE_FOLDERS].
     */
    private fun isInUploadableCacheFolder(relativeSegments: List<String>): Boolean =
        UPLOADABLE_CACHE_FOLDERS.any { isInCacheFolder(relativeSegments, it) }

    private fun isInCacheFolder(relativeSegments: List<String>, folder: String): Boolean {
        val cacheDir = context.cacheDir ?: return false
        val canonicalPath = runCatching {
            File(cacheDir, relativeSegments.joinToString(File.separator)).canonicalPath
        }.getOrNull() ?: return false

        return runCatching { File(cacheDir, folder).canonicalPath }.getOrNull()
            ?.let { canonicalPath.startsWith(it + File.separator) } == true
    }

    override fun isUriInAppPrivateStorage(uri: Uri): Boolean =
        resolvesIntoAppPrivateDir(uri) || isExternalContentCopyUri(uri)

    /**
     * A copy of external content can be uploaded, but it must not be accepted again as content
     * that another app sends to MEGA, because only MEGA creates these copies.
     */
    private fun isExternalContentCopyUri(uri: Uri): Boolean {
        if (uri.scheme != "content" || !isAppFileProviderUri(uri)) return false
        val segments = uri.pathSegments
        return segments.firstOrNull() == FILE_PROVIDER_CACHE_ROOT &&
                isInCacheFolder(segments.drop(1), CacheFolderConstant.EXTERNAL_CONTENT_FOLDER)
    }

    override suspend fun getDocumentEntities(uris: List<Uri>): List<DocumentEntity> {
        return uris.filterNot {
            resolvesIntoAppPrivateDir(it).also { insecure ->
                if (insecure) Timber.w("Rejected shared uri resolving into app private dir")
            }
        }.mapNotNull { uri ->
            getDocumentFileFromUri(uri)?.let { doc ->
                // A content uri can resolve to a file path (MIUI raw uri, Samsung DATA column),
                // so `doc.uri` must also be checked against the app private dir.
                if (resolvesIntoAppPrivateDir(doc.uri)) {
                    Timber.w("Rejected shared uri whose file resolves into app private dir")
                    return@mapNotNull null
                }
                val (numFiles, numFolders) = if (doc.isDirectory) {
                    countChildrenByUri(doc.uri)
                } else 0 to 0
                documentFileMapper(
                    file = doc,
                    numFiles = numFiles,
                    numFolders = numFolders,
                ).let {
                    if (documentFileWrapper.isMIUIGalleryRawUri(uri)
                        || documentFileWrapper.isSamsungDeviceWithAndroidLessThanQ()
                    ) {
                        it.copy(uri = UriPath(uri.toString()))
                    } else {
                        it
                    }
                }
            } ?:
            // We cannot get DocumentFile from some special Uris, like HyperOS Security Share.
            // Try using content resolver to get the details.
            getFileNameFromContentResolver(uri)?.let { name ->
                DocumentEntity(
                    name = name,
                    size = getFileSizeFromContentResolver(uri) ?: 0,
                    lastModified = getLastModifiedFromContentResolver(uri),
                    uri = UriPath(uri.toString()),
                )
            }
        }
    }

    private fun getFileNameFromContentResolver(uri: Uri) = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.let { cursor ->
                cursor.use {
                    if (cursor.moveToFirst()) {
                        cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }
                            ?.let { cursor.getString(it) }
                    } else null
                }
            }
    }.onFailure { Timber.e(it, "Error getting file name from Uri $uri") }.getOrNull()

    private fun getFileSizeFromContentResolver(uri: Uri) = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.let { cursor ->
                cursor.use {
                    if (cursor.moveToFirst()) {
                        cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }
                            ?.let { cursor.getLong(it) }
                    } else null
                }
            }
    }.onFailure { Timber.e(it, "Error getting file size from Uri $uri") }.getOrNull()

    override fun getDocumentMetadataSync(uri: Uri): DocumentMetadata? =
        getDocumentFileFromUri(uri)?.let { doc ->
            DocumentMetadata(doc.name.orEmpty(), doc.isDirectory)
        } ?:
        // We cannot get DocumentFile from some special Uris, like HyperOS Security Share.
        // Try using content resolver to get the file name.
        getFileNameFromContentResolver(uri)?.let { name ->
            DocumentMetadata(name, false)
        }

    override fun getFolderChildUrisSync(uri: Uri): List<Uri> = runCatching {
        getDocumentFileFromUri(uri)
            ?.takeIf { it.isDirectory }
            ?.let { mapDocumentChildren(it) { row -> row.uri } }
            ?: emptyList()
    }.getOrDefault(emptyList())

    override fun getChildrenWithMetadataSync(parentUri: Uri): List<ChildMetadata>? = runCatching {
        val doc = getDocumentFileFromUri(parentUri) ?: return@runCatching null
        val toMeta = { row: ChildRow ->
            ChildMetadata(
                uri = row.uri.toString(),
                name = row.name,
                isFolder = row.isFolder,
                size = row.size,
                lastModified = row.lastModified,
                path = row.uri.path?.takeIf { row.uri.scheme == "file" }
                    ?: row.docId?.let { resolvePathFromDocumentId(it, parentUri) }
            )
        }
        // file:// URIs use java.io.File, which doesn't fail transiently — empty list
        // here means the directory really has no children.
        if (doc.uri.scheme == "file") {
            return@runCatching doc.listFiles().map { child ->
                toMeta(
                    ChildRow(
                        uri = child.uri,
                        name = child.name.orEmpty(),
                        mimeType = if (child.isDirectory) {
                            DocumentsContract.Document.MIME_TYPE_DIR
                        } else "",
                        size = child.length(),
                        lastModified = child.lastModified(),
                        isFolder = child.isDirectory,
                        docId = null,
                    )
                )
            }
        }
        // SAF: route directly through queryTreeChildren so a query failure
        // surfaces as null (not the empty list mapDocumentChildren would coalesce
        // to). null lets the C++ side return SCAN_INACCESSIBLE and retry instead
        // of treating a transient provider failure as "directory is empty" and
        // deleting every cached child.
        val children = queryTreeChildren(doc.uri, toMeta)
        if (children?.isEmpty() == true && doc.isDirectory && isUnreadableOnDisk(doc.uri, parentUri)) {
            Timber.w("getChildrenWithMetadataSync: $parentUri lists as empty but cannot be opened")
            return@runCatching null
        }
        children
    }.onFailure {
        Timber.e(it, "getChildrenWithMetadataSync FAILED for $parentUri — sync will stall")
    }.getOrNull()

    /**
     * Whether the directory of a SAF [documentUri] cannot be opened through its path.
     *
     * The provider lists a directory without read permission as empty with no error, and its
     * flags and stat() still report the directory as readable and writable. Only opening the
     * directory fails. The parent is checked too, because an app without storage access cannot
     * open any path, and then the result is not known.
     */
    private fun isUnreadableOnDisk(documentUri: Uri, parentUri: Uri): Boolean {
        val docId = if (DocumentsContract.isDocumentUri(context, documentUri)) {
            DocumentsContract.getDocumentId(documentUri)
        } else {
            DocumentsContract.getTreeDocumentId(documentUri)
        }
        val directory = resolvePathFromDocumentId(docId, parentUri)?.let(::File) ?: return false
        return directory.list() == null && directory.parentFile?.list() != null
    }


    /**
     * Iterates the children of [parent] and applies [transform] to each one.
     *
     * For SAF content URIs this issues a single `ContentResolver.query()` for all
     * children (1 IPC), instead of `DocumentFile.listFiles()` followed by per-child
     * property accesses (`1 + N * fields` IPCs).
     *
     * For `file://`-backed [DocumentFile]s (RawDocumentFile) it falls back to
     * [DocumentFile.listFiles] — those calls are pure `java.io.File` operations and
     * incur no IPC cost.
     */
    private inline fun <T> mapDocumentChildren(
        parent: DocumentFile,
        transform: (ChildRow) -> T?,
    ): List<T> {
        if (isFileUri(parent.uri)) {
            return parent.listFiles().mapNotNull { child ->
                transform(
                    ChildRow(
                        uri = child.uri,
                        name = child.name.orEmpty(),
                        mimeType = if (child.isDirectory) {
                            DocumentsContract.Document.MIME_TYPE_DIR
                        } else "",
                        size = child.length(),
                        lastModified = child.lastModified(),
                        isFolder = child.isDirectory,
                        docId = null,
                    )
                )
            }
        }
        return queryTreeChildren(parent.uri, transform) ?: emptyList()
    }

    /**
     * Runs a single `ContentResolver.query()` for the children of a SAF tree URI and
     * maps each row via [transform]. Returns null on failure.
     */
    private inline fun <T> queryTreeChildren(
        parentUri: Uri,
        transform: (ChildRow) -> T?,
    ): List<T>? = runCatching {
        // The sync root is a bare tree URI (no /document/ segment), so getDocumentId()
        // would throw IllegalArgumentException. Use getTreeDocumentId() in that case.
        val parentDocId = if (DocumentsContract.isDocumentUri(context, parentUri)) {
            DocumentsContract.getDocumentId(parentUri)
        } else {
            DocumentsContract.getTreeDocumentId(parentUri)
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            parentDocId
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)
            ?.use { cursor ->
                // Resolve column indices once — some OEM providers ignore projection order.
                val docIdCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val mtimeCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                buildList {
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(docIdCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        val mimeType = cursor.getString(mimeCol) ?: ""
                        val size = cursor.getLong(sizeCol)
                        val lastModified = cursor.getLong(mtimeCol)
                        val isFolder = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(parentUri, docId)
                        transform(
                            ChildRow(
                                uri = childUri,
                                name = name,
                                mimeType = mimeType,
                                size = size,
                                lastModified = lastModified,
                                isFolder = isFolder,
                                docId = docId,
                            )
                        )?.let(::add)
                    }
                }
            }
    }.onFailure {
        Timber.e(it, "queryTreeChildren failed for $parentUri")
    }.getOrNull()

    /**
     * Like [mapDocumentChildren] but stops at the first non-null [transform] result.
     * Use this for single-match lookups (find by name, exists, has-any-child) so we
     * don't enumerate the entire parent + allocate a List just to take the first hit.
     */
    private inline fun <T : Any> firstChildMatching(
        parent: DocumentFile,
        transform: (ChildRow) -> T?,
    ): T? {
        if (isFileUri(parent.uri)) {
            return parent.listFiles().firstNotNullOfOrNull { child ->
                transform(
                    ChildRow(
                        uri = child.uri,
                        name = child.name.orEmpty(),
                        mimeType = if (child.isDirectory) {
                            DocumentsContract.Document.MIME_TYPE_DIR
                        } else "",
                        size = child.length(),
                        lastModified = child.lastModified(),
                        isFolder = child.isDirectory,
                        docId = null,
                    )
                )
            }
        }
        return queryTreeChildFirst(parent.uri, transform)
    }

    /**
     * SAF-only counterpart to [queryTreeChildren]: walks the children cursor and
     * returns the first non-null [transform] result, breaking iteration immediately.
     * For large parents (e.g. `.debris/tmp` during finalize) this avoids paging
     * through every CursorWindow and saves the trailing list allocation.
     */
    private inline fun <T : Any> queryTreeChildFirst(
        parentUri: Uri,
        transform: (ChildRow) -> T?,
    ): T? = runCatching {
        val parentDocId = if (DocumentsContract.isDocumentUri(context, parentUri)) {
            DocumentsContract.getDocumentId(parentUri)
        } else {
            DocumentsContract.getTreeDocumentId(parentUri)
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            parentDocId
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)
            ?.use { cursor ->
                val docIdCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val mtimeCol =
                    cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(docIdCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    val mimeType = cursor.getString(mimeCol) ?: ""
                    val match = transform(
                        ChildRow(
                            uri = DocumentsContract.buildDocumentUriUsingTree(parentUri, docId),
                            name = name,
                            mimeType = mimeType,
                            size = cursor.getLong(sizeCol),
                            lastModified = cursor.getLong(mtimeCol),
                            isFolder = mimeType == DocumentsContract.Document.MIME_TYPE_DIR,
                            docId = docId,
                        )
                    )
                    if (match != null) return@use match
                }
                null
            }
    }.onFailure {
        Timber.e(it, "queryTreeChildFirst failed for $parentUri")
    }.getOrNull()

    /**
     * Locates a child of [parent] by case-insensitive name. Issues a single SAF
     * query (or `listFiles()` for `file://`) instead of an N-IPC scan. The returned
     * [DocumentFile] is a tree document so subsequent `createDirectory` /
     * `createFile` calls work correctly.
     */
    private fun findChildDocumentCaseInsensitive(
        parent: DocumentFile,
        name: String,
    ): DocumentFile? {
        if (isFileUri(parent.uri)) {
            return parent.listFiles()
                .firstOrNull { it.name.equals(name, ignoreCase = true) }
        }
        // SAF branch only: file:// already returned above. Going through the full
        // helper would route the file:// uri into DocumentFile.fromTreeUri below,
        // which is invalid — fromTreeUri is strictly for SAF tree URIs.
        val childUri = queryTreeChildFirst(parent.uri) { row ->
            row.uri.takeIf { row.name.equals(name, ignoreCase = true) }
        } ?: return null
        return DocumentFile.fromTreeUri(context, childUri)
    }

    /**
     * Resolves a DocumentsContract document ID to an absolute filesystem path.
     *
     * Only works for [EXTERNAL_STORAGE_AUTHORITY] (`com.android.externalstorage.documents`)
     * because those doc IDs have the documented format `"<storageId>:<relativePath>"`.
     * All other authorities return null and the C++ side falls back to [getExternalPathByUriSync].
     *
     * This is intentionally scoped to ExternalStorageProvider because sync roots are
     * always granted from that provider.
     */
    private fun resolvePathFromDocumentId(docId: String, parentUri: Uri): String? {
        if (parentUri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        val separator = docId.indexOf(':')
        if (separator < 0) return null
        val storageId = docId.substring(0, separator)
        val relativePath = docId.substring(separator + 1)
        return if (storageId == "primary") {
            "${Environment.getExternalStorageDirectory().absolutePath}/$relativePath"
        } else {
            "/storage/$storageId/$relativePath"
        }
    }

    /**
     * Whether [name] is safe to splice into a SAF document ID. Reject path separators,
     * NUL, dot-segments, and the empty string — each of these would silently change
     * which document the constructed ID resolves to.
     */
    private fun isSafeSafChildName(name: String): Boolean {
        if (name.isEmpty() || name == "." || name == "..") return false
        return name.none { it == '/' || it == '\\' }
    }

    /**
     * Fast single-child lookup for [EXTERNAL_STORAGE_AUTHORITY] tree URIs.
     *
     * Builds the child document URI directly from the parent document ID and
     * verifies it with a 1-row `ContentResolver.query()` (~5 ms) instead of
     * querying all siblings via [mapDocumentChildren] (~2 000 ms for 500+ files).
     *
     * Returns the child [Uri] if found, `null` if the authority is not
     * ExternalStorageProvider, the parent doc ID cannot be resolved, the child
     * name is unsafe to splice into a doc ID, or the child does not exist.
     */
    private fun queryChildDocumentDirect(parentUri: Uri, childName: String): Uri? {
        if (parentUri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        // Defense-in-depth: childName is concatenated into the SAF document ID, so any
        // path-traversal-ish character would silently shift which document we resolve
        // (e.g. "a/b" would query the document one level deeper). All current callers
        // pass single path components from the SDK sync engine, but validating here
        // protects future call sites and matches the implicit guarantee from the docs.
        if (!isSafeSafChildName(childName)) return null
        if (isDirectQuerySupported == false) return null
        val parentDocId = runCatching {
            if (DocumentsContract.isDocumentUri(context, parentUri))
                DocumentsContract.getDocumentId(parentUri)
            else
                DocumentsContract.getTreeDocumentId(parentUri)
        }.getOrNull() ?: return null

        val childDocId = "$parentDocId/$childName"
        val childUri = DocumentsContract.buildDocumentUriUsingTree(parentUri, childDocId)
        val exists = runCatching {
            context.contentResolver.query(
                childUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null, null, null
            )?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
        if (exists) {
            isDirectQuerySupported = true
            return childUri
        }
        return null
    }

    private fun getDocumentFileFromUri(uri: Uri): DocumentFile? =
        documentFileWrapper.fromUri(uri)

    private fun getDocumentFileFromUri(uri: Uri, existsCheck: Boolean): DocumentFile? =
        documentFileWrapper.fromUri(uri, existsCheck)

    @RequiresPermission(Manifest.permission.MANAGE_EXTERNAL_STORAGE)
    override suspend fun getFileFromUri(uri: Uri): File? {
        runCatching { getRealPathFromUri(context, uri) }
            .onFailure {
                Timber.e(it, "Failed to get real path from uri")
            }.getOrNull()?.let { path ->
                return File(path).takeIf { it.exists() }
            }
        return null
    }

    override fun getFileDescriptorSync(uriPath: UriPath, writePermission: Boolean) =
        runCatching {
            context.contentResolver.openFileDescriptor(
                uriPath.toUri(),
                if (writePermission) "rw" else "r"
            )
        }.onFailure {
            Timber.w(it, "Error getting file descriptor for $uriPath")
        }.getOrNull()

    override suspend fun getFileDescriptor(
        uriPath: UriPath,
        writePermission: Boolean,
    ) = getFileDescriptorSync(uriPath, writePermission)

    override suspend fun isRegularFile(uriPath: UriPath): Boolean {
        val uri = uriPath.toUri()
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return true
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use {
                OsConstants.S_ISREG(Os.fstat(it.fileDescriptor).st_mode)
            }
        }.onFailure {
            Timber.w(it, "Error checking the file type of $uriPath")
        }.getOrNull() ?: true
    }

    private fun getRealPathFromUri(context: Context, uri: Uri): String? {
        when {
            DocumentsContract.isDocumentUri(context, uri) -> {
                when (uri.authority) {
                    isExternalStorageUri() -> {
                        val docId = DocumentsContract.getDocumentId(uri)
                        val split = docId.split(":")
                        return Environment.getExternalStorageDirectory()
                            .toString() + "/" + split[1]
                    }

                    isDownloadDocumentUri() -> {
                        var id = DocumentsContract.getDocumentId(uri).orEmpty()
                        if (id.startsWith("raw:")) {
                            return id.substring(4)
                        } else if (id.startsWith("msf:")) {
                            id = id.split(":")[1]
                        }
                        val contentUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ContentUris.withAppendedId(
                                MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toLong()
                            )
                        } else {
                            ContentUris.withAppendedId(
                                "content://downloads/public_downloads".toUri(),
                                id.toLong()
                            )
                        }
                        return getDataColumn(context, contentUri, null, null)
                    }

                    isMediaDocumentUri() -> {
                        val docId = DocumentsContract.getDocumentId(uri)
                        val split = docId.split(":")
                        val contentUri = when (split[0]) {
                            "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                            else -> null
                        }
                        val selection = "_id=?"
                        val selectionArgs = arrayOf(split[1])
                        return getDataColumn(context, contentUri, selection, selectionArgs)
                    }
                }
            }

            "content".equals(uri.scheme, ignoreCase = true) -> {
                return getDataColumn(context, uri, null, null)
            }

            "file".equals(uri.scheme, ignoreCase = true) -> {
                return uri.path
            }
        }
        return null
    }

    override suspend fun getInputStream(uriPath: UriPath): InputStream? {
        return context.contentResolver.openInputStream(uriPath.toUri())
    }

    override suspend fun canReadUri(stringUri: String) =
        getDocumentFileFromUri(stringUri.toUri())?.canRead() == true

    override suspend fun canReadUri(uriPath: UriPath) =
        getDocumentFileFromUri(uriPath.toUri())?.canRead() == true

    override suspend fun canWriteUri(uriPath: UriPath) =
        getDocumentFileFromUri(uriPath.toUri())?.canWrite() == true

    override fun childFileExistsSync(parentFolder: UriPath, childName: String): Boolean {
        val parentUri = parentFolder.toUri()
        // Fast path: 1-row query for ExternalStorageProvider (~5ms vs ~2000ms full scan)
        queryChildDocumentDirect(parentUri, childName)?.let { return true }
        // Fallback: walk children for other providers; bail on first match.
        val parentDocumentFile = getDocumentFileFromUri(parentUri)
            ?.takeIf { it.isDirectory } ?: return false
        return firstChildMatching(parentDocumentFile) { row ->
            row.takeIf { it.name == childName }
        } != null
    }

    /**
     * Get Child File by name
     * @param parentFolder Parent folder
     * @param name Child file name
     */
    override fun getChildByName(parentFolder: UriPath, name: String): UriPath? {
        val uri = parentFolder.toUri()
        // Fast path: file:// URIs — single kernel stat(), no Binder IPC
        if (isFileUri(uri)) {
            val child = File(uri.path ?: return null, name)
            return if (child.exists()) UriPath(child.toUri().toString()) else null
        }
        // Fast path: 1-row query for ExternalStorageProvider (~5ms vs ~2000ms full scan)
        queryChildDocumentDirect(uri, name)?.let { return UriPath(it.toString()) }
        // Fallback: walk children for other providers; bail on first name match.
        val parentDocumentFile = getDocumentFileFromUri(uri) ?: return null
        return firstChildMatching(parentDocumentFile) { row ->
            if (row.name == name) UriPath(row.uri.toString()) else null
        }
    }

    override fun createChildFileSync(
        parentFolder: UriPath,
        childName: String,
        asFolder: Boolean,
    ): UriPath? {
        val parentDocumentFile = getDocumentFileFromUri(parentFolder.toUri())
        return when {
            parentDocumentFile?.isDirectory != true -> null
            asFolder -> parentDocumentFile.createDirectory(childName)
            else -> parentDocumentFile.createFile(getMimeTypeFromFileName(childName), childName)
        }?.let { documentFile ->
            if (documentFile.name != childName) {
                documentFile.renameTo(childName)
            }

            UriPath(documentFile.uri.toString())
        }
    }

    override fun deleteIfItIsAFileSync(uriPath: UriPath): Boolean {
        val documentFile = getDocumentFileFromUri(uriPath.toUri())
        return if (documentFile?.isFile == true) {
            documentFile.delete()
        } else {
            false
        }
    }

    override fun deleteIfItIsAnEmptyFolder(uriPath: UriPath): Boolean {
        val documentFile = getDocumentFileFromUri(uriPath.toUri())
        if (documentFile?.isDirectory != true) return false
        // Stop at the first child — we only need to know if any exist.
        val hasAnyChild = firstChildMatching(documentFile) { it } != null
        if (hasAnyChild) return false
        return documentFile.delete()
    }

    override fun setLastModifiedSync(uriPath: UriPath, newTime: Long): Boolean {
        // For content URIs, File(contentUriString).exists() always returns false — skip directly
        // to the ContentResolver update path and avoid the redundant system calls.
        return if (!uriPath.isPath()) {
            updateDocumentFileMTime(uriPath, newTime)
        } else {
            updateFileMTime(uriPath, newTime) || updateDocumentFileMTime(uriPath, newTime)
        }
    }

    private fun updateFileMTime(uriPath: UriPath, newTime: Long): Boolean =
        runCatching {
            setLastModifiedForFile(uriPath.value, newTime)
                ?: getExternalPathByUriSync(uriPath.value)?.let {
                    setLastModifiedForFile(it, newTime)
                }
        }.onFailure {
            Timber.e(it, "Failed to update file mtime")
        }.getOrDefault(false) == true

    private fun setLastModifiedForFile(path: String, newTime: Long) =
        File(path).takeIf { file -> file.exists() }?.setLastModified(newTime)

    private fun updateDocumentFileMTime(uriPath: UriPath, newTime: Long): Boolean {
        val contentValues = ContentValues().apply {
            put(DocumentsContract.Document.COLUMN_LAST_MODIFIED, newTime)
        }
        val updateResult = runCatching {
            context.contentResolver.update(
                uriPath.toUri(),
                contentValues,
                null,
                null
            )
        }.onFailure {
            Timber.e(it, "Failed to update document file mtime")
        }.getOrDefault(0)

        return updateResult > 0
    }

    override fun renameFileSync(uriPath: UriPath, newName: String): UriPath? =
        renameFileSync(getDocumentFileFromUri(uriPath.toUri(), existsCheck = false), newName)

    private fun renameFileSync(documentFile: DocumentFile?, newName: String): UriPath? {
        documentFile ?: return null
        val originalName = displayNameFromDocumentUri(documentFile.uri)
        if (!documentFile.renameTo(newName)) return null
        val actualName = displayNameFromDocumentUri(documentFile.uri)
        if (actualName == null || !isUniquifiedVariantOf(actualName, newName)) {
            return UriPath(documentFile.uri.toString())
        }
        // FileSystemProvider.renameDocument passes the requested name through
        // buildUniqueFile, whose File.exists() probe is case-insensitive on emulated
        // storage (FUSE/sdcardfs) and FAT/exFAT SD cards, and silently lands the file
        // as "name (1).ext" on any collision while renameTo still reports success.
        // For a case-only rename the collision can only be the source file itself
        // (case-variants cannot coexist on such filesystems), and the first attempt
        // has vacated the old name — so a single retry is guaranteed to apply the
        // exact requested casing. For any other collision the obstruction is a real
        // sibling that a retry cannot displace, so skip straight to rollback.
        val selfCollision = originalName?.equals(newName, ignoreCase = true) == true
        if (selfCollision) {
            Timber.d("Case-only rename to $newName was uniquified to $actualName; retrying")
            if (documentFile.renameTo(newName) &&
                displayNameFromDocumentUri(documentFile.uri) == newName
            ) {
                return UriPath(documentFile.uri.toString())
            }
        }
        // Restore the original name and report failure so the SDK applies its
        // collision handling (debris move / suffix fallbacks) to the true on-disk state.
        Timber.w("Rename to $newName is obstructed; restoring $originalName")
        originalName?.let { documentFile.renameTo(it) }
        return null
    }

    /**
     * Resolves the current display name of a document from its URI without IPC.
     *
     * Scoped to file URIs and [EXTERNAL_STORAGE_AUTHORITY] document IDs, which have the
     * documented format `"<storageId>:<relativePath>"`. Other authorities use opaque
     * document IDs, so this returns null and callers skip name verification for them.
     */
    private fun displayNameFromDocumentUri(uri: Uri?): String? = when {
        uri == null -> null
        isFileUri(uri) -> uri.lastPathSegment
        uri.authority == EXTERNAL_STORAGE_AUTHORITY ->
            uri.lastPathSegment?.substringAfter(':', "")
                ?.takeIf { it.isNotEmpty() }
                ?.substringAfterLast('/')

        else -> null
    }

    /**
     * Whether [actualName] is [requestedName] with a `" (N)"` counter inserted before the
     * extension — the transformation FileSystemProvider's buildUniqueFile applies when it
     * considers the requested name taken.
     */
    private fun isUniquifiedVariantOf(actualName: String, requestedName: String): Boolean {
        val dotIndex = requestedName.lastIndexOf('.')
        val base = if (dotIndex >= 0) requestedName.take(dotIndex) else requestedName
        val extension = if (dotIndex >= 0) requestedName.substring(dotIndex) else ""
        return Regex("${Regex.escape(base)} \\(\\d+\\)${Regex.escape(extension)}")
            .matches(actualName)
    }

    override fun renameFileOverwriteSync(
        uriPath: UriPath,
        parentUriPath: UriPath,
        newName: String,
        overwrite: Boolean,
    ): UriPath? {
        // Sync-flow caller has just operated on this file; skip the exists() Binder IPC.
        val documentFile = getDocumentFileFromUri(uriPath.toUri(), existsCheck = false)
            ?: return null

        if (!overwrite) {
            // SAF renameDocument returns failure on name collision, so the parent-side
            // findFile() pre-check is redundant. Skipping it avoids listing every child of
            // the source parent (e.g. .debris/tmp during a finalize burst), which is
            // O(N) IPC and was observed adding 20+ seconds per rename under contention.
            return renameFileSync(documentFile, newName)
        }

        val parentFile = getDocumentFileFromUri(parentUriPath.toUri(), existsCheck = false)
            ?: return null
        parentFile.findFile(newName)?.delete()
        return renameFileSync(documentFile, newName)
    }

    override fun moveDocumentSync(
        uriPath: UriPath,
        sourceParentUriPath: UriPath,
        targetParentUriPath: UriPath,
    ): UriPath? = runCatching {
        val movedUri = DocumentsContract.moveDocument(
            context.contentResolver,
            uriPath.toUri(),
            sourceParentUriPath.toUri(),
            targetParentUriPath.toUri(),
        ) ?: return@runCatching null
        UriPath(movedUri.toString())
    }.onFailure {
        // Provider may lack FLAG_SUPPORTS_MOVE, or the move may be cross-tree, etc.
        // The caller (AndroidFileSystemAccess::renamelocal) falls back to copy+delete.
        Timber.w(it, "moveDocumentSync failed; caller will fall back to copy+delete")
    }.getOrNull()

    private fun isMediaDocumentUri() = "com.android.providers.media.documents"

    private fun isDownloadDocumentUri() = "com.android.providers.downloads.documents"

    private fun isExternalStorageUri() = EXTERNAL_STORAGE_AUTHORITY

    private fun getMimeTypeFromFileName(fileName: String) =
        getMimeTypeFromExtension(fileName.substringAfterLast(".", ""))

    private fun getMimeTypeFromExtension(extension: String) =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"

    private fun getDataColumn(
        context: Context,
        uri: Uri?,
        selection: String?,
        selectionArgs: Array<String>?,
    ): String? {
        uri?.let {
            context.contentResolver.query(it, arrayOf(DATA), selection, selectionArgs, null)
        }?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(cursor.getColumnIndexOrThrow(DATA))
            }
        }
        return null
    }

    @SuppressLint("NewApi")
    override suspend fun getFileStorageTypeName(path: String?): FileStorageType {
        val filePath = path ?: return FileStorageType.Unknown
        // Check if the file is in the primary external storage (internal storage)
        val primaryExternalStorage = Environment.getExternalStorageDirectory()
        if (filePath.startsWith(primaryExternalStorage.absolutePath)) {
            return FileStorageType.Internal(deviceGateway.getDeviceModel())
        }
        // Check if the file is on an SD card (removable storage)
        val storageManager = context.getSystemService(StorageManager::class.java)
        storageManager.storageVolumes.forEach { volume ->
            if (volume.isRemovable) {
                // For Android R (API 30) and above, use volume.directory
                if (deviceGateway.getSdkVersionInt() >= Build.VERSION_CODES.R) {
                    volume.directory?.absolutePath?.let { volumePath ->
                        if (filePath.startsWith(volumePath)) {
                            return FileStorageType.SdCard
                        }
                    }
                } else {
                    volume.uuid?.let { uuid ->
                        val possiblePath = "/storage/$uuid"
                        if (filePath.startsWith(possiblePath)) {
                            return FileStorageType.SdCard
                        }
                    }
                    // Additional fallback
                    runCatching {
                        val getPathMethod = StorageVolume::class.java.getMethod("getPath")
                        val volumePath = getPathMethod.invoke(volume) as? String
                        if (volumePath != null && filePath.startsWith(volumePath)) {
                            return FileStorageType.SdCard
                        }
                    }
                }
            }
        }
        // Fallback for older devices: check common SD card paths
        val possibleSdPaths = arrayOf(
            Environment.getExternalStorageDirectory().path,
            "/storage/sdcard1",
            "/mnt/extSdCard",
            "/storage/extSdCard",
            "/storage/removable/sdcard1"
        )
        possibleSdPaths.forEach { path ->
            if (filePath.startsWith(path)) {
                return FileStorageType.SdCard
            }
        }
        return FileStorageType.Unknown
    }

    override suspend fun doesUriPathExist(uriPath: UriPath): Boolean =
        getDocumentFileFromUri(uriPath.toUri())?.exists() == true

    override suspend fun removePersistentPermission(uriPath: UriPath) {
        runCatching {
            val uri = getTreeUriFromDocumentUri(uriPath.value.toUri())
            uri?.let {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                Timber.d("Removed persisted permission for uriPath $uriPath and uri $uri")
            }
        }.onFailure {
            Timber.e("Failed to remove persisted permission for $uriPath $it")
        }
    }

    private fun getTreeUriFromDocumentUri(documentUri: Uri): Uri? {
        // "content://com.android.externalstorage.documents/tree/primary%3ADocuments/document/primary%3ADocuments"
        // needs to be converted to content://com.android.externalstorage.documents/tree/primary%3ADocuments
        if (DocumentsContract.isDocumentUri(context, documentUri)
            && DocumentsContract.isTreeUri(documentUri)
        ) {
            val treeDocumentId = DocumentsContract.getTreeDocumentId(documentUri)
            val authority = documentUri.authority
            if (authority != null && treeDocumentId != null) {
                return DocumentsContract.buildTreeDocumentUri(authority, treeDocumentId)
            }
        }
        // If it's not a document URI within a tree, or if components are missing,
        // return the original URI.
        return documentUri
    }

    override fun hasPersistedPermission(uri: Uri, writePermission: Boolean) =
        context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && (if (writePermission) it.isWritePermission else it.isReadPermission)
        }

    override fun takePersistablePermission(uri: Uri, writePermission: Boolean) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            if (writePermission) Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION else Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    @ExperimentalTime
    override suspend fun getLastModifiedTime(uriPath: UriPath) = withContext(Dispatchers.IO) {
        getLastModifiedTimeSync(uriPath)
    }

    @ExperimentalTime
    override fun getLastModifiedTimeSync(uriPath: UriPath) =
        if (uriPath.isPath()) {
            uriPath.value.let { path ->
                File(path).takeIf { file -> file.exists() }?.lastModified()?.takeIf { it > 0 }
                    ?: Files.readAttributes(Paths.get(path), BasicFileAttributes::class.java)
                        .lastModifiedTime().toMillis().takeIf { it > 0 }
            }
        } else {
            uriPath.toUri().let { uri ->
                getDocumentFileFromUri(uri)?.lastModified()?.takeIf { it > 0 }
                    ?: getLastModifiedFromContentResolver(uri).takeIf { it > 0 }
            }
        }?.let { Instant.fromEpochMilliseconds(it) }

    @ExperimentalTime
    override suspend fun getLastModifiedTimeForSyncContentUri(uriPath: UriPath) =
        documentFileWrapper.getDocumentFileForSyncContentUri(uriPath.value)?.lastModified()
            ?.takeIf { it > 0 }
            ?.let { Instant.fromEpochMilliseconds(it) }

    override fun createChildrenFilesSync(
        parentUri: UriPath,
        children: List<String>,
        createIfMissing: Boolean,
        lastAsFolder: Boolean,
    ): UriPath? {
        return createChildrenFiles(parentUri, children, createIfMissing, lastAsFolder).getOrElse {
            Timber.w(
                it.message,
                "Failed to create children files at $parentUri with children: $children"
            )
            null
        }
    }

    /**
     * Finds a direct child of the given parent document by name.
     *
     * Uses [queryChildDocumentDirect] for a fast 1-row query on ExternalStorageProvider,
     * falling back to [findChildDocumentCaseInsensitive] (single `ContentResolver.query`
     * for all siblings) for other providers.
     */
    private fun findChildDocumentByName(parent: DocumentFile, name: String): DocumentFile? {
        queryChildDocumentDirect(parent.uri, name)?.let {
            return DocumentFile.fromTreeUri(context, it)
        }
        if (isDirectQuerySupported == true) {
            return null
        }
        val fallbackDoc = findChildDocumentCaseInsensitive(parent, name)
        if (fallbackDoc != null && isDirectQuerySupported == null) {
            isDirectQuerySupported = false
        }
        return fallbackDoc
    }

    private fun createChildrenFiles(
        parentUri: UriPath,
        children: List<String>,
        createIfMissing: Boolean,
        lastAsFolder: Boolean,
    ): Result<UriPath> {
        if (children.isEmpty()) {
            return failure(Exception("Children list cannot be empty"))
        }

        if (children.any { it.isBlank() || it.contains("/") || it.contains("\\") }) {
            return failure(Exception("Invalid characters in path components"))
        }

        var currentDocument = getDocumentFileFromUri(parentUri.toUri())
            ?: return failure(Exception("Invalid parent URI or document not found"))

        if (!currentDocument.isDirectory) {
            return failure(Exception("Parent URI does not point to a directory"))
        }

        for ((index, name) in children.withIndex()) {
            val isLast = index == children.lastIndex
            val shouldBeDirectory = !isLast || lastAsFolder

            var nextDocument: DocumentFile?

            if (createIfMissing) {
                // Create directly
                nextDocument = try {
                    if (shouldBeDirectory) {
                        currentDocument.createDirectory(name)
                    } else {
                        val mimeType = getMimeTypeFromFileName(name)
                        currentDocument.createFile(mimeType, name)
                    }
                } catch (e: Exception) {
                    Timber.w(e, "Direct creation failed for '$name'")
                    null
                }

                // If the name does not match, delete and fall back to listFiles
                if (nextDocument != null && !nextDocument.name.equals(name, ignoreCase = true)) {
                    Timber.w("Created file '${nextDocument.name}' does not match expected name '$name'. Deleting it.")
                    try {
                        nextDocument.delete()
                    } catch (e: Exception) {
                        Timber.w(
                            e,
                            "Failed to delete incorrectly named document '${nextDocument.name}'"
                        )
                    }
                    nextDocument = null
                }

                // Find via single SAF query (1 IPC) instead of listFiles + per-name access.
                if (nextDocument == null) {
                    nextDocument = findChildDocumentByName(currentDocument, name)
                    if (nextDocument == null) {
                        return failure(Exception("Failed to create or locate '$name'"))
                    }
                }

                // Check type
                if (shouldBeDirectory && !nextDocument.isDirectory) {
                    return failure(Exception("Expected directory but found file: '$name'"))
                }
                if (!shouldBeDirectory && nextDocument.isDirectory) {
                    return failure(Exception("Expected file but found directory: '$name'"))
                }

            } else {
                nextDocument = findChildDocumentByName(currentDocument, name)
                    ?: return failure(Exception("Path component '$name' does not exist"))
            }

            currentDocument = nextDocument
        }

        return success(UriPath(currentDocument.uri.toString()))
    }

    override fun hasSuitableAppToOpenFile(mimeType: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply { type = mimeType }
        return runCatching {
            intent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }

    // A folder on no mounted volume (a removed SD card) has no uuid to ask about, so
    // allocatableBytes and allocateBytes use its usable space, the only figure there is.
    @SuppressLint("UsableSpace")
    override fun allocatableBytes(directory: File): Long = runCatching {
        val storageManager = context.getSystemService(StorageManager::class.java)
        storageManager.getAllocatableBytes(storageManager.getUuidForPath(directory))
    }.getOrElse { directory.usableSpace }

    @SuppressLint("UsableSpace")
    override fun allocateBytes(directory: File, bytes: Long): Long = runCatching {
        val storageManager = context.getSystemService(StorageManager::class.java)
        storageManager.allocateBytes(storageManager.getUuidForPath(directory), bytes)
        maxOf(bytes, directory.usableSpace)
    }.getOrElse { directory.usableSpace }

    /** Resets [isDirectQuerySupported] between unit tests. */
    internal fun resetDirectQuerySupportedCacheForTests() {
        isDirectQuerySupported = null
    }

    internal fun isDirectQuerySupportedForTests(): Boolean? = isDirectQuerySupported

    private companion object {
        @Volatile
        private var isDirectQuerySupported: Boolean? = null

        const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
        const val BYTE_ORDER_MARK = "\uFEFF"
        const val MODE_WRITE = "w"
        const val MODE_WRITE_TRUNCATE = "wt"
        const val DOWNLOAD_DIR = "MEGA Downloads"
        const val PHOTO_DIR = "MEGA Photos"
        const val OFFLINE_DIR = "MEGA Offline"
        const val LAT_LNG = "0/1,0/1,0/1000"
        const val REF_LAT_LNG = "0"
        const val TMP_FOLDER_NAME = "tmp"

        /**
         * Matches the app private dir of every user id and of the device-protected storage
         * (`/data/user_de`), so that a secondary user or a work profile is also matched.
         */
        @SuppressLint("SdCardPath")
        val APP_PRIVATE_DIR_REGEX =
            Regex("""/data/(?:data|user(?:_de)?/\d+)/mega\.privacy\.android\.app""")

        const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".providers.fileprovider"

        /**
         * Roots in `filepaths.xml` that point to the shared storage, not to the app private dir.
         */
        val FILE_PROVIDER_EXTERNAL_ROOTS =
            setOf("external", "external_files", "external_cache", "root")

        const val FILE_PROVIDER_CACHE_ROOT = "cache"

        /**
         * Cache folders from which internal flows upload files through the app FileProvider: the
         * QR code image, the scans and the copies of external content. The ML Kit output folder is
         * not included because its file names can be guessed. A scan is moved to a folder with a
         * random name before the upload, and each copy of external content is in a folder with a
         * random name.
         */
        val UPLOADABLE_CACHE_FOLDERS = listOf(
            CacheFolderConstant.QR_FOLDER,
            CacheFolderConstant.SCAN_UPLOAD_FOLDER,
            CacheFolderConstant.EXTERNAL_CONTENT_FOLDER,
        )
    }
}
