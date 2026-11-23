# CLAUDE.md

This file provides guidance to Claude Code when working in the `:shared:nodes` module.

> Module path: `:shared:nodes` · Build file: `shared/nodes/nodes.gradle.kts` · Namespace: `mega.privacy.android.shared.nodes`

## Overview
`:shared:nodes` holds the shared presentation-layer logic and Compose UI for rendering MEGA nodes (files and folders) that is reused across multiple feature modules (e.g. Cloud Drive, shares, search, file pickers). It owns the reusable building blocks for showing node lists/grids, headers, selection mode, sort options, thumbnails, and common node dialogs/bottom sheets, so individual features don't reimplement node display.

It also provides the mappers that turn domain `TypedNode`s into ready-to-render UI models, including icon, subtitle, and thumbnail resolution. It is a UI/presentation library — it depends on `:domain` and `:data` but contains no SDK access of its own.

## Architecture & Layout
Packages under `src/main/java/mega/privacy/android/shared/nodes/`:
- `components/` — Compose UI for node display: `NodesView`, `NodeListView`/`NodeListViewItem`, `NodeGridView`/`NodeGridViewItem`, `NodeViewWithHeader`, `NodeHeaderItem`, `NodeThumbnailView`, `NodeSelectionModeAppBar`, `NodeSkeletons`, `NodeLabelCircle`, `SortBottomSheet`, `UnverifiedContactShareBanner`. `components/previewdata/` holds `@Preview` data providers and `NodeUiItemFactory`.
- `mapper/` — domain→UI mappers (see Key Components).
- `model/` — UI state and item models plus `NodeHeaderItemViewModel`/`NodeHeaderItemUiState`.
- `paging/` — `NodeListPager` (offset paging over any `(PageRequest) -> NodePage` query, one worker
  coroutine, no scope of its own), `PagedNodes` (the loaded prefix + `PagedLoadState`, `hasMore`,
  `reconcileVersion`). The ViewModel owns the job: one pager per query key, cancelled and recreated
  on key change, and feeds the list's `onVisibleRangeChanged` and a retry tap into one
  `NodeListPagerInputs` passed to `run` (no pager field in the ViewModel, so a replaced pager
  cannot be addressed); `NodeListLoadError` and the list's own `NodeListLoadMoreError` row show a
  failed first page and a failed append, both calling `NodeListPagerInputs.retry()`; `ensureLoaded(index)` raises the demand
  immediately (no debounce) for a highlight search (a restored prefix is covered by `initialCount`
  instead); it passes `uiState.subscriptionCount` to `run` so re-reads wait while nobody watches.
  The pager counts nothing: a screen that shows a folder total reads it itself, once per
  `reconcileVersion`, with `GetFolderChildInfoUseCase`. Not Paging 3 on purpose: the shared node
  components, selection helpers and ViewModels work on a plain `List<TypedNodeItem>` the ViewModel
  owns, a node update needs the whole loaded prefix re-read atomically, and `reconcileVersion` keeps
  a selection stable across it; `PagingData` is UI-owned and opaque and invalidates around an anchor
  instead.
- `selection/` — multi-selection: `NodeSelectionState` (the id set) and `NodeSelection` / `rememberNodeSelection` (binds it to the items on screen: `selectedNodes`, `isAllSelected`, select-all that waits for chunk loading) / `rememberPagedNodeSelection(items, reconcileVersion)` (the paged variant for `NodeListPager` screens: select-all takes the rows loaded so far and later pages stay unselected, by decision; pruning runs on `reconcileVersion`, never on list equality), and `NodeIdSelection` / `rememberNodeIdSelection` (the id-only form for pickers that hand ids on). `NodeSelectionModeAppBar` takes an optional `total` for the paged "N of total selected" title, both numbers locale-formatted.
- `dialog/` — shared dialogs: new file (`dialog/newfile/`), new folder (`dialog/newfolder/`), `TakeDownDialog`, `DiscardScanWarningDialog`. The new-file/new-folder dialogs include their own ViewModel + UiState.
- `sheet/` — bottom sheets such as `PublicLinkAuthAlertBottomSheet`.
- `extension/` — `NodeIconExt` (node icon resolution helpers).

## Key Components
- **Mappers**: `NodeViewItemMapper` (converts `TypedNode` → UI item; built for thousands of items), `NodeSubtitleMapper`, `FileTypeIconMapper` (`@Singleton`, extension→icon), `NodeSortConfigurationUiMapper`, `NodeSourceTypeToSearchTargetMapper`.
- **Models**: `NodeViewItem`, `TypedNodeItem`, `NodeSubtitleText`, `NodeSortOption`, `SortOptionItem`, `NodeSourceTypeInt`.
- **State/ViewModels**: `NodeHeaderItemViewModel` (Hilt assisted-factory, exposes `StateFlow` via `asUiStateFlow`) with `NodeHeaderItemUiState`; `NodeSelectionState` (`@Stable` selection holder, retained per navigation entry via `retain`).
- **UI helpers**: `NodesView` / `NodeListView` / `NodeGridView` composables and `NodeThumbnailView`, used by feature modules to render node collections. `NodesView` optionally reports `onVisibleRangeChanged` (item indices on screen, header excluded) for paged callers.

## Module Dependencies
- Project deps: `:domain`, `:data`, `:navigation`, `:core:navigation-contract`, `:core:coroutine`, `:core:feature-flags`, `:core:formatter`, `:core:analytics:analytics-tracker`, `:resources:string-resources`, `:resources:icon-pack`; `:lint` (lintChecks) and the pre-built MEGA SDK.
- External: MEGA core-ui + core-ui-tokens, Compose BOM / Material3 / Navigation3 runtime, Coil3, MEGA analytics, kotlinx-serialization, Gson, DataStore preferences, Hilt navigation, Timber.

## Testing
Unit tests use JUnit 5 + Mockito + Turbine + Truth (test deps include `:core-test`, `:core-ui-test`, `:core:analytics:analytics-test`).
Run: `./gradlew shared:nodes:testDebugUnitTest`

## Notes & Gotchas
- "Shared" here means shared **presentation/UI** across feature modules — not domain logic. Use cases and repository interfaces belong in `:domain`; this module consumes them. Reusable node UI/mappers that more than one feature needs go here rather than in a single `:feature:*` module.
- Node items carry no selection; selection lives in `NodeSelectionState` (see `selection/`).
- This module does not touch the MEGA SDK directly — node data arrives as already-mapped `:domain` entities (`TypedNode`).
- `NodeListPagerTest` runs the pager in the test scope, not `backgroundScope`: with coroutines-test 1.11 `advanceUntilIdle()` stops once only background tasks remain, so a pager launched there never gets past its first page.
