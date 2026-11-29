package com.cantussanctimeinradi.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ClefType(val label: String) {
    C4("C4"),
    C3("C3"),
    C2("C2"),
    C1("C1"),
    F3("F3"),
    F2("F2")
}

@Serializable
enum class DivisionType {
    @SerialName("minima") MINIMA,
    @SerialName("minor") MINOR,
    @SerialName("maior") MAIOR,
    @SerialName("finalis") FINALIS,
    @SerialName("virgula") VIRGULA,
    @SerialName("comma") COMMA
}

@Serializable
enum class AccidentalType {
    @SerialName("flat") FLAT,
    @SerialName("natural") NATURAL,
    @SerialName("sharp") SHARP
}

@Serializable
enum class SpacerSize(val label: String) {
    @SerialName("3") THREE("3"),
    @SerialName("1") ONE("1"),
    @SerialName("3/8") THREE_EIGHTHS("3/8"),
    @SerialName("1/4") QUARTER("1/4"),
    @SerialName("1/8") EIGHTH("1/8")
}

@Serializable
enum class LiturgicalSignType(val glyph: String, val label: String) {
    @SerialName("versicle") VERSICLE("℣", "Versicle"),
    @SerialName("response") RESPONSE("℟", "Response"),
    @SerialName("cross") CROSS("✠", "Cross")
}

@Serializable
enum class NeumeKind {
    @SerialName("punctum") PUNCTUM,
    @SerialName("virga") VIRGA,
    @SerialName("rhombus") RHOMBUS,
    @SerialName("quilisma") QUILISMA,
    @SerialName("oriscus") ORISCUS,
    @SerialName("apostropha") APOSTROPHA,
    @SerialName("reciting") RECITING,
    @SerialName("podatus") PODATUS,
    @SerialName("clivis") CLIVIS,
    @SerialName("epiphonus") EPIPHONUS,
    @SerialName("cephalicus") CEPHALICUS,
    @SerialName("bistropha") BISTROPHA,
    @SerialName("bivirga") BIVIRGA,
    @SerialName("torculus") TORCULUS,
    @SerialName("porrectus") PORRECTUS,
    @SerialName("climacus") CLIMACUS,
    @SerialName("scandicus") SCANDICUS,
    @SerialName("tristropha") TRISTROPHA,
    @SerialName("division") DIVISION,
    @SerialName("clef") CLEF,
    @SerialName("accidental") ACCIDENTAL,
    @SerialName("custos") CUSTOS,
    @SerialName("spacer") SPACER,
    @SerialName("liturgical") LITURGICAL,
    @SerialName("raw") RAW
}

@Serializable
enum class PorrectusStyle {
    @SerialName("curved") CURVED,
    @SerialName("straight") STRAIGHT
}

@Serializable
enum class RomanianCue {
    @SerialName("tenete") TENETE,
    @SerialName("celeriter") CELERITER
}

@Serializable
data class ChantToken(
    val id: String,
    val kind: NeumeKind,
    val pitches: List<Int> = emptyList(),
    val syllable: String = "",
    val mora: Boolean? = null,
    val moraCount: Int? = null,
    val episema: Boolean? = null,
    val ictus: Boolean? = null,
    val accidental: AccidentalType? = null,
    val division: DivisionType? = null,
    val clef: ClefType? = null,
    val spacer: SpacerSize? = null,
    val liturgical: LiturgicalSignType? = null,
    val porrectusStyle: PorrectusStyle? = null,
    val romanian: RomanianCue? = null,
    val rawChars: String? = null,
    val trailingSpace: Double? = 1.0
)

@Serializable
data class ChantLine(
    val id: String,
    val clef: ClefType = ClefType.C4,
    val bFlatKey: Boolean = false,
    val tokens: List<ChantToken> = emptyList(),
    val showCustos: Boolean = false
)

@Serializable
data class PsalmToneData(
    val tonePresetId: String,
    val toneLine: ChantLine,
    val psalmTitle: String,
    val psalmText: String,
    val repeatAntiphonRubric: Boolean = true
)

@Serializable
data class ChantPiece(
    val id: String,
    val title: String,
    val liturgicalType: String = "Antiphon",
    val mode: String = "VIII",
    val sourceRef: String = "",
    val rubricNote: String = "",
    val dropCap: Boolean = true,
    val lines: List<ChantLine>,
    val psalmTone: PsalmToneData? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class SavedSnippet(
    val id: String,
    val title: String,
    val clef: ClefType = ClefType.C4,
    val bFlatKey: Boolean = false,
    val mode: String = "",
    val notes: String = "",
    val tokens: List<ChantToken> = emptyList(),
    val updatedAt: String = ""
)

enum class AppSection(val label: String) {
    ENGRAVER("Engraver"),
    ARCHIVE("Archive"),
    CHART("Glyph Chart"),
    GUIDE("Guide")
}

enum class EditorWorkflowMode(val label: String) {
    SCORE("Integrated Score"),
    PSALM_TONE("Psalm Tone"),
    PASTEBOARD("Doc Pasteboard")
}

enum class EntryStyle(val label: String) {
    MULTI("Exact / Chord"),
    AUTO("1-Tap Step"),
    SMART_MIDI("Smart Flow")
}

data class EntryModifiers(
    val mora: Boolean = false,
    val episema: Boolean = false,
    val ictus: Boolean = false,
    val accidental: AccidentalType? = null
)

enum class MidiTransportType(val label: String) {
    USB("USB"),
    BLUETOOTH("Bluetooth"),
    VIRTUAL("Virtual"),
    OTHER("MIDI")
}

data class MidiDeviceSummary(
    val id: Int,
    val name: String,
    val manufacturer: String,
    val transport: MidiTransportType = MidiTransportType.OTHER,
    val isUmp: Boolean = false,
    val bluetoothAddress: String? = null
)

data class BluetoothMidiCandidate(
    val address: String,
    val name: String,
    val isPaired: Boolean,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false
)

enum class MidiConnectionStatus {
    IDLE,
    CONNECTED,
    NO_DEVICES,
    UNSUPPORTED
}

data class RecentMidiPitch(
    val pos: Int,
    val pitchName: String,
    val midi: Int
)

enum class DriveItemKind(val apiValue: String, val label: String) {
    CHANT("chant", "Chant"),
    SNIPPET("snippet", "Snippet"),
    DOCUMENT("document", "Document");

    companion object {
        fun fromApi(raw: String?): DriveItemKind = when (raw?.lowercase()) {
            "snippet" -> SNIPPET
            "document", "docx" -> DOCUMENT
            else -> CHANT
        }
    }
}

data class DriveAccountInfo(
    val email: String,
    val displayName: String = ""
)

enum class DriveSyncStatus {
    SIGNED_OUT,
    AUTHORIZING,
    CONNECTED,
    SYNCING,
    ERROR
}

data class DriveFileSummary(
    val id: String,
    val name: String,
    val mimeType: String,
    val kind: DriveItemKind,
    val modifiedTime: String = "",
    val sizeBytes: Long = 0L,
    val title: String = "",
    val mode: String = "",
    val liturgicalType: String = "",
    val clefLabel: String = "",
    val tokenCount: Int = 0,
    val notes: String = ""
)

