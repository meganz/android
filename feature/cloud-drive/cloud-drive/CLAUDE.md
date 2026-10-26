# CLAUDE.md

This file provides guidance to Claude Code when working in the `:feature:cloud-drive:cloud-drive` module.

> Module path: `:feature:cloud-drive:cloud-drive` · Build file: `feature/cloud-drive/cloud-drive/cloud-drive.gradle.kts` · Namespace: `mega.privacy.android.feature.clouddrive`

## Overview
Cloud Drive feature module providing the presentation layer for browsing and acting on MEGA nodes: the Cloud Drive browser, Rubbish Bin, Shares (incoming/outgoing/links), Offline files, Favourites, Search, Audio playback, and public Folder/File link handling. It also wires the "Drive/Sync" top-level navigation item.

This is a presentation-only module (Jetpack Compose + Navigation3). It contains no `data` or `domain` source folders — business logic comes from `:domain` and other shared/core modules via use cases injected into the ViewModels.

## Architecture & Layout
All code lives under `presentation/` (one package per screen), plus `di/` and `navigation/`:
- `presentation/{clouddrive, rubbishbin, shares, offline, favourites, search, audio, folderlink, filelink, publiclink, drivesync}/` — each feature area holds its `*ViewModel`, `*Screen`, `*ScreenDestination`, and a `model/` (UI state) and sometimes `view/` subpackage.
- `presentation/folderbrowser/` — the paged folder screen (`FolderBrowserViewModel` over `NodeListPager`, `FolderBrowserScreen`, `view/FolderBrowserContent`), shown by `CloudDriveScreenDestination` behind `FeatureFlagGate(ApiFeatures.NodeListPagination)` with `presentation/clouddrive/` as the disabled branch. The Screen and Content are deliberate copies of the Cloud Drive ones for the flag window: a fix to one must be mirrored in the other until the old stack is deleted. `presentation/drivesync/` follows the same pattern for the Drive tab: `DriveSyncScreen` hosts the paged root (`FolderBrowserViewModel` + `FolderBrowserContent`), `LegacyDriveSyncScreen` the chunked one, gated in `DriveSyncScreenDestination`; the Syncs tab is shared through `SyncsTab` so sync changes land in both. What differs between sources in the browser (`excludesHiddenNodes`, `showsContactVerification`, `allowsUpload`, `offersMediaDiscovery`, `showsContactVerificationBanner`) comes from the node source policies, never from a `NodeSourceType` comparison in the ViewModel or its state. The pages come from `GetNodeListPageUseCase`: a folder's children, or a search of the whole account when the source's `NodeSourcePolicy` has a `listCategory` (Favourites, Audio); at the invalid handle there is no folder preference key, so sort order and view type fall back to the global values.
- `presentation/search/` — one stateless `SearchScreen` over `SearchUiState`, driven by one of two ViewModels picked in `SearchScreenDestination` behind `FeatureFlagGate(ApiFeatures.SearchPagination)`: `SearchViewModel` pages results through `NodeListPager` over `SearchNodesPageUseCase` (one pager per search key; hidden nodes left out by the SDK for every source whose `NodeSourcePolicy` has `excludesHiddenNodes`), `LegacySearchViewModel` loads them in one capped `SearchUseCase` call. `SearchUiState.isPaged` switches the screen to the paged selection and list callbacks. Both build their query with `SearchParametersMapper` and their shell state with `SearchUiState.toShellState()`, so that the two flag states ask the same question; any other fix to one ViewModel must be mirrored in the other until the legacy one is deleted.
- `presentation/rubbishbin/` — two screens picked in `RubbishBinDestination` behind `FeatureFlagGate(ApiFeatures.RubbishBinPagination)`: `RubbishBinBrowserScreen` is a rubbish bin scaffold (root title, Empty action through `RubbishBinActionViewModel`) around `FolderBrowserContent`, driven by `FolderBrowserViewModel` with `NodeSourceType.RUBBISH_BIN`, so the rubbish bin root pages exactly like its subfolders do; `RubbishBinScreen` over `NewRubbishBinViewModel` is the chunked disabled branch, deleted with the flag.
- `presentation/favourites/` — two screens picked in `FavouritesScreenDestination` behind `FeatureFlagGate(ApiFeatures.CategoryBrowsePagination)`: `FavouritesBrowserScreen` is the Favourites scaffold around `FolderBrowserContent`, driven by `FolderBrowserViewModel` with `NodeSourceType.FAVOURITES` at `NodeId.Invalid`, so the favourites of the account page like a folder does; a favourite folder opens as a plain `CloudDriveNavKey`, never with the favourites source. `FavouritesScreen` over `FavouritesViewModel` is the one-call disabled branch, deleted with the flag.
- `presentation/audio/` — the same pair behind the same flag in `AudioScreenDestination`: `AudioBrowserScreen` around `FolderBrowserContent` with `NodeSourceType.AUDIO` at `NodeId.Invalid`, whose options sheet and selection actions use the AUDIO source; `AudioScreen` over `AudioViewModel` is the disabled branch and keeps its CLOUD_DRIVE options source until it is deleted with the flag.
- `presentation/folderlink/` — `FolderLinkViewModel` owns the session (login, decryption key, ads) and browses folders in place, so it does not reuse `FolderBrowserViewModel`; behind `ApiFeatures.FolderLinkPagination` it runs one `NodeListPager` per (folder, sort order) key over `GetFolderLinkChildrenPageUseCase`, with the flag off it reads the folder in one call. `FolderLinkUiState.isPaged` switches `FolderLinkScreen` to the paged selection and list callbacks.
- `presentation/search/mapper/` — presentation mappers for search filters, placeholders and query parameters.
- `di/` — Hilt module.
- `navigation/` — feature destination, deep link handler, nav item.

## Key Components
- **ViewModels**: `CloudDriveViewModel`, `NewRubbishBinViewModel`, `RubbishBinActionViewModel`, `IncomingSharesViewModel`, `OutgoingSharesViewModel`, `LinksViewModel`, `OpenPasswordLinkViewModel`, `OfflineViewModel`, `FavouritesViewModel`, `SearchViewModel`, `LegacySearchViewModel`, `AudioViewModel`, `FolderLinkViewModel`, `FileLinkViewModel`, `DriveSyncViewModel`.
- **Use Cases**: None defined here — injected from `:domain` and shared modules.
- **Repositories / Gateways / Data sources**: None — this module has no data/domain layer.
- **Navigation**: `CloudDriveFeatureDestination` (implements `FeatureDestination`, registers all screen entries into the Navigation3 graph), `CloudDriveDeepLinkHandler` + `PasswordLinkDeepLinkHandler` (`DeepLinkHandler`), `DriveSyncNavItem` (`MainNavItem`). Per-screen `*ScreenDestination.kt` files expose `NavKey`-based entry-provider extensions (e.g. `cloudDriveScreen`, `rubbishBin`, `shares`).
- **UI**: Compose screens — `CloudDriveScreen`, `RubbishBinScreen`, `RubbishBinBrowserScreen`, `SharesScreen`, `OfflineScreen`, `FavouritesScreen`, `FavouritesBrowserScreen`, `SearchScreen`, `AudioScreen`, `AudioBrowserScreen`, `FolderLinkScreen`, `FileLinkScreen`, `DriveSyncScreen`. Presentation mappers: `TypeFilterToSearchMapper`, `SearchPlaceholderMapper`, `SearchFilterStringMapper`.

## Module Dependencies
Convention plugins: `mega.android.library`, `mega.android.library.compose`, `mega.android.hilt`, plus Kotlin serialisation.

Project deps: `:domain`, `:navigation`, `:core:navigation-contract`, `:core:coroutine`, `:core:transfers`, `:core:formatter`, `:core:feature-flags`, `:core:analytics:analytics-tracker`, `:core:ui-components:node-components`, `:core:ui-components:shared-components`, `:shared:ads`, `:shared:nodes`, `:shared:search`, `:shared:account`, `:shared:transfers`, `:feature:transfers:transfers-snowflake-components`, `:feature:sync`, `:resources:string-resources`, `:resources:icon-pack`.

Notable external libs: MEGA core-ui & analytics, Compose BOM, Navigation3 (`navigation3.runtime`/`navigation3.ui`), Material3 adaptive navigation suite, Hilt navigation, compose-state-events, ML Kit document scanner, Timber. Also consumes the pre-built MEGA SDK (`preBuiltSdkDependency`).

## Testing
JUnit5 + Mockito + Turbine + Truth (see root `.claude/CLAUDE.md` for global conventions). Hilt test, Navigation testing, and `:core-test`/`:core-ui-test`/`analytics-test` are available.

Run: `./gradlew feature:cloud-drive:cloud-drive:testDebugUnitTest`

## Notes & Gotchas
- Navigation uses **Navigation3** (`NavKey` + `EntryProviderScope`), not Navigation Compose. New screens add a `*ScreenDestination.kt` entry-provider extension and register it in `CloudDriveFeatureDestination`.
- Cross-feature navigation targets come from `:navigation` `mega.privacy.android.navigation.destination.*` NavKeys (e.g. `FileLinkNavKey`, `OfflineNavKey`, `TransfersNavKey`); screens receive `NavigationHandler` and `TransferHandler` rather than navigating directly.
- This module exposes nothing app-side directly: `CloudDriveModule` multibinds `FeatureDestination`, `MainNavItem`, and `DeepLinkHandler` `@IntoSet` so the host app discovers screens, the nav item, and deep links automatically.
- Note the rubbish bin ViewModel is named `NewRubbishBinViewModel`.
- Lint: `CoroutineCreationDuringComposition` and `ComposeUnstableCollections` are disabled; `abortOnError = true`.
