package mega.privacy.android.feature.officeviewer.ooxml

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OoxmlPackageTest {

    @Test
    fun `test that open reads the main part of a package`() {
        val file = packageOf(MAIN to "<document><body/></document>")

        OoxmlPackage.open(file).use { pkg ->
            assertThat(pkg.mainPart).isEqualTo("/word/document.xml")
            assertThat(pkg.readXml(pkg.mainPart).name).isEqualTo("document")
        }
    }

    @Test
    fun `test that open throws NotAPackage when the file is not a zip`() {
        val file = tempFile().apply { writeText("plain text, not a zip archive") }

        assertThrows<OoxmlException.NotAPackage> { OoxmlPackage.open(file) }
    }

    @Test
    fun `test that open throws NotAPackage when the zip has no main document part`() {
        val file = zipOf("other.xml" to "<a/>".toByteArray())

        assertThrows<OoxmlException.NotAPackage> { OoxmlPackage.open(file) }
    }

    @Test
    fun `test that open throws Encrypted when the file is an OLE compound file`() {
        val file = tempFile().apply { writeBytes(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())) }

        assertThrows<OoxmlException.Encrypted> { OoxmlPackage.open(file) }
    }

    @Test
    fun `test that open throws TooLarge when the zip has more entries than the limit`() {
        val file = packageOf(MAIN to "<document/>", "a.xml" to "<a/>", "b.xml" to "<b/>")

        assertThrows<OoxmlException.TooLarge> { OoxmlPackage.open(file, PackageLimits(maxEntries = 3)) }
    }

    @Test
    fun `test that readXml throws MissingPart when the part is not in the package`() {
        val file = packageOf(MAIN to "<document/>")

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.MissingPart> { pkg.readXml("/word/styles.xml") }
        }
    }

    @Test
    fun `test that target is null when the relationship points to a part that is not in the package`() {
        val rels = """<Relationships><Relationship Id="rId1" Type="x/footer" Target="footer1.xml"/></Relationships>"""
        val file = packageOf(MAIN to "<document/>", "word/_rels/document.xml.rels" to rels)

        OoxmlPackage.open(file).use { pkg ->
            assertThat(pkg.target(pkg.mainPart, "rId1")).isNull()
            assertThat(pkg.targetByType(pkg.mainPart, "footer")).isNull()
        }
    }

    @Test
    fun `test that target is null when the relationship is external`() {
        val rels = """<Relationships><Relationship Id="rId1" Type="x/image" Target="file:///etc/passwd" TargetMode="External"/></Relationships>"""
        val file = packageOf(MAIN to "<document/>", "word/_rels/document.xml.rels" to rels)

        OoxmlPackage.open(file).use { pkg -> assertThat(pkg.target(pkg.mainPart, "rId1")).isNull() }
    }

    @Test
    fun `test that resolve keeps a target with parent segments inside the package`() {
        val file = packageOf(MAIN to "<document/>")

        OoxmlPackage.open(file).use { pkg ->
            assertThat(pkg.resolve("/word/document.xml", "../../../../etc/passwd")).isEqualTo("/etc/passwd")
        }
    }

    @Test
    fun `test that readXml throws Malformed when the part is not well formed`() {
        val file = packageOf(MAIN to "<document><body></document>")

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.Malformed> { pkg.readXml(pkg.mainPart) }
        }
    }

    @Test
    fun `test that readXml throws Malformed when the part has a DOCTYPE`() {
        val secret = tempFile().apply { writeText("SECRET-CONTENT") }
        val xml = """<?xml version="1.0"?><!DOCTYPE d [<!ENTITY x SYSTEM "${secret.toURI()}">]><document><t>&x;</t></document>"""
        val file = packageOf(MAIN to xml)

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.Malformed> { pkg.readXml(pkg.mainPart) }
        }
    }

    @Test
    fun `test that readXml throws TooLarge when elements nest deeper than the limit`() {
        val file = packageOf(MAIN to "<a>".repeat(300) + "</a>".repeat(300))

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.readXml(pkg.mainPart) }
        }
    }

    @Test
    fun `test that readXml throws TooLarge when the part has more elements than the limit`() {
        val file = packageOf(MAIN to "<a>" + "<b/>".repeat(50) + "</a>")

        OoxmlPackage.open(file, PackageLimits(maxXmlNodes = 20)).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.readXml(pkg.mainPart) }
        }
    }

    @Test
    fun `test that open throws TooLarge when the part is larger than the limit`() {
        val file = packageOf(MAIN to "<document/>", "word/media/image1.bin" to "x".repeat(5_000))

        OoxmlPackage.open(file, PackageLimits(maxPartBytes = 1_000)).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.open("/word/media/image1.bin") }
        }
    }

    @Test
    fun `test that readBytes throws TooLarge when a part compresses better than the ratio limit`() {
        // 8 MB of zeros compress to a few kilobytes, as a zip bomb does.
        val file = zipOf(*basePackage(MAIN to "<document/>"), "word/media/bomb.bin" to ByteArray(8 * 1024 * 1024))

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.readBytes("/word/media/bomb.bin") }
        }
    }

    @Test
    fun `test that readBytes throws TooLarge when the zip directory gives a false compressed size`() {
        // The directory says the 8 MB of zeros take almost 2 GB compressed, which would allow any ratio.
        val file = zipOf(*basePackage(MAIN to "<document/>"), "word/media/bomb.bin" to ByteArray(8 * 1024 * 1024))
        setCompressedSize(file, "word/media/bomb.bin", 0x7FFFFF00)

        OoxmlPackage.open(file).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.readBytes("/word/media/bomb.bin") }
        }
    }

    @Test
    fun `test that open throws Malformed when two entries have the same part name`() {
        val file = zipOf(*basePackage(MAIN to "<document/>"), "word/media/a.png" to byteArrayOf(1), "WORD/media/A.png" to byteArrayOf(2))

        assertThrows<OoxmlException.Malformed> { OoxmlPackage.open(file) }
    }

    @Test
    fun `test that open throws NotAPackage when the main part relationship points to a missing part`() {
        val file = zipOf("_rels/.rels" to ROOT_RELS.toByteArray())

        assertThrows<OoxmlException.NotAPackage> { OoxmlPackage.open(file) }
    }

    @Test
    fun `test that readBytes throws TooLarge when the part is larger than the limit for one array`() {
        val file = packageOf(MAIN to "<document/>", "word/media/image1.bin" to "x".repeat(5_000))

        OoxmlPackage.open(file, PackageLimits(maxInMemoryPartBytes = 1_000)).use { pkg ->
            assertThrows<OoxmlException.TooLarge> { pkg.readBytes("/word/media/image1.bin") }
        }
    }

    @Test
    fun `test that open counts skipped bytes against the total limit`() {
        val file = packageOf(MAIN to "<document/>", "word/media/image1.bin" to "x".repeat(5_000))

        OoxmlPackage.open(file, PackageLimits(maxTotalBytes = 1_000)).use { pkg ->
            pkg.open("/word/media/image1.bin").use { stream ->
                assertThrows<OoxmlException.TooLarge> { stream.skip(4_000) }
            }
        }
    }

    @Test
    fun `test that target is null when the relationships of a part are damaged`() {
        val file = packageOf(MAIN to "<document/>", "word/_rels/document.xml.rels" to "<Relationships><Relationship")

        OoxmlPackage.open(file).use { pkg -> assertThat(pkg.target(pkg.mainPart, "rId1")).isNull() }
    }

    @Test
    fun `test that readBytes throws TooLarge when the package content read passes the total limit`() {
        val file = packageOf(MAIN to "<document/>", "a.bin" to "x".repeat(600), "b.bin" to "y".repeat(600))

        OoxmlPackage.open(file, PackageLimits(maxTotalBytes = 1_000)).use { pkg ->
            pkg.readBytes("/a.bin")

            assertThrows<OoxmlException.TooLarge> { pkg.readBytes("/b.bin") }
        }
    }

    @Test
    fun `test that readXml stops with a cancellation when the thread is interrupted`() {
        val file = packageOf(MAIN to "<a>" + "<b/>".repeat(5_000) + "</a>")

        OoxmlPackage.open(file).use { pkg ->
            Thread.currentThread().interrupt()
            try {
                assertThrows<CancellationException> { pkg.readXml(pkg.mainPart) }
            } finally {
                Thread.interrupted()
            }
        }
    }

    private fun basePackage(vararg parts: Pair<String, String>): Array<Pair<String, ByteArray>> = arrayOf(
        "_rels/.rels" to ROOT_RELS.toByteArray(),
        *parts.map { it.first to it.second.toByteArray() }.toTypedArray(),
    )

    private fun packageOf(vararg parts: Pair<String, String>): File = zipOf(*basePackage(*parts))

    private fun zipOf(vararg parts: Pair<String, ByteArray>): File {
        val file = tempFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, data) in parts) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return file
    }

    /** Writes [size] as the compressed size of [name] in the central directory of the zip [file]. */
    private fun setCompressedSize(file: File, name: String, size: Int) {
        val bytes = file.readBytes()
        val nameBytes = name.toByteArray()
        var i = 0
        while (i < bytes.size - 46) {
            val isDirectoryEntry = bytes[i] == 0x50.toByte() && bytes[i + 1] == 0x4B.toByte() && bytes[i + 2] == 0x01.toByte() && bytes[i + 3] == 0x02.toByte()
            val nameLength = (bytes[i + 28].toInt() and 0xFF) or ((bytes[i + 29].toInt() and 0xFF) shl 8)
            if (isDirectoryEntry && nameLength == nameBytes.size && bytes.copyOfRange(i + 46, i + 46 + nameLength).contentEquals(nameBytes)) {
                for (b in 0 until 4) bytes[i + 20 + b] = (size ushr (8 * b)).toByte()
                file.writeBytes(bytes)
                return
            }
            i++
        }
        error("no directory entry for $name")
    }

    private fun tempFile(): File = File.createTempFile("ooxml", ".bin").apply { deleteOnExit() }

    private companion object {
        const val MAIN = "word/document.xml"
        const val ROOT_RELS =
            """<Relationships><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""
    }
}
