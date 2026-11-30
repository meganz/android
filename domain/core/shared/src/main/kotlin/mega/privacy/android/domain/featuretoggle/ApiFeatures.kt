package mega.privacy.android.domain.featuretoggle

import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.featureflag.ApiFeature

/**
 * Remote Api features
 *
 * @property experimentName Name of the AB test flag which we get from aPI team
 * @property description
 * @property defaultValue
 * @property checkRemote If true, the value will be checked from the remote server, if set to false we can toggle the flag as usual feature flag from the Settings in QA build
 * @property singleCheckPerRun If true, the remote value is fetched once based on the account
 * state at app startup, cached for the entire lifetime of the app process
 */
enum class ApiFeatures(
    override val experimentName: String,
    override val description: String,
    private val defaultValue: Boolean,
    override val checkRemote: Boolean = true,
    override val singleCheckPerRun: Boolean = false,
) : ApiFeature {

    /**
     * Opens the Compose versions screen instead of the legacy versions screen.
     */
    VersionsFileComposeUI(
        experimentName = "afver",
        description = "Open the Compose versions screen instead of the legacy one",
        defaultValue = false,
    ),

    /**
     * Prompt that asks the user to remove the system restriction that delays Camera Uploads.
     */
    BackgroundRestrictionPrompt(
        experimentName = "cubat",
        description = "Prompt to remove the battery restriction when Camera Uploads runs late",
        defaultValue = false,
    ),

    /**
     * Long-press selects text in the PDF viewer, and the selected text can be copied.
     */
    PdfViewerTextSelection(
        experimentName = "pdfts",
        description = "Enable text selection and copy in the PDF viewer",
        defaultValue = false,
    ),

    /**
     * Pinned items widget on the Home screen (server flag `ff_apini`)
     */
    PinnedHomeItems(
        experimentName = "apini",
        description = "Enable the Pinned items widget on the Home screen",
        defaultValue = false,
    ),

    /**
     * Migration tool: entry points that open the mobile-web import from another cloud service
     * (Add menu, empty Cloud Drive, onboarding).
     */
    MigrationTool(
        experimentName = "amgt",
        description = "Show the entry points to import files from another cloud service",
        defaultValue = false,
    ),

    /**
     * Single-activity chat room: chats open as a Compose destination in MegaActivity instead of
     * the legacy ChatActivity.
     */
    SingleActivityChatRoom(
        experimentName = "nchat",
        description = "Open chat rooms in the single-activity Compose chat room",
        defaultValue = false,
    ),

    /**
     * Sync and backup progress: the session behind the progress widget and screen (sync activity,
     * sync transfer store, stale-row reconciliation) and their view models.
     */
    SyncProgress(
        experimentName = "sprog",
        description = "Enable the sync and backup progress widget and screen",
        defaultValue = false,
    ),

    /**
     * Paged folder browsing: Cloud Drive folders open in FolderBrowserScreen, which loads
     * children page by page instead of the whole folder
     */
    NodeListPagination(
        experimentName = "acdpg",
        description = "Browse Cloud Drive folders page by page (FolderBrowserScreen)",
        defaultValue = false,
    ),

    /**
     * Paged search: search results load page by page instead of in one capped call
     */
    SearchPagination(
        experimentName = "ascpg",
        description = "Pagination in search screen",
        defaultValue = false,
    ),

    /**
     * Paged rubbish bin: the rubbish bin opens in RubbishBinBrowserScreen, which loads it page by
     * page instead of in chunks
     */
    RubbishBinPagination(
        experimentName = "arbpg",
        description = "Pagination in rubbish bin screen",
        defaultValue = false,
    ),

    /**
     * Paged folder link: a public folder loads page by page instead of in one call
     */
    FolderLinkPagination(
        experimentName = "aflpg",
        description = "Pagination in folder link screen",
        defaultValue = false,
    ),

    /**
     * Paged category browsing: Favourites and Audio open in the folder browser, which lists the
     * category page by page instead of in one call
     */
    CategoryBrowsePagination(
        experimentName = "acbpg",
        description = "Pagination in favourites and audio screens",
        defaultValue = false,
    ),

    /**
     * Reflects the state of an offline download while it is still running: the node is shown as
     * already available offline, and removing it from offline cancels its download.
     */
    OfflineDownloadInProgressState(
        "odip",
        "Show a node being downloaded for offline as already available offline and cancel its download when removing it",
        false,
    ),

    /**
     * Makes a sync's `.megaignore` editable from the app: exclusions staged while a sync is being
     * set up, and managed on an existing one.
     */
    SyncExclusions(
        experimentName = "syncx",
        description = "Enable sync exclusions",
        defaultValue = false,
    ),

    /**
     * WYSIWYG Markdown editing in the text editor: live styling while editing .md files,
     * formatting toolbar above the keyboard, and a live-preview/source toggle.
     */
    TextEditorWysiwyg(
        experimentName = "txrch",
        description = "Enable WYSIWYG Markdown editing in the text editor",
        defaultValue = false,
    ),

    /**
     * Enable Android credential manager
     */
    CredentialManager(
        experimentName = "andcm",
        description = "Feature flag for Android credential manager to prompt auto save password after signup",
        defaultValue = false,
    ),

    /**
     * Shuffle in the Video Player.
     * When enabled, a shuffle button appears in the playback controls and randomises the play
     * queue. Turning shuffle off restores the order the queue had before it was shuffled, and the
     * queue cannot be dragged into a new order while shuffle is on.
     */
    VideoPlayerShuffle(
        experimentName = "vpshf",
        description = "Enable shuffle in Video Player",
        defaultValue = false,
    ),

    /**
     * Video playback positions read from the database.
     * When enabled, the video player resumes from the `media_playback_info` table instead of the
     * legacy DataStore record. Writes always go to both stores, so the DataStore copy stays
     * current and turning this off is a real rollback.
     */
    VideoPlaybackFromDatabase(
        experimentName = "vpdb",
        description = "Read video playback positions from the database instead of DataStore",
        defaultValue = false,
    ),

    /**
     * Plays videos inline in the photo slideshow instead of skipping them
     */
    SlideshowVideoPlayback(
        experimentName = "aslvd",
        description = "Play videos inline in the photo slideshow",
        defaultValue = false,
    ),

    /**
     * Opens an album link with the autoplay parameter in the app and starts the slideshow
     */
    SlideshowAutoplayAlbumLink(
        experimentName = "aalap",
        description = "Open autoplay album links in the app and start the slideshow",
        defaultValue = false,
    ),

    /**
     * Enables Picture in Picture (PIP) in Video Player
     */
    VideoPlayerPictureInPicture(
        "vppip",
        "Enable Picture in Picture in Video Player",
        false,
    ),

    /**
     * Share & Manage link revamp
     */
    ShareLinkRevamp(
        "slink",
        "Enable the Share & Manage link revamp screens",
        false,
    ),

    /**
     * Enabled rewarded ads in public link screens. AND-21960
     */
    RewardedAds(
        "grads",
        "Enable rewarded ads in public links screen",
        false
    ),

    /**
     * Continuous document scanner (AND-22951).
     * When enabled, uses the custom continuous document scanner with real-time
     * boundary detection, auto-capture, and page-flip detection.
     * When disabled, the existing ML Kit Document Scanner is used.
     */
    ContinuousDocumentScanner(
        experimentName = "cscan",
        description = "Enable custom continuous document scanner",
        singleCheckPerRun = true,
        defaultValue = false
    ),

    /**
     * Call unlimited for pro users
     */
    CallUnlimitedProPlan(
        "chmon",
        "Call to stay unlimited when host with pro plan leaves",
        false
    ),

    /**
     * Enable Google ads with feature flag "ff_adse" or A/B test flag "ab_adse"
     */
    GoogleAdsFeatureFlag(
        "adse",
        "Enable Google Ads",
        false
    ),

    /**
     * Migration to mega app domain.
     */
    MegaDotAppDomain(
        "site",
        "Enable migration to mega app domain",
        false
    ),

    /**
     * Age Signal Check feature flag
     *
     * Controls whether the app checks the user's age signal to hide Stripe payment method
     * if the user is under the allowed age. When enabled, Stripe as a payment option
     * is not shown to users under age according to Google's Age Signals API.
     *
     * Default: false
     */
    AgeSignalsCheckEnabled(
        experimentName = "ages1",
        description = "Do not show Stripe payment method if it is under age",
        defaultValue = false
    ),

    /**
     * Enable Whats New feature dialog
     */
    WhatsNewFeatureDialog(
        experimentName = "wnfd",
        description = "Enable Whats New feature dialog",
        defaultValue = false
    ),

    /**
     * Audio Player Revamp feature flag.
     * When enabled, opens the revamped Audio Player (AudioPlayerActivityV2) instead of the legacy one.
     */
    AudioPlayerRevamp(
        experimentName = "aprv",
        description = "Open the revamped Audio Player instead of the legacy one",
        defaultValue = false
    ),

    /**
     * Second phase of the revamped audio player: gestures, per-file playback speed, the artwork
     * and queue animations, and the Compose mini player.
     *
     * Everything it covers runs inside the revamped player, so it only takes effect alongside
     * [AudioPlayerRevamp].
     */
    AudioPlayerPhaseTwo(
        experimentName = "apr2",
        description = "Enable the second phase of the revamped Audio Player",
        defaultValue = false,
    ),

    /**
     * On-device voice message transcription using Gemma via LiteRT-LM.
     */
    VoiceTranscription(
        experimentName = "vmtxt",
        description = "Enable on-device transcription of chat voice clip messages using Gemma",
        defaultValue = false,
    ),

    /**
     * Google Sign-In on the login screen (AND-23415).
     * When enabled, shows a "Sign in with Google" button on the login screen.
     * Resolved pre-login via getMiscFlags() (unauthenticated SDK call).
     */
    GoogleSignIn(
        experimentName = "gsign",
        description = "Enable Google Sign-In on login screen",
        singleCheckPerRun = true,
        defaultValue = false
    ),

    /**
     * Feature flag to control the migration of MyAccountUsageFragment to ComposeUI.
     */
    MyAccountUsageFragmentComposeUI(
        experimentName = "myusg",
        description = "Enable ComposeUI MyAccountUsageFragment",
        singleCheckPerRun = true,
        defaultValue = false,
    ),

    /**
     * Opens the edit profile screen built with Compose instead of the legacy EditProfileActivity.
     */
    EditProfileComposeUI(
        experimentName = "aedpr",
        description = "Enable the Compose implementation of the edit profile screen",
        defaultValue = false,
    ),

    /**
     * Show CSV (.csv/.tsv) files in the Compose text editor as a table (AND-25842).
     * When enabled, CSV files open in a grid in View mode and the grid is editable in Edit
     * mode. When disabled, CSV files behave as plain text.
     */
    TextEditorCsv(
        experimentName = "tecsv",
        description = "Show CSV files in the text editor as an editable table",
        singleCheckPerRun = true,
        defaultValue = false,
    ),

    /**
     * Show RTF (.rtf) files in the Compose text editor as a formatted document (AND-25990).
     * When enabled, RTF files open as a read-only formatted document in View mode. When
     * disabled, RTF files behave as plain text and show their markup.
     */
    TextEditorRtf(
        experimentName = "tertf",
        description = "Show RTF files in the text editor as a formatted document",
        singleCheckPerRun = true,
        defaultValue = false,
    ),

    /**
     * Subscription page discount design revamp (AND-23922 / DSN-3131).
     * When enabled, the upgrade screen shows the new "no-offer" design: a "Why go Pro?" card,
     * a current plan card with renewal/expiry date, a billing-period segmented control, and
     * per-plan buy buttons. When disabled, the existing upgrade screen is shown.
     */
    SubscriptionDiscountRevamp(
        experimentName = "subrv",
        description = "New subscription page design",
        defaultValue = false,
    ),

    /**
     * Customisable bottom navigation.
     * When enabled, users can choose which sections appear in the bottom navigation bar and in
     * what order via the Customise Navigation settings screen; the first item is the start screen.
     */
    CustomisableBottomNavigation(
        experimentName = "btnav",
        description = "Enable customisable bottom navigation",
        singleCheckPerRun = true,
        defaultValue = true,
    ),

    /**
     * Contact Compose UI (AND-24495).
     * When enabled, the contact surfaces (list, add, groups, info, invite, requests) render their
     * Compose implementations instead of the legacy Activities. Replaces the two former local
     * AppFeatures flags that separately gated the contact-info screen and the rest of the contacts UI.
     * Also gates the achievements overview surface (AND-24895): when enabled the migrated Compose
     * overview is shown, otherwise the legacy achievements Activity.
     */
    ContactComposeFeature(
        experimentName = "ccont",
        description = "Enable the Compose version of the contact screens",
        defaultValue = false,
    ),

    /**
     * Pinch-to-zoom on the media timeline (AND-23805).
     * When enabled, pinching the timeline grid steps the grid size between Compact, Default and
     * Large. When disabled, the gesture is not attached and the grid size is only changeable from
     * the grid-size menu.
     */
    TimelinePinchToZoom(
        experimentName = "atptz",
        description = "Enable pinch-to-zoom on the media timeline",
        defaultValue = false,
    ),

    /**
     * Redesigned duplicate items (name collision) screen, DSN-3304.
     */
    NameCollisionRedesign(
        "dupit",
        "Enable the redesigned duplicate items (name collision) screen",
        false,
    ),

    /**
     * Folder merge on the duplicate items (name collision) screen.
     * When enabled, "Merge folders" copies or moves the children of the source folder into the
     * destination folder and asks the user to resolve the file collisions inside them. When
     * disabled, the app sends the merge to the SDK, which creates a second folder with the same
     * name.
     */
    NameCollisionFolderMerge(
        experimentName = "dupmg",
        description = "Merge folders in client code when a folder name collision is resolved with merge",
        defaultValue = false,
    ),

    /**
     * Zip browser revamp.
     * When enabled, every zip browser entry point opens the revamped feature module destination
     * instead of ZipBrowserComposeActivity.
     */
    ZipBrowserRevamp(
        experimentName = "zipbr",
        description = "Open archives in the revamped zip browser",
        defaultValue = false,
    ),

    /**
     * Zip browser streaming. Needs [ZipBrowserRevamp].
     * When enabled, a cloud zip opens by reading only its directory and the entries that are
     * opened, instead of downloading the whole archive first.
     */
    ZipBrowserStreaming(
        experimentName = "zipst",
        description = "Browse cloud archives by reading only the parts that are opened",
        defaultValue = false,
    ),

    /**
     * Android Offline Mode Phase 1 (server flag `ff_aomp1`; the SDK strips the `ff_` prefix).
     * When enabled, Home stays usable without a connection instead of showing a full-screen
     * offline state.
     */
    OfflineModePhase1(
        experimentName = "aomp1",
        description = "Enable Offline Mode Phase 1",
        defaultValue = false,
    ),

    /**
     * Android Offline Mode Menus Phase 1 (server flag `ff_aomm1`; the SDK strips the `ff_`
     * prefix). When enabled, the navigation bar and the Menu keep the sections that work
     * without a connection reachable, instead of disabling their rows.
     */
    OfflineModeMenusPhase1(
        experimentName = "aomm1",
        description = "Enable Offline Mode Menus Phase 1",
        defaultValue = false,
    ),

    /**
     * Media preview floating toolbar (server flag `ff_ampft`; the SDK strips the `ff_` prefix).
     * When enabled, the media preview shows the new top app bar and the floating toolbar, and
     * the Move to Rubbish bin action moves the file in one tap and then shows an Undo option.
     */
    MediaPreviewFloatingToolbar(
        experimentName = "ampft",
        description = "Enable the floating toolbar in the media preview",
        defaultValue = false,
    ),

    /**
     * Batch rename. When enabled, the Rename action of the selection mode also shows when more
     * than one node is selected, and opens the batch rename dialog.
     */
    BatchRenameNodes(
        experimentName = "btren",
        description = "Rename more than one file or folder at the same time",
        defaultValue = false,
    ),

    /**
     * Zero-tap sign-in with the Android Restore Credentials API: the app stores a restore key
     * after login and uses it to sign the user in again silently after a device restore.
     */
    RestoreCredentials(
        experimentName = "andrc",
        description = "Enable zero-tap sign-in after a device restore using restore credentials",
        defaultValue = false,
    ),

    /**
     * Opens the chat shared files screen built with Compose instead of the legacy one.
     */
    ChatSharedFilesCompose(
        experimentName = "chsh",
        description = "Enable the Compose version of the chat shared files screen",
        defaultValue = false,
    ),

    /**
     * Opens the meeting pre-call screens (create, join and join as guest) as Compose destinations
     * in the single activity instead of in the legacy meeting activity.
     */
    MeetingComposeFeature(
        experimentName = "nmeet",
        description = "Enable the Compose meeting pre-call screens in the single activity",
        defaultValue = false,
    ),

    /**
     * Opens the settings screens built with Compose instead of the legacy settings Activity.
     */
    SettingsComposeUI(
        experimentName = "anset",
        description = "Enable the Compose implementation of the settings screens",
        defaultValue = false,
    ),

    /**
     * The Incoming shares, Outgoing shares and Links tabs use one stored sort order, the Shared
     * Items order, which is separate from the Cloud Drive order. The incoming shares order becomes
     * the Shared Items order, so that users keep the order that they selected for incoming shares.
     * This applies to both sorting preferences, Per folder and Same for all (see
     * MonitorSharedItemsSortOrderUseCase).
     */
    SharedItemsSortOrder(
        experimentName = "asho",
        description = "Use one sort order for the Incoming shares, Outgoing shares and Links tabs",
        defaultValue = false,
    ),

    /**
     * Shows MEGA in the Android "Open with" chooser for images. The app enables or disables the
     * image activity-alias from this flag, so that the entry can be rolled out to a percentage of
     * users and withdrawn without a release.
     */
    ExternalImageOpen(
        experimentName = "eximg",
        description = "Show MEGA in the Open with chooser for images",
        defaultValue = false,
    ),

    /**
     * Shows MEGA in the Android "Open with" chooser for MP4, MOV, MKV, WebM, 3GP and AVI videos. The
     * app enables or disables the video activity-alias from this flag, so that the entry can be
     * rolled out to a percentage of users and withdrawn without a release.
     */
    ExternalVideoOpen(
        experimentName = "exvid",
        description = "Show MEGA in the Open with chooser for videos",
        defaultValue = false,
    ),

    /**
     * Shows MEGA in the Android "Open with" chooser for MP3 files. The app enables or disables the
     * audio activity-alias from this flag, so that the entry can be rolled out to a percentage of
     * users and withdrawn without a release. The alias is enabled only when [AudioPlayerRevamp] is
     * also enabled, because the file opens in the revamped audio player.
     */
    ExternalAudioOpen(
        experimentName = "exaud",
        description = "Show MEGA in the Open with chooser for MP3 files",
        defaultValue = false,
    ),

    /**
     * Registers calls with the Android system through Jetpack core-telecom, so that the system
     * shows them like other calls and Bluetooth and wearable devices can control them.
     */
    SystemCallIntegration(
        experimentName = "atele",
        description = "Register calls with the Android system call integration",
        defaultValue = false,
    ),

    /**
     * Derives the call audio session, the ringback and the incoming call alert stop from the call
     * state in one owner, so that screens do not start or stop the call audio.
     */
    CallAudioOwner(
        experimentName = "cadio",
        description = "Derive the call audio from the call state in one owner",
        defaultValue = false,
    ),

    /**
     * Opens the Compose media discovery screen from folder links instead of the legacy media discovery Activity.
     */
    FolderLinkMediaDiscovery(
        experimentName = "amedi",
        description = "Open the Compose media discovery screen from folder links",
        defaultValue = false,
    ),

    /**
     * Opens Word, Excel and PowerPoint files (.docx, .xlsx, .pptx) in the Office viewer. When it
     * is off, these files open in another app.
     */
    OfficeViewer(
        experimentName = "offvw",
        description = "Open Word, Excel and PowerPoint files in the Office viewer",
        defaultValue = false,
        singleCheckPerRun = true,
    ),

    /**
     * Shows the mini audio player on the screens that are outside the home tabs and that have
     * the `withMiniAudioPlayer` metadata.
     */
    MiniAudioPlayerOnAllScreens(
        experimentName = "ampas",
        description = "Show the audio mini player on the screens that do not show it yet",
        defaultValue = false,
    );

    companion object : FeatureFlagValueProvider {
        override suspend fun isEnabled(feature: Feature) =
            entries.firstOrNull { it == feature }?.defaultValue

        override val priority: FeatureFlagValuePriority = FeatureFlagValuePriority.Default
    }
}
