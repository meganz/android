package mega.privacy.android.icon.pack

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Interface defining the structure for the icon pack.
 * This interface should be implemented by the generated IconPack object.
 *
 * Developers should add the icon properties they need to this interface.
 * The generator will read this interface and create the implementation.
 * Once the icon is added to this interface, just build the icon-pack module and `IconPack` will be updated.
 *
 * The structure follows the pattern: Size -> Weight -> Style -> IconName
 * Where:
 * - Size: Small, Medium
 * - Weight: Regular, Thin
 * - Style: Outline, Solid
 * - IconName: The actual icon name (e.g., Check, ArrowUp, etc.)
 *
 * You can define multiple combinations for the same icon by creating
 * different object hierarchies in the interface.
 */
interface IconPackInterface {
    /**
     * small
     */
    interface Small {
        /**
         * small_regular
         */
        interface Regular {
            /**
             * small_regular_outline
             */
            interface Outline {}

            /**
             * small_regular_solid
             */
            interface Solid {}
        }

        /**
         * small_thin
         */
        interface Thin {
            /**
             * small_thin_outline
             */
            interface Outline {
                val Grid9: ImageVector
                val Square: ImageVector
                val TransferError: ImageVector
                val TransferWarning: ImageVector
                val TransferPause: ImageVector
                val TransferCheckCircle: ImageVector
                val ArrowUp: ImageVector
                val ArrowDown: ImageVector
                val QueueLine: ImageVector
                val Grid4: ImageVector
                val ListSmall: ImageVector
                val Image01: ImageVector
                val Squares4: ImageVector
                val ChevronDown: ImageVector
                val ChevronUp: ImageVector
                val Image04: ImageVector
                val Check: ImageVector
                val Film: ImageVector
                val Heart: ImageVector
                val ArrowDownCircle: ImageVector
                val MessageChatCircle: ImageVector
                val ClockRotate: ImageVector
                val Music: ImageVector
                val Waveform: ImageVector
                val Browser: ImageVector
            }

            /**
             * small_thin_solid
             */
            interface Solid {
                val Heart: ImageVector
            }
        }
    }

    /**
     * medium
     */
    interface Medium {
        /**
         * medium_regular
         */
        interface Regular {
            /**
             * medium_regular_outline
             */
            interface Outline {
                val FifteenForward: ImageVector
                val FifteenBackward: ImageVector
                val SkipBack: ImageVector
                val SkipForward: ImageVector
            }

            /**
             * medium_regular_solid
             */
            interface Solid {
                val Play: ImageVector
                val Pause: ImageVector
                val SkipBack: ImageVector
                val SkipForward: ImageVector
                val Repeat: ImageVector
                val RepeatOne: ImageVector
                val Shuffle: ImageVector
                val FastForward: ImageVector
                val FastBackward: ImageVector
            }
        }

        /**
         * medium_thin
         */
        interface Thin {
            /**
             * medium_thin_outline
             */
            interface Outline {
                val AlertCircle: ImageVector
                val Airplay: ImageVector
                val AlertTriangle: ImageVector
                val Archive: ImageVector
                val ArchiveArrowUp: ImageVector
                val ArrowDownCircle: ImageVector
                val ArrowLeft: ImageVector
                val ArrowUpLeft: ImageVector
                val ArrowsUpDown: ImageVector
                val ArrowsUpDownCircle: ImageVector
                val ArrowUpCircle: ImageVector
                val Bell: ImageVector
                val BellOff: ImageVector
                val Calendar01: ImageVector
                val CalendarArrowRight: ImageVector
                val Camera: ImageVector
                val Check: ImageVector
                val CheckCircle: ImageVector
                val CheckStack: ImageVector
                val ChevronRight: ImageVector
                val ChevronLeft: ImageVector
                val ChevronUpDown: ImageVector
                val ChevronDown: ImageVector
                val ChevronsRight: ImageVector
                val ChevronsLeft: ImageVector
                val CircleSmall: ImageVector
                val ClockPlay: ImageVector
                val ClockRotate: ImageVector
                val ClockStopwatchLong: ImageVector
                val ClockStopwatchShort: ImageVector
                val ClockUser: ImageVector
                val Cloud: ImageVector
                val CloudOff: ImageVector
                val CloudUpload: ImageVector
                val CloudDownload: ImageVector
                val Copy01: ImageVector
                val Copyright: ImageVector
                val CornerUpRight: ImageVector
                val Contract: ImageVector
                val Crop: ImageVector
                val Database: ImageVector
                val Devices: ImageVector
                val DeviceRotateCcw: ImageVector
                val DeviceRotateCw: ImageVector
                val Download: ImageVector
                val ArrowRight: ImageVector
                val Edit: ImageVector
                val EmojiSmile: ImageVector
                val Eraser: ImageVector
                val ExternalLink: ImageVector
                val Eye: ImageVector
                val EyeOff: ImageVector
                val File02: ImageVector
                val FilePlus02: ImageVector
                val fileQuestion01: ImageVector
                val FileScan: ImageVector
                val FileSearch02: ImageVector
                val FileText: ImageVector
                val FileUpload: ImageVector
                val Folder: ImageVector
                val FolderArrow: ImageVector
                val FolderGear01: ImageVector
                val FolderIncoming: ImageVector
                val FolderOpen: ImageVector
                val FolderPlus01: ImageVector
                val FolderUsers: ImageVector
                val FolderSearch: ImageVector
                val Filter: ImageVector
                val FlipHorizontal: ImageVector
                val Format16x9: ImageVector
                val Format3x4: ImageVector
                val Format4x3: ImageVector
                val Format4x5: ImageVector
                val Format5x4: ImageVector
                val Format9x16: ImageVector
                val FormatFreeform: ImageVector
                val FormatOriginal: ImageVector
                val FormatSquare: ImageVector
                val GearSix: ImageVector
                val Gif: ImageVector
                val HardDrive: ImageVector
                val Heart: ImageVector
                val HeartBroken: ImageVector
                val Headphones: ImageVector
                val HelpCircle: ImageVector
                val Home: ImageVector
                val Image01: ImageVector
                val Images: ImageVector
                val ImageX: ImageVector
                val Info: ImageVector
                val Key02: ImageVector
                val Link01: ImageVector
                val Link02: ImageVector
                val LinkOff01: ImageVector
                val LoaderGrad: ImageVector
                val LoaderThrobber: ImageVector
                val Lock: ImageVector
                val LockKeyholeCircle: ImageVector
                val LockOpen: ImageVector
                val LogOut02: ImageVector
                val MapPin: ImageVector
                val Maximize02: ImageVector
                val Mega: ImageVector
                val Menu01: ImageVector
                val Menu04: ImageVector
                val MessageArrowUp: ImageVector
                val MessageChatCircle: ImageVector
                val Mic: ImageVector
                val MicOff: ImageVector
                val Minimize02: ImageVector
                val MinusCircle: ImageVector
                val MoreVertical: ImageVector
                val MoreHorizontalCircle: ImageVector
                val Move: ImageVector
                val Palette: ImageVector
                val Pause: ImageVector
                val Pen1: ImageVector
                val Pen2: ImageVector
                val Phone01: ImageVector
                val Phone02: ImageVector
                val PhoneMissed: ImageVector
                val PhoneOff: ImageVector
                val PhoneSlashCircle: ImageVector
                val PhoneX: ImageVector
                val Pin: ImageVector
                val PinOff: ImageVector
                val Play: ImageVector
                val Playlist: ImageVector
                val PlaySquare: ImageVector
                val Plus: ImageVector
                val PlusCircle: ImageVector
                val Qr: ImageVector
                val RectangleImageStack: ImageVector
                val RectangleStackPlus: ImageVector
                val Refresh02: ImageVector
                val Rocket: ImageVector
                val RotateCcw: ImageVector
                val RotateCw: ImageVector
                val Scissors: ImageVector
                val Screenshot: ImageVector
                val SearchLarge: ImageVector
                val SearchSmall: ImageVector
                val SendHorizontal: ImageVector
                val ShareNetwork: ImageVector
                val Shield: ImageVector
                val ShieldLite: ImageVector
                val Shield01: ImageVector
                val Shield02: ImageVector
                val Shield03: ImageVector
                val ShieldInfo: ImageVector
                val SlashCircle: ImageVector
                val SlidersHorizontal01: ImageVector
                val SlidersVertical02: ImageVector
                val Smartphone: ImageVector
                val SmartphoneIncoming: ImageVector
                val Speedometer: ImageVector
                val Square: ImageVector
                val Star: ImageVector
                val Subtitles02: ImageVector
                val Sun: ImageVector
                val Sync01: ImageVector
                val TagSimple: ImageVector
                val TransferArrowsUpDownAlt: ImageVector
                val TransferArrowsUpDownAltCircleCutout: ImageVector
                val TransferArrowsUpDownAltTriangleCutout: ImageVector
                val Trash: ImageVector
                val User: ImageVector
                val UserPlus: ImageVector
                val UserMinus: ImageVector
                val UserRight: ImageVector
                val Users: ImageVector
                val UserSquare: ImageVector
                val Volume: ImageVector
                val VolumeMax: ImageVector
                val VolumeMin: ImageVector
                val VolumeOff: ImageVector
                val VolumeX: ImageVector
                val Waveform: ImageVector
                val Video: ImageVector
                val VideoJoin: ImageVector
                val VideoPlus: ImageVector
                val VideoOff: ImageVector
                val VPN: ImageVector
                val X: ImageVector
                val XCircle: ImageVector
                val Zap: ImageVector
                val ZapAuto: ImageVector
                val ZapOff: ImageVector
                val ZoomIn: ImageVector
                val TextBold: ImageVector
                val TextItalic: ImageVector
                val TextUnderline: ImageVector
                val TextStrikethrough: ImageVector
                val TextQuote: ImageVector
                val Checklist: ImageVector
                val ListSmall: ImageVector
                val ListNumbers: ImageVector
                val Code: ImageVector
                val TextCodeBlock: ImageVector
                val Url: ImageVector
            }

            /**
             * medium_thin_solid
             */
            interface Solid {
                val CheckCircle: ImageVector
                val CheckSquare: ImageVector
                val EmojiSmile: ImageVector
                val Eye: ImageVector
                val Folder: ImageVector
                val Heart: ImageVector
                val Home: ImageVector
                val Image01: ImageVector
                val Info: ImageVector
                val Link01: ImageVector
                val Menu01: ImageVector
                val MessageChatCircle: ImageVector
                val PauseCircle: ImageVector
                val Phone01: ImageVector
                val PlayCircle: ImageVector
                val RectangleVideoStack: ImageVector
                val Video: ImageVector
            }
        }
    }
}
