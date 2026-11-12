# CLAUDE.md

This file provides guidance to Claude Code when working in the `:feature:pdfviewer-snowflake-components` module.

> Module path: `:feature:pdfviewer-snowflake-components` · Build file: `feature/pdfviewer-snowflake-components/pdfviewer-snowflake-components.gradle.kts` · Namespace: `mega.privacy.android.feature.pdfviewer.components`

## Overview
The SnowFlake module of `:feature:pdfviewer`: the only place where the PDF viewer reads core-ui design tokens (`lib.mega.core.ui.tokens`) directly. Its single consumer is `:feature:pdfviewer` (the module path is the consumer's path plus `-snowflake-components`, which `ArchitecturePlugin` enforces).

## Key Components
- `PdfPageTextSelectionColors` — handle and highlight colours of the PDF text selection. A PDF page stays white in the dark theme, so the colours come from the light semantic tokens in both themes.

## Notes
- Put a value here only when it needs a token; everything else belongs in `:feature:pdfviewer`.
- Follow the SnowFlake rules in `feature/CLAUDE.md` and the global rules in the root `.claude/CLAUDE.md`.
