package mega.privacy.android.feature.officeviewer.ooxml

import java.io.Closeable
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.URLDecoder
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Why an Office file cannot be read. Every failure of the readers on the content of a file is one
 * of these, so that a viewer can show a reason and never crashes on a bad file.
 */
internal sealed class OoxmlException(message: String, cause: Throwable? = null) :
    IOException(message, cause) {
    /** The file is not a zip archive, or the archive has no main document part. */
    class NotAPackage(detail: String, cause: Throwable? = null) :
        OoxmlException("Not an Office package: $detail", cause)

    /** The file is an OLE compound file: a password protected document or a legacy binary one. */
    class Encrypted : OoxmlException("Password protected or legacy binary Office file")

    class MissingPart(val part: String) : OoxmlException("Missing part $part")

    /** A limit of [PackageLimits] was exceeded, or the device does not have the memory for the content. */
    class TooLarge(val what: String, cause: Throwable? = null) : OoxmlException("Too large: $what", cause)

    /** The content of [part] (or of the file, when [part] is null) is damaged. */
    class Malformed(val part: String?, cause: Throwable? = null) :
        OoxmlException("Damaged content" + (part?.let { " in $it" }
            ?: "") + (cause?.let { ": ${it.javaClass.simpleName}: ${it.message}" } ?: ""), cause)
}

/**
 * Limits that stop a hostile or broken file from exhausting memory or time. Sizes are in bytes of
 * uncompressed data.
 *
 * @property maxPartBytes limit for a part that is read as a stream
 * @property maxInMemoryPartBytes limit for a part that is read into one byte array, a picture for example
 * @property maxXmlTreeBytes limit for a part that is read into an element tree
 * @property maxRatio highest allowed ratio of uncompressed to compressed size of a part, checked
 *   only above [ratioFloorBytes], because small repetitive parts compress very well
 */
internal data class PackageLimits(
    val maxEntries: Int = 20_000,
    val maxPartBytes: Long = 256L * 1024 * 1024,
    val maxInMemoryPartBytes: Long = 64L * 1024 * 1024,
    val maxXmlTreeBytes: Long = 48L * 1024 * 1024,
    val maxXmlNodes: Int = 1_000_000,
    val maxXmlDepth: Int = 256,
    val maxXmlAttributes: Int = 256,
    val maxTotalBytes: Long = 1024L * 1024 * 1024,
    val maxRatio: Int = 300,
    val ratioFloorBytes: Long = 4L * 1024 * 1024,
)

/**
 * Runs [block], which reads file content, and maps every unexpected failure to
 * [OoxmlException.Malformed]. [OoxmlException] and CancellationException are rethrown unchanged,
 * an interrupt becomes a CancellationException, and OutOfMemoryError becomes
 * [OoxmlException.TooLarge].
 */
internal inline fun <T> readingOoxml(part: String? = null, block: () -> T): T = try {
    block()
} catch (e: OoxmlException) {
    throw e
} catch (e: CancellationException) {
    throw e
} catch (e: InterruptedException) {
    throw CancellationException("Interrupted").apply { initCause(e) }
} catch (e: InterruptedIOException) {
    throw CancellationException("Interrupted").apply { initCause(e) }
} catch (e: Exception) {
    throw OoxmlException.Malformed(part, e)
} catch (e: StackOverflowError) {
    throw OoxmlException.Malformed(part, e)
} catch (e: OutOfMemoryError) {
    // The limits do not cover every allocation of the readers, so a file can still ask for more
    // memory than the device has. It is refused like a file over a limit, and the app continues.
    throw OoxmlException.TooLarge("memory", e)
}

/**
 * Stops long work when the thread was interrupted. Callers run parsing, layout and rendering in
 * `runInterruptible`, so that cancelling the coroutine ends the work at the next check.
 */
internal fun checkCancelled() {
    if (Thread.currentThread().isInterrupted) throw CancellationException("Interrupted")
}

/** One relationship of a part: a link by id to another part or to an external address. */
internal data class Relationship(
    val id: String,
    val type: String,
    val target: String,
    val isExternal: Boolean,
) {
    val typeName: String get() = type.substringAfterLast('/')
}

/**
 * An OPC package (DOCX, PPTX, XLSX) read in place from a zip file. Parts are opened as streams,
 * never extracted. Part names are absolute ("/ppt/slides/slide1.xml") and compared without case.
 * Parts can be read from more than one thread at the same time.
 */
internal class OoxmlPackage private constructor(
    private val zip: ZipFile,
    private val fileBytes: Long,
    val limits: PackageLimits,
) : Closeable {

    private val entries = HashMap<String, ZipEntry>().also { map ->
        for (entry in zip.entries()) {
            // Two entries with the same part name are refused, because the size checks could pass on one entry while the reader gets the bytes of the other.
            if (map.put(partName(entry.name), entry) != null) {
                throw OoxmlException.Malformed(entry.name, IllegalStateException("two entries with the same name"))
            }
        }
    }
    private val totalRead = AtomicLong()

    /** The most bytes read from each part so far. A part that is read again does not count again. */
    private val readOfPart = HashMap<String, Long>()
    private val relsCache = HashMap<String, List<Relationship>>()

    val mainPart: String =
        relationships("/").firstOrNull { it.typeName == "officeDocument" }
            ?.let { resolve("/", it.target) }
            ?.takeIf { hasPart(it) }
            ?: throw OoxmlException.NotAPackage("no main document part")

    /** Names of all parts, lowercase, with a leading slash. */
    val partNames: List<String> get() = entries.keys.toList()

    fun hasPart(part: String) = entries.containsKey(part.lowercase())

    fun open(part: String): InputStream = open(part, limits.maxPartBytes)

    private fun open(part: String, limit: Long): InputStream {
        val entry = entries[part.lowercase()] ?: throw OoxmlException.MissingPart(part)
        if (entry.size > limit) throw OoxmlException.TooLarge(part)
        val stream = try {
            zip.getInputStream(entry)
        } catch (e: IOException) {
            throw OoxmlException.Malformed(part, e)
        }
        // The sizes in the zip central directory can be false, so the bytes are counted while they are
        // read. The compressed size of a part cannot be larger than the file, so a larger value is
        // reduced to the file size.
        val compressed = entry.compressedSize.coerceIn(1, fileBytes.coerceAtLeast(1))
        val key = part.lowercase()
        return LimitedInputStream(
            stream,
            part,
            limit,
            compressed * limits.maxRatio,
            limits.ratioFloorBytes
        ) { count ->
            // maxTotalBytes limits the content of the package, not how often a viewer reads a slide or a picture again, so only the bytes past the largest earlier read of a part are counted.
            val added = synchronized(readOfPart) {
                val before = readOfPart[key] ?: 0L
                if (count > before) readOfPart[key] = count
                (count - before).coerceAtLeast(0L)
            }
            if (added > 0L && totalRead.addAndGet(added) > limits.maxTotalBytes) throw OoxmlException.TooLarge(
                "package content"
            )
        }
    }

    fun readBytes(part: String): ByteArray = readingOoxml(part) {
        open(part, limits.maxInMemoryPartBytes).use { it.readBytes() }
    }

    fun readXml(part: String): XmlNode = readingOoxml(part) {
        open(part, limits.maxXmlTreeBytes).use { XmlTree.parse(it, limits) }
    }

    fun readXmlOrNull(part: String?): XmlNode? = part?.takeIf { hasPart(it) }?.let { readXml(it) }

    /**
     * As [readXmlOrNull], but also returns null for a part whose XML is damaged. Use it for a part
     * that is not necessary to show the file, for example the theme.
     */
    fun readOptionalXml(part: String?): XmlNode? = try {
        readXmlOrNull(part)
    } catch (e: OoxmlException.Malformed) {
        null
    }

    /**
     * Relationships of [part]; "/" gives the package relationships. Damaged relationships of a
     * part are taken as none, so that the part leaves the rest of the document readable. Damaged
     * package relationships make the file unreadable.
     */
    fun relationships(part: String): List<Relationship> {
        val key = part.lowercase()
        synchronized(relsCache) { relsCache[key] }?.let { return it }
        val dir = part.substringBeforeLast('/', "")
        val name = part.substringAfterLast('/')
        val relsPart = "$dir/_rels/$name.rels"
        val read = if (!hasPart(relsPart)) {
            emptyList()
        } else {
            try {
                readXml(relsPart).children("Relationship").map {
                    Relationship(
                        id = it.attr("Id").orEmpty(),
                        type = it.attr("Type").orEmpty(),
                        target = it.attr("Target").orEmpty(),
                        isExternal = it.attr("TargetMode") == "External",
                    )
                }
            } catch (e: OoxmlException.Malformed) {
                if (part == "/") throw e
                emptyList()
            }
        }
        return synchronized(relsCache) { relsCache.getOrPut(key) { read } }
    }

    fun relationship(part: String, id: String?): Relationship? =
        id?.let { rid -> relationships(part).firstOrNull { it.id == rid } }

    /**
     * The part a relationship of [source] points to. It is null for an external target and for a
     * part that is not in the package, so that a missing secondary part (a picture, a footer, a
     * theme) leaves the rest of the document readable.
     */
    fun target(source: String, id: String?): String? {
        val rel = relationship(source, id) ?: return null
        if (rel.isExternal) return null
        return resolve(source, rel.target).takeIf { hasPart(it) }
    }

    fun targetByType(source: String, typeName: String): String? =
        relationships(source).firstOrNull { it.typeName == typeName && !it.isExternal }
            ?.let { resolve(source, it.target) }?.takeIf { hasPart(it) }

    fun resolve(source: String, target: String): String {
        val path = target.replace('\\', '/')
        if (path.startsWith("/")) return normalise(path)
        val dir = source.substringBeforeLast('/', "")
        return normalise("$dir/$path")
    }

    /** Each segment is decoded before it is compared with "." and "..", so that "%2E%2E" also moves to the parent directory. */
    private fun normalise(path: String): String {
        val out = ArrayDeque<String>()
        for (seg in path.split('/').map { decoded(it) }) {
            when (seg) {
                "", "." -> Unit
                ".." -> out.removeLastOrNull()
                else -> out.addLast(seg)
            }
        }
        return "/" + out.joinToString("/")
    }

    /** A path segment without its percent escapes. A segment with an escape that is not valid is taken as it is written. */
    private fun decoded(segment: String): String = try {
        URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8")
    } catch (e: IllegalArgumentException) {
        segment
    }

    override fun close() = zip.close()

    companion object {
        fun open(file: File, limits: PackageLimits = PackageLimits()): OoxmlPackage {
            try {
                file.inputStream().use { input ->
                    val head = ByteArray(4)
                    val n = input.read(head)
                    if (n == 4 && head[0] == 0xD0.toByte() && head[1] == 0xCF.toByte() && head[2] == 0x11.toByte() && head[3] == 0xE0.toByte()) {
                        throw OoxmlException.Encrypted()
                    }
                }
            } catch (e: OoxmlException) {
                throw e
            } catch (e: IOException) {
                throw OoxmlException.NotAPackage("cannot read the file", e)
            }
            // ZipFile reads the whole central directory when it opens, so the maxEntries check comes only after that read and cannot limit it.
            val zip = try {
                readingOoxml { ZipFile(file) }
            } catch (e: OoxmlException.Malformed) {
                throw OoxmlException.NotAPackage("not a zip archive", e)
            }
            try {
                if (zip.size() > limits.maxEntries) throw OoxmlException.TooLarge("${zip.size()} zip entries")
                return readingOoxml { OoxmlPackage(zip, file.length(), limits) }
            } catch (e: Throwable) {
                runCatching { zip.close() }
                throw e
            }
        }

        /** The name of a zip entry as a part name: lowercase, with a leading slash. */
        private fun partName(entryName: String): String = "/" + entryName.replace('\\', '/').lowercase()
    }
}

private class LimitedInputStream(
    input: InputStream,
    private val part: String,
    private val limit: Long,
    private val ratioLimit: Long,
    private val ratioFloor: Long,
    private val onRead: (count: Long) -> Unit,
) : FilterInputStream(input) {
    private var count = 0L
    override fun read(): Int = super.read().also { if (it >= 0) check(1) }
    override fun read(b: ByteArray, off: Int, len: Int): Int =
        super.read(b, off, len).also { if (it > 0) check(it) }

    /** Skipped bytes are inflated too, so they are read through [read] and counted against the limits. */
    override fun skip(n: Long): Long {
        if (n <= 0) return 0
        val buffer = ByteArray(minOf(n, SKIP_BUFFER_BYTES).toInt())
        var skipped = 0L
        while (skipped < n) {
            val read = read(buffer, 0, minOf(n - skipped, buffer.size.toLong()).toInt())
            if (read <= 0) break
            skipped += read
        }
        return skipped
    }

    private fun check(n: Int) {
        checkCancelled()
        count += n
        if (count > limit) throw OoxmlException.TooLarge(part)
        if (count > ratioFloor && count > ratioLimit) throw OoxmlException.TooLarge("$part (compression ratio)")
        onRead(count)
    }

    private companion object {
        const val SKIP_BUFFER_BYTES = 8192L
    }
}
