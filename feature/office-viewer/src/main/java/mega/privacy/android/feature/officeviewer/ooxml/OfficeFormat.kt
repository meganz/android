package mega.privacy.android.feature.officeviewer.ooxml

/** The three kinds of Office file the viewer shows. */
internal enum class OfficeFormat {
    Document,
    Presentation,
    Workbook;

    companion object {
        /** The format for a file name by its extension, or null when the viewer does not show the file. */
        fun ofFileName(name: String): OfficeFormat? =
            when (name.substringAfterLast('.', "").lowercase()) {
                "docx", "docm" -> Document
                "pptx", "pptm", "ppsx" -> Presentation
                "xlsx", "xlsm" -> Workbook
                else -> null
            }
    }
}
