package com.atomosremote.nativeapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atomosremote.nativeapp.viewmodel.AtomosViewModel

/** B48.107: ProRes RAW Standard/HQ same-family pilot with explicit risk approval.
 * H.265 0x013F CmdError(0) held pending Mac TX proof; ProRes/DNxHD frozen.
 * B48.106: same-family E8 0x013F guarded profile picker with user-confirmed restore.
 * E8 route proved by 422 -> 422 HQ ACK + fresh 0x8643 + physical check in B48.105.
 * B48.103: B48.99 Pre-roll ON/OFF native sender retained, with bounded UI
 * idle-admission wait to fix 16:49:04/18 B48.102 NO_TX idle=false regression.
 * B48.102: live supported Pulldown MODE LIST GET; B48.99 Pre-roll unchanged.
 * B48.97: keep B48.92 GET path frozen; lock failed 0x013F pilot, and decode
 * independently Mac-verified 1080i / HDp29.97 nested mode+linked tuple for display.
 * B48.92: recorder-verified Codec GET display. Current codec/profile/color from
 * 0x8643, pre-roll from 0x8135, format+pulldown from 0x813C. The diagnostic
 * 0x013A route has no confirmed RX and is not invoked by this screen.
 * Codec, compression and color SET on protocol hold; only Format experiment changed.
 */
private val CBg = Color(0xFF07090A)
private val CCard = Color(0xFF071216)
private val CEdge = Color(0xFF254048)
private val CCyan = Color(0xFF49D5E1)
private val CSecondary = Color(0xFF91A2A6)
private val CSelected = Color(0xFF0A2B30)

/** B48.69: ONE Source OR Trigger SET per Android process, even across tabs.
 * Source 0x006C and Trigger 0x006E stay fully independent; neither may cause
 * a second SET. Recorder-side changes to the other GET are displayed as such.
 * Each requested field needs a NEW-generation typed GET; physical + restore
 * remain mandatory. No retries, bulk SETs, or optimistic recorder success.
 */
private object B4864TriggerPilotGate { var attempted = false }
/** B48.72: codec selector pilot is also one explicit SET per Android process.
 * A new tab entry must never reset this safety gate. The recorder's typed
 * 0x013A/0x8643 GET, not the initial queued command, is authoritative.
 */
private object B4872CodecPilotGate {
    var attempted = false
    var attemptedBy: CF? = null
}
/** B48.75: separate evidence states for five UI controls. This is a ledger,
 * NOT five independent permissions to retry an unverified wire serializer.
 * The 2026-11-23 recorder evidence shows transmitted 0x013D and 0x013F
 * commands with unchanged typed readback. Until official SET payload/ACK
 * and hardware acceptance are established, keep both families on hold.
 * Every Send button stays clickable to explain the precise block without TX.
 */
private object B4875ControlEvidence {
    val status = mutableStateMapOf<CF, String>()
    // B48.106: same-family E8 setter is proven only for initial ProRes 422 -> HQ; other profiles need individual hardware proof.
    // A single ProRes 422 -> 422 HQ pilot is conditionally operator-authorized.
    // B48.124: explicitly user-authorized ONE linked-format hardware pilot.
    // Previous 0x013D proposal had uncorrelated 0xFFFF and no new recorder value.
    // Only two exact GET-mirrored tuples have a sender; all others are preview-only.
    // A pilot is NOT a verified working format SET, and MUST stop on rejection.
    const val formatPilotAvailable = true
    const val codecWireVerified = false
    fun display(field: CF): String = status[field] ?: "NOT ATTEMPTED in this app process"
    fun protocolHold(field: CF, proRes422SinglePilotReady: Boolean = false): String? = when (field) {
        CF.FORMAT, CF.PULLDOWN -> if (formatPilotAvailable) null else
            "Record Format + Pulldown experimental pilot unavailable"
        // B48.77: one EXPLICIT restart-capable 0x013B family pilot is allowed
        // below. It is not an assertion of recorder acceptance or a retry of
        // the previously unsuccessful 0x013F normal picker command.
        CF.FAMILY -> "PROTOCOL HOLD: cross-family H.265 HQ SET returned CmdError (0) in B48.84; no blind retry."
        CF.PROFILE -> if (proRes422SinglePilotReady) null else
            "B48.106 PROFILE HOLD: fresh same-family codec GET, advertised target, and previous physical confirmation required. Cross-family and color SET held."
        CF.COLOR -> "PROTOCOL HOLD: Color 0x013F not verified; no experimental Color SET."
        else -> null
    }
}

private enum class CF(val title: String) {
    FORMAT("Record Format"), FAMILY("Codec"), PROFILE("Compression / profile"),
    COLOR("Color format"), PULLDOWN("Pulldown"), PREROLL("Pre-roll"),
    TRIGGER("Trigger (Off / Auto)"), SOURCE("Trigger source")
}

private data class CProfile(val family: String, val profile: String, val logical: Int?)
private val codecReferences = listOf(
    CProfile("ProRes", "422 Proxy", 1), CProfile("ProRes", "422 LT", 2),
    CProfile("ProRes", "422", 3), CProfile("ProRes", "422 HQ", 4),
    CProfile("ProRes", "4444", 5),
    CProfile("DNxHD", "36", 6), CProfile("DNxHD", "145", 7),
    CProfile("DNxHD", "220", 8), CProfile("DNxHD", "220x", 9),
    // B48.107: RAW IDs 11/12 experimental SAME-FAMILY only; NEVER cross-family RAW SET.
    CProfile("ProRes RAW", "Standard", 11), CProfile("ProRes RAW", "HQ", 12),
    CProfile("H.264", "LQ", 13), CProfile("H.264", "MQ", 14), CProfile("H.264", "HQ", 15),
    CProfile("H.265", "LQ", 16), CProfile("H.265", "MQ", 17),
    CProfile("H.265", "HQ", 18), CProfile("H.265", "XQ", 19)
)
private val families = listOf("H.265", "H.264", "ProRes", "ProRes RAW", "DNxHD")
private val formats = listOf("10-bit 4:2:2", "8-bit 4:2:2", "8-bit 4:2:0")
// B48.124: the format and pulldown controls are ONE bidirectional editor.
// Physical recorder combinations supplied by operator; only 1080i59.94 and
// HDp29.97 have exact recorder-GET-mirrored 0x013D pilot bodies. The other
// formats are visibly preview-only until raw GET and SET are validated.
// None and 2:2 map to MULTIPLE formats: selecting the pulldown alone must NOT
// silently choose a frame rate. A second format selection is mandatory.
private data class B48124RecordOption(val format: String, val pulldown: String,
    val modeId: Int, val transmitCandidate: Boolean)
private val b48124RecordOptions = listOf(
    B48124RecordOption("1080i59.94", "None", 0, true),
    B48124RecordOption("1080i50", "None", 0, false),
    B48124RecordOption("HDp59.94", "None", 0, false),
    B48124RecordOption("HDp29.97", "2:2", 1, true),
    B48124RecordOption("HDp25", "2:2", 1, false),
    B48124RecordOption("HDp23.98", "2:3", 2, false)
)
// B48.133: ONLY full paired protobuf tuples actually observed on AG2/Mac.
// Mode list comes from current codec's 0x813E, never from this static list.
// 'verified' here means GET/echo evidence, NOT a confirmed Android SET.
private data class B48133LinkedTarget(val format: String, val pulldown: String,
    val bodyHex: String, val modeId: Int)
private val b48133LinkedTargets = listOf(
    B48133LinkedTarget("1080i59.94", "None", "0A0A08800F10B808181D20011000", 0),
    B48133LinkedTarget("1080i59.94", "2:2", "0A0A08800F10B808181D20011001", 1),
    B48133LinkedTarget("HDp29.97", "2:2", "0A0A08800F10B808181D20001001", 1),
    B48133LinkedTarget("HDp23.98", "2:3", "0A0A08800F10B808181720001002", 2)
)
private fun b48133LinkedTarget(format: String, pulldown: String): B48133LinkedTarget? =
    b48133LinkedTargets.firstOrNull { it.format == format && it.pulldown == pulldown }
private fun b48133ReadbackTarget(rawHex: String?): B48133LinkedTarget? =
    b48133LinkedTargets.firstOrNull { it.bodyHex == rawHex?.replace(" ", "")?.uppercase() }
private val linkedRecordFormatDrafts = b48124RecordOptions.map { it.format }
private val linkedPulldownDrafts = listOf("None", "2:2", "2:3")
private fun b48124ModeId(label: String?): Int? = when(label) {
    "None" -> 0; "2:2" -> 1; "2:3" -> 2; else -> null
}
// B48.100: exact AG2 two-way A/B raw format bytes from official Mac GET.
// 1080i59.94 and HDp29.97 BOTH report rate=29; nested scan-mode differs.
// These are proposed SET bodies, NOT captured official Mac outgoing bytes.
private fun b48100FormatBody(format: String?): String? = when(format) {
    "1080i59.94" -> "0A0A08800F10B808181D20011000"
    "HDp29.97" -> "0A0A08800F10B808181D20001001"
    else -> null // HDp23.98 deliberately not enabled for pilot without parity
}
private fun b48100FormatName(raw: String?): String? = when(
    raw?.replace(" ", "")?.uppercase()
) {
    b48100FormatBody("1080i59.94") -> "1080i59.94"
    b48100FormatBody("HDp29.97") -> "HDp29.97"
    // Verified fresh H.265 GET physically identified as HDp59.94 / None.
    // It is an admissible CURRENT value, never an unverified TX target.
    "0A0A08800F10B808183B20001000" -> "HDp59.94"
    else -> null
}

private fun draftPulldownForFormat(format: String): String? =
    b48124RecordOptions.firstOrNull { it.format == format }?.pulldown
private fun draftFormatsForPulldown(mode: String): List<String> =
    b48124RecordOptions.filter { it.pulldown == mode }.map { it.format }
/** B48.68 mode/source are independent recorder fields.
 * Physical A/B supports typed 0x806A field1 0=Off and 1=Auto, while
 * typed 0x8069 is the stored Source ID. ID7 is HDMI, NOT mode Auto.
 * A Source SET may be followed by a recorder-side mode change. The Android
 * client must report that change, NOT silently send a dependent mode SET.
 */
private fun shogunTriggerSourceId(rawHex: String?): Int? {
    val raw = rawHex?.replace(" ", "")?.uppercase() ?: return null
    // Typed 0x8069, scalar protobuf field 1. Strict one-byte enum only.
    if (!Regex("08[0-7][0-9A-F]").matches(raw)) return null
    return raw.substring(2).toIntOrNull(16)
}
/** Exact source IDs from the official Mac app binary, NOT zero-based list offsets.
 * Supported menu values vary by recorder model. No ID here authorizes a SET.
 */
private val shogunOfficialTriggerEnum = mapOf(
    1 to "None", 2 to "Panasonic", 3 to "RED Epic", 4 to "Sony",
    5 to "Canon", 6 to "ARRI", 7 to "HDMI Auto", 8 to "Timecode",
    9 to "Ikegami", 10 to "Panasonic Type 3", 11 to "JVC"
)
/** Recorder UI: source ID7 is shown as HDMI, not the physical Trigger mode Auto.
 * The official Mac protocol enum name for ID7 is HDMI Auto (stored above).
 * This UI alias deliberately does NOT change numeric SET IDs.
 */
private fun b4867SourceUiName(id: Int): String? =
    if (id == 7) "HDMI" else shogunOfficialTriggerEnum[id]
private fun shogunEffectiveTriggerSource(id: Int?): String? {
    // Source is independent: valid 0x8069 is displayable without a mode GET.
    // Selecting HDMI never implies Auto; Off never hides a stored Source ID.
    if (id == null) return null
    val name = b4867SourceUiName(id) ?: return "Unknown source (ID $id)"
    return "$name (ID $id)"
}
/** VERIFIED physical Off/Auto readback from B48.66 A/B + restore.
 * Display independently from source ID; no implied mode from HDMI.
 */
private fun b4867ModeReadbackLabel(encodedEnabled: String?): String? = when (encodedEnabled) {
    "Off" -> "Off"
    "On" -> "Auto"
    else -> null
}
private val allOfficialTriggerSourceChoices: List<String> =
    shogunOfficialTriggerEnum.toSortedMap().map { (id, _) -> "${b4867SourceUiName(id)} (ID $id)" }
private val physicalShogunTriggerIds = setOf(1, 7, 8)
private fun isPhysicalShogunSourceChoice(item: String): Boolean =
    physicalShogunTriggerIds.any { item == "${b4867SourceUiName(it)} (ID $it)" }
/** All 11 official source IDs have a user-initiated 0x006C SET path.
 * This is NOT proof of device support for untested camera IDs. Retain an
 * explicit warning, one-shot admission, typed GET and physical restore.
 */
private fun b4864SourceChoiceId(label: String?): Int? =
    shogunOfficialTriggerEnum.keys.firstOrNull {
        label == "${b4867SourceUiName(it)} (ID $it)"
    }
private fun fmtId(label: String?): Int? = formats.indexOf(label).takeIf { it >= 0 }
private fun refOf(id: Int?): CProfile? = codecReferences.firstOrNull { it.logical == id && id != null }

/** B48.51: Pulldown is returned together with recording format by 0x813C.
 * These are display-only labels from operator-confirmed paired settings.
 * 3:2 numerical ID is NOT proven, so no global enum is invented.
 */
private fun codecPulldownId(raw: String?): Int? =
    Regex("\\bID\\s+(\\d+)").find(raw.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()

/**
 * Display a single recorder-produced RecordAndPulldownFormatGet (0x813C) snapshot.
 * Proven physical combinations supplied by operator:
 *   raw mode 0 + 1920x1080 / rate code 59 = 1080i59.94 / None;
 *   raw mode 1 + HDp29.97 = HDp29.97 / 2:2;
 *   raw mode 2 + 1920x1080 / rate code 23 = HDp23.98 / 3:2.
 * These are proven GET tuples; 0x013D SET acceptance is still unverified.
 */
private data class CLinkedRecordState(val recordFormat: String?, val pulldown: String?)
private fun codecLinkedRecordState(formatRaw: String?, pulldownRaw: String?): CLinkedRecordState {
    val recordFormat = formatRaw?.trim()?.takeIf { it.isNotEmpty() }
    val id = codecPulldownId(pulldownRaw)
    val displayFormat = when {
        recordFormat == null -> null
        // Only promote the EXACT recorded format+mode pair observed on this recorder.
        id == 0 && recordFormat.contains("1920x1080") &&
            recordFormat.contains("rate code 59", ignoreCase = true) -> "1080i59.94"
        id == 1 && recordFormat.contains("1920x1080") &&
            recordFormat.contains("rate code 29", ignoreCase = true) -> "HDp29.97"
        id == 2 && recordFormat.contains("1920x1080") &&
            recordFormat.contains("rate code 23", ignoreCase = true) -> "HDp23.98"
        else -> recordFormat
    }
    val pulldown = when {
        id == 0 -> "None"
        id == 1 -> "2:2"
        id == 2 && displayFormat == "HDp23.98" -> "3:2"
        else -> pulldownRaw?.takeIf { it.isNotBlank() }
    }
    return CLinkedRecordState(displayFormat, pulldown)
}

/** B48.97: independently verified on the 2026-11-24 official Mac AG2 session.
 * RecordAndPulldownFormatMsg(0x813C) includes BOTH a nested scan-mode field
 * and a separate linked pulldown field. RateCode 29 by itself is ambiguous:
 *   1920x1080, rate=29, nested mode=1, linked=0 -> 1080i59.94 / None
 *   1920x1080, rate=29, nested mode=0, linked=1 -> HDp29.97 / 2:2
 * Only accept the exact observed protobuf bodies. Unknown pairs stay RAW;
 * this is display-only and never authorizes 0x013D transmission.
 */
private fun b4897VerifiedMacLinkedFormat(rawHex: String?): CLinkedRecordState? {
    val hex = rawHex?.trim()?.replace(" ", "")?.uppercase() ?: return null
    return when (hex) {
        "0A0A08800F10B808181D20011000" -> CLinkedRecordState("1080i59.94", "None")
        "0A0A08800F10B808181D20011001" -> CLinkedRecordState("1080i59.94", "2:2")
        "0A0A08800F10B808181D20001001" -> CLinkedRecordState("HDp29.97", "2:2")
        "0A0A08800F10B808181720001002" -> CLinkedRecordState("HDp23.98", "2:3")
        else -> null
    }
}

internal data class CodecRecorderReadback(
    val pulldown: String? = null,
    val preroll: String? = null,
    val trigger: String? = null,
    val source: String? = null,
    val recordFormat: String? = null,
    val timeRemaining: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CodecTopTabLegacy(vm: AtomosViewModel, extra: CodecRecorderReadback = CodecRecorderReadback()) {
    val verified by vm.codecHardwareProfile.collectAsState()
    val getAll by vm.gatt.b4846CodecGetAll.collectAsState()
    val formatProof by vm.gatt.b4871FormatRx.collectAsState()
    val pulldownModeOptions by vm.gatt.b48102PulldownModeList.collectAsState()
    val formatAdmission by vm.gatt.b4873FormatAdmission.collectAsState()
    val recorderPages by vm.remoteStateSnapshot.collectAsState()
    // Reuse the authoritative Input GET cache. Codec GET must not poll these again.
    val inputExtended by vm.inputExtendedSnapshot.collectAsState()
    fun trustedInput(key: String): String? = inputExtended.values[key]?.takeIf {
        it.isNotBlank() && !it.startsWith("NO_RESPONSE") &&
            !it.startsWith("REJECT") && it != "Recorder value received" &&
            it != "Not reported by recorder"
    }
    val triggerFromInput = trustedInput("triggerEnabled")
    // Source is based only on 0x8069. Mode comes only from 0x806A. Both must
    // be FRESH for their own UI rows, but one may complete before the other.
    val sourceFromInput = shogunEffectiveTriggerSource(
        shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"]))
    // A new GET ALL may be waiting for idle/typed RX. Keep a last VERIFIED
    // codec from this connected session visible until a fresh readback arrives.
    // Do not use a global codec StateFlow without this session-local proof gate.
    val hasSessionCodecProof = getAll.fieldValue["currentCodec"]?.startsWith("codec=") == true
    val freshCodec = hasSessionCodecProof && verified != null
    val codecLatestReadSucceeded = getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED"
    val active = if (freshCodec) refOf(verified?.first) else null
    val actualFamily = active?.family
    val actualProfile = active?.profile
    val actualColor = if (freshCodec) verified?.second?.let { formats.getOrNull(it) } else null

    var sheet by remember { mutableStateOf<CF?>(null) }
    // B48.124: mode-first selection filters format candidates in SAME sheet.
    var b48124PulldownFilter by remember { mutableStateOf<String?>(null) }
    val preview = remember { mutableStateMapOf<CF, String>() }
    val inputSetter by vm.inputSetterState.collectAsState()
    var confirmationField by remember { mutableStateOf<CF?>(null) }
    var recordingStoppedConfirmed by remember { mutableStateOf(false) }
    // B48.71.2: extra explicit consent if the typed GET tuple is not a mapped preset.
    var b48712UnmappedConfirmed by remember { mutableStateOf(false) }
    var b4872FamilySwitchConfirmed by remember { mutableStateOf(false) }
    // B48.77: local UI proof pending across a recorder-initiated BLE restart.
    // No retry, no state mutation, and no source changes outside CODEC UI.
    var b4877RestartPending by remember { mutableStateOf(false) }
    var b4865ProtocolOnlyConfirmed by remember { mutableStateOf(false) }
    var singleSetInFlight by remember { mutableStateOf(false) }
    var lastSetMessage by remember { mutableStateOf("No SET sent") }
    var b4898PreRollRequested by remember { mutableStateOf(false) }
    var b4898PreRollBeforeRun by remember { mutableStateOf(-1) }
    var b4899PreRollTarget by remember { mutableStateOf<String?>(null) }
    var b4898PreRollGetNote by remember { mutableStateOf("No Pre-roll SET attempted") }
    // B48.103: operator-approved, bounded idle admission ONLY. This is not
    // a SET retry: native 0x0136 is queued once, if safe; no background send.
    var b48103PrerollAdmissionTarget by remember { mutableStateOf<String?>(null) }
    var b48103PrerollAdmissionRun by remember { mutableStateOf(-1) }
    // B48.103: bounded admission for the read-only per-profile list GET too.
    var b48103PulldownModeGetPendingRun by remember { mutableStateOf(-1) }
    var b48103PulldownModeGetNote by remember {
        mutableStateOf("Tap GET supported Pulldown modes once after each new Codec GET")
    }
    // B48.106: next user-authorized profile SET needs explicit previous PHYSICAL check.
    // This is NEVER treated as proof on its own: native requires fresh matching 0x8643.
    var b48106PreviousPhysicalConfirmed by remember { mutableStateOf(false) }
    // B48.107: explicit risk acceptance for an experimental RAW Standard/HQ SET.
    // This does not bypass native fresh GET, family, advertised or idle guards.
    var b48107RawRiskConfirmed by remember { mutableStateOf(false) }
    // B48.110 independent risk checkbox; does not modify RAW approval.
    var b48110H265PilotConfirmed by remember { mutableStateOf(false) }
    // B48.112: display-only short confirmation. No recorder command or gate changes.
    var b48112ShowSetDetails by remember { mutableStateOf(false) }
    var b4874DialogFeedback by remember { mutableStateOf("") }
    var requestedCodecSet by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var requestedCodecAction by remember { mutableStateOf<CF?>(null) }
    var requestedFormatAction by remember { mutableStateOf<CF?>(null) }
    var b4873CodecSetBeforeRun by remember { mutableStateOf(-1) }
    var b4873CodecPostGetStatus by remember { mutableStateOf("No Codec SET attempted") }
    var requestedFormatSet by remember { mutableStateOf<String?>(null) }
    var formatSetBeforeRun by remember { mutableStateOf(-1) }
    var requestedInputSet by remember { mutableStateOf<Pair<String, Int>?>(null) }
    // One Trigger-family command at most per app launch, not per tab entry.
    // Source and Mode GETs must both be re-read after that single SET.
    var b4862SourcePreGetGeneration by remember { mutableStateOf(-1) }
    var b4864BeforeEnabled by remember { mutableStateOf<String?>(null) }
    var b4864BeforeSource by remember { mutableStateOf<Int?>(null) }
    var lastGetAction by remember { mutableStateOf("Automatic codec GET not yet started") }
    // B48.92: one visible refresh path for three known working READ-ONLY GETs.
    var b4892ManualGetStatus by remember { mutableStateOf("Use Refresh to read current recorder values") }
    val pairing by vm.tcsPairingState.collectAsState()
    val remote by vm.tcsRemoteState.collectAsState()
    var entryRefreshRequested by remember { mutableStateOf(false) }
    // Exactly one read-only GET ALL per CODEC tab entry. Connected-screen prefetch
    // may already be running; wait for it, do not start competing PacketLink traffic.
    // Screen keeps the last recorder-verified values visible during refresh.
    LaunchedEffect(vm, pairing.acceptWritten, remote.available) {
        if (!pairing.acceptWritten || !remote.available) {
            entryRefreshRequested = false
            return@LaunchedEffect
        }
        if (entryRefreshRequested) return@LaunchedEffect
        entryRefreshRequested = true
        val prefetchWasRunning = vm.gatt.b4846CodecGetAll.value.running
        repeat(200) { attempt ->
            if (!vm.tcsPairingState.value.acceptWritten || !vm.tcsRemoteState.value.available) {
                lastGetAction = "Recorder disconnected; automatic GET cancelled"
                return@LaunchedEffect
            }
            val snapshot = vm.gatt.b4846CodecGetAll.value
            if (!snapshot.running) {
                if (prefetchWasRunning &&
                    snapshot.fieldValue["currentCodec"]?.startsWith("codec=") == true) {
                    lastGetAction = "Connected-session prefetch already returned codec"
                    android.util.Log.i("B4851CodecAuto", "ENTRY_PREFETCH_ALREADY_VERIFIED")
                    return@LaunchedEffect
                }
                if (vm.gatt.b4846StartCodecGetAll()) {
                    lastGetAction = "Automatic recorder GET started"
                    android.util.Log.i("B4851CodecAuto", "ENTRY_AUTO_GET_ADMITTED attempt=$attempt")
                    return@LaunchedEffect
                }
            }
            kotlinx.coroutines.delay(150L)
        }
        lastGetAction = "Existing transport busy; verified values preserved"
        android.util.Log.w("B4851CodecAuto", "ENTRY_AUTO_GET_NOT_ADMITTED")
    }
    // B48.59: Trigger is NOT refreshed by the Codec RecordPageGet alone.
    // Request the EXISTING read-only InputExtended GET (0x006B, 0x006D)
    // when CODEC opens and provide a deliberate manual refresh for physical
    // HDMI Detect / Timecode changes made while this screen is already open.
    // The existing GATT collector owns all serialization and concurrency.
    var triggerReadGeneration by remember { mutableStateOf<Int?>(null) }
    var triggerReadStatus by remember { mutableStateOf("Not refreshed in CODEC") }
    var triggerEntryReadIssued by remember { mutableStateOf(false) }
    fun requestFreshTriggerRead(origin: String): Boolean {
        if (!pairing.acceptWritten || !remote.available ||
            vm.gatt.b4846CodecGetAll.value.running || vm.gatt.inputExtendedSnapshot.value.running) {
            triggerReadStatus = "Recorder GET busy; retry when idle"
            return false
        }
        val accepted = vm.gatt.refreshExtendedInputState()
        if (accepted) {
            triggerReadGeneration = vm.gatt.inputExtendedSnapshot.value.generation
            triggerReadStatus = "Reading Trigger Source and Enabled..."
            android.util.Log.i("B4859TriggerRefresh", "FRESH_INPUT_GET_QUEUED origin=$origin generation=$triggerReadGeneration")
        } else {
            triggerReadStatus = "Read-only GET not admitted, retry when idle"
            android.util.Log.w("B4859TriggerRefresh", "FRESH_INPUT_GET_NOT_ADMITTED origin=$origin")
        }
        return accepted
    }
    // B48.74: Trigger/Source now live in INPUT. CODEC MUST NOT schedule a
    // competing 17-probe InputExtended GET on entry, otherwise FORMAT 0x013D
    // admission can starve until NO_TX_BUSY_TIMEOUT. The Input tab retains
    // the original refreshExtendedInputState owner and all its GATT behavior.
    // refreshExtendedInputState clears responseTypes/rawPayloads at the start
    // of EVERY generation. Hence a typed entry in this exact generation is
    // new wire evidence, even if unrelated Input probes are still running.
    val b4869SameFreshGeneration = triggerReadGeneration != null &&
        inputExtended.generation == triggerReadGeneration
    val b4869FreshSource = b4869SameFreshGeneration &&
        inputExtended.responseTypes["triggerSource"] == 0x8069 &&
        shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"]) != null
    val b4869FreshMode = b4869SameFreshGeneration &&
        inputExtended.responseTypes["triggerEnabled"] == 0x806A &&
        trustedInput("triggerEnabled") in listOf("On", "Off")
    val freshTriggerPair = b4869FreshSource && b4869FreshMode
    LaunchedEffect(freshTriggerPair, inputExtended.running, inputExtended.unchanged) {
        if (freshTriggerPair) {
            triggerReadStatus = "Fresh Trigger Source + Enabled GET verified"
            android.util.Log.i("B4859TriggerRefresh", "FRESH_TRIGGER_PAIR_RX generation=${inputExtended.generation}")
        } else if (triggerReadGeneration != null && !inputExtended.running && inputExtended.unchanged) {
            triggerReadStatus = "ChangeId unchanged: Trigger GET not refreshed"
            android.util.Log.w("B4859TriggerRefresh", "SHORT_CIRCUIT_NO_FRESH_TRIGGER_RX")
        }
    }
    // A 0x813C response carries BOTH fields. Never combine a fresh pulldown ID
    // from one snapshot with a stale format from another recorder/session.
    val pairedRecordBase = if (formatProof.runId == getAll.runId &&
        getAll.fieldStatus["pulldown"]?.startsWith("RX_APP_") == true) {
        b4897VerifiedMacLinkedFormat(formatProof.receivedHex)
            ?: codecLinkedRecordState(getAll.fieldValue["recordFormat"], getAll.fieldValue["pulldown"])
    } else if (getAll.fieldValue["recordFormat"] != null || getAll.fieldValue["pulldown"] != null) {
        codecLinkedRecordState(getAll.fieldValue["recordFormat"], getAll.fieldValue["pulldown"])
    } else codecLinkedRecordState(extra.recordFormat, extra.pulldown)
    // B48.117: H.265 + this exact FRESH 0x813C tuple was PHYSICALLY identified
    // by the operator as HDp59.94/None on the Shogun Ultra AG2. The raw record
    // message itself exposes 1920x1080/rate59/linked0, NOT an unambiguous
    // progressive/interlace identifier. Apply this label ONLY to a fresh H.265
    // session of this recorder; never remap other codecs or change wire SET.
    val b48117H265HdP5994Readback = actualFamily == "H.265" && freshCodec &&
        getAll.runId > 0 && !getAll.running && getAll.total > 0 &&
        getAll.completed == getAll.total && formatProof.runId == getAll.runId &&
        getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED" &&
        getAll.fieldStatus["pulldown"]?.startsWith("RX_APP_") == true &&
        formatProof.receivedHex.replace(" ", "").uppercase() ==
            "0A0A08800F10B808183B20001000"
    val pairedRecord = if (b48117H265HdP5994Readback)
        CLinkedRecordState("HDp59.94", "None") else pairedRecordBase
    // Option-list GET belongs strictly to its own typed codec+format GET run.
    // No stale options from another codec/profile may ever be presented as current.
    val freshPulldownModeList = pulldownModeOptions.status == "RX_APP_DECODED" &&
        pulldownModeOptions.sourceGetRunId == getAll.runId &&
        formatProof.runId == getAll.runId &&
        getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED"
    val candidateFamily = actualFamily

    fun deviceValue(field: CF): String? = when(field) {
        CF.FORMAT -> pairedRecord.recordFormat
        CF.FAMILY -> actualFamily
        CF.PROFILE -> actualProfile
        CF.COLOR -> actualColor
        CF.PULLDOWN -> pairedRecord.pulldown
        CF.PREROLL -> getAll.fieldValue["preroll"] ?: extra.preroll
        // B48.66 physical OFF/AUTO/RESTORE A/B validated 0x806A field1 mapping.
        // Trigger mode never derives from Source ID7 HDMI or any other source.
        CF.TRIGGER -> if (b4869FreshMode) b4867ModeReadbackLabel(triggerFromInput) else null
        CF.SOURCE -> if (b4869FreshSource) sourceFromInput else null
    }
    fun choices(field: CF): List<String> = when(field) {
        CF.FORMAT -> linkedRecordFormatDrafts.filter { option ->
            b48124PulldownFilter == null ||
                draftPulldownForFormat(option) == b48124PulldownFilter
        } // preview options; SET separately restricted to exact GET-mirrored pairs
        CF.FAMILY -> families
        CF.PROFILE -> codecReferences.filter { it.family == candidateFamily &&
            it.family in setOf("ProRes", "H.265", "DNxHD", "ProRes RAW") &&
            it.logical != null && vm.gatt.b48106ProfileAdvertised(getAll.runId, it.logical) }
            .map { it.profile }
        CF.COLOR -> formats  // query candidates, never asserted supported for every codec
        CF.PULLDOWN -> linkedPulldownDrafts // separate Pulldown sheet; verify 0x813E before SET
        CF.PREROLL -> listOf("Off", "On")
        CF.TRIGGER -> listOf("Off", "Auto")
        // All official 1..11 source IDs selectable for real, guarded 0x006C SET.
        // Untested camera support requires extra warning; never fake success.
        CF.SOURCE -> allOfficialTriggerSourceChoices
    }

    // B48.74: Codec, Profile and Color are three INDEPENDENT operator actions.
    // Official 0x013F serializes codec-profile ID + bitDepth as a single tuple.
    // Family selection chooses an explicitly DISPLAYED default profile for
    // that family with a specific proposed compatible color tuple; Profile changes
    // only the profile ID; Color changes only bitDepth. Never auto-chain SETs.
    fun codecSetTuple(action: CF): Pair<Int, Int>? {
        val current = verified ?: return null
        if (!freshCodec || active == null || actualFamily == null) return null
        val family = if (action == CF.FAMILY) preview[CF.FAMILY] ?: return null else actualFamily
        // Never allow a codec-family switch INTO or OUT OF ProRes RAW here.
        if (action == CF.FAMILY && (family == "ProRes RAW" || actualFamily == "ProRes RAW")) return null
        if (action == CF.PROFILE && family !in setOf("ProRes", "H.265", "DNxHD", "ProRes RAW")) return null
        val profile = when (action) {
            CF.FAMILY -> when (family) {
                "ProRes" -> "422"
                "DNxHD" -> "145"
                "H.264" -> "HQ"
                "H.265" -> "HQ"
                else -> return null
            }
            CF.PROFILE -> preview[CF.PROFILE] ?: return null
            CF.COLOR -> actualProfile ?: return null
            else -> return null
        }
        val ref = codecReferences.firstOrNull { it.family == family && it.profile == profile }
            ?: return null
        // B48.122: B48.121 mistakenly kept H.265 8-bit 4:2:0 (depth 2)
        // while selecting ProRes 422, producing 08031002 and CmdError.
        // Family SET is one explicit tuple, not a silent second Color SET.
        // Family defaults are experimental until device ACK, GET and physical proof.
        val color = when (action) {
            CF.COLOR -> preview[CF.COLOR] ?: return null
            CF.FAMILY -> when (family) {
                "ProRes", "H.265" -> "10-bit 4:2:2"
                "DNxHD" -> "8-bit 4:2:2"
                "H.264" -> "8-bit 4:2:0"
                else -> return null
            }
            else -> actualColor ?: return null
        }
        val bitDepth = fmtId(color) ?: return null
        if (ref.logical == null) return null
        val target = ref.logical to bitDepth
        // B48.121: no fixed ProRes -> H265 HQ sequence restriction. The new
        // native gate requires target advertised in THIS GET, explicitly displayed
        // proposed family/color tuple, no RAW switch and operator approval.
        // This is still an experimental 0x013F packet, not a proven Mac TX.
        return target.takeIf { it != current }
    }
    fun b48106ProfileReady(): Boolean {
        val target = codecSetTuple(CF.PROFILE) ?: return false
        val gate = if (actualFamily == "H.265")
            vm.gatt.b48121CodecTrialGateReason(getAll.runId, "H265_PROFILE",
                target.first, target.second, b48106PreviousPhysicalConfirmed)
        else vm.gatt.b48106ProfileGateReason(getAll.runId, target.first,
            target.second, b48106PreviousPhysicalConfirmed)
        return freshCodec && codecLatestReadSucceeded && !singleSetInFlight &&
            !inputSetter.busy && pairing.acceptWritten && remote.available && gate == "READY"
    }
    fun b48121FamilyColorGate(action: CF): String {
        val tuple = codecSetTuple(action) ?: return "B48121_MISSING_OR_SAME_TUPLE"
        if (!freshCodec || !codecLatestReadSucceeded || singleSetInFlight || inputSetter.busy)
            return "B48121_CODEC_GET_OR_UI_BUSY"
        val key = when (action) {
            CF.FAMILY -> "FAMILY"
            CF.COLOR -> "H265_COLOR"
            else -> return "B48121_UNSUPPORTED_FIELD"
        }
        return vm.gatt.b48121CodecTrialGateReason(getAll.runId, key,
            tuple.first, tuple.second, b48106PreviousPhysicalConfirmed)
    }
    fun b4874CodecReviewReason(action: CF): String = when {
        action in listOf(CF.FAMILY, CF.COLOR) -> {
            val reason = b48121FamilyColorGate(action)
            if (reason == "READY") "READY: B48.121 one $action action, 0x013F; verify ACK, fresh GET and physical" else reason
        }
        !freshCodec -> "Fresh typed Codec GET missing; refresh and retry"
        B4872CodecPilotGate.attempted && action != CF.PROFILE -> if (B4872CodecPilotGate.attemptedBy == action)
            "${action.title}: one attempt already made this app session; hardware result unverified"
        else "${action.title}: NOT ATTEMPTED; ${B4872CodecPilotGate.attemptedBy?.title ?: "another codec control"} claimed shared 0x013F wire-family safety gate"
        getAll.running -> "Codec GET still active; retry after it finishes"
        singleSetInFlight || inputSetter.busy -> "Another operation busy"
        action == CF.FAMILY && preview[CF.FAMILY] == "ProRes RAW" -> "RAW/reboot family is locked"
        action == CF.FAMILY -> "B48.87 family change on protocol hold after CmdError (0)"
        action == CF.PROFILE && !b48106ProfileReady() -> {
            val target = codecSetTuple(CF.PROFILE)
            if (target == null) "Same profile selected or target unavailable in this Codec GET" else
                "B48.106/118 native gate: " + (if (actualFamily == "H.265")
                    vm.gatt.b48121CodecTrialGateReason(getAll.runId, "H265_PROFILE",
                        target.first, target.second, b48106PreviousPhysicalConfirmed)
                    else vm.gatt.b48106ProfileGateReason(getAll.runId,
                        target.first, target.second, b48106PreviousPhysicalConfirmed))
        }
        action == CF.COLOR -> "B48.87 Color SET is on protocol hold"
        codecSetTuple(action) == null -> "Same value, missing target, or unsupported codec tuple"
        else -> "READY: ${action.title} only; one 0x013F tuple, no dependent SET"
    }
    // Trigger SET 0x006E is an EXPLICIT pilot, not hardware-proven success.
    // Prior Auto-from-None (Source ID1) failed: NEVER repeat that state/command.
    // Only one change on a fresh trusted HDMI/Timecode source (ID7/8).
    // No automatic coupling to Source SET 0x006C.
    fun b4864CanPilotTrigger(): Boolean {
        val currentSource = shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"])
        val actualMode = when (triggerFromInput) { "Off" -> 0; "On" -> 1; else -> null }
        val desiredMode = when (preview[CF.TRIGGER]) { "Off" -> 0; "Auto" -> 1; else -> null }
        return !B4864TriggerPilotGate.attempted && freshTriggerPair && !inputExtended.running &&
            !getAll.running && !inputSetter.busy && !singleSetInFlight &&
            pairing.acceptWritten && remote.available && currentSource in setOf(7, 8) &&
            actualMode != null && desiredMode != null && desiredMode != actualMode
    }
    fun b4864CanPilotSource(): Boolean {
        // B48.65: None ID1 and ALL official source IDs 1..11 can be reviewed,
        // regardless of Enabled Off/Auto. The independent Enabled GET is never
        // guessed from Source. Hardware may reject protocol-only camera IDs.
        val oldId = shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"])
        val target = b4864SourceChoiceId(preview[CF.SOURCE])
        return !B4864TriggerPilotGate.attempted && freshTriggerPair && !inputExtended.running &&
            !getAll.running && !inputSetter.busy && !singleSetInFlight &&
            pairing.acceptWritten && remote.available && oldId != null &&
            target in shogunOfficialTriggerEnum.keys && target != oldId
    }
    // B48.71.2: A complete typed GET can legitimately contain an unmapped
    // (rate, pulldown) pair. 20:51:35 and 20:51:48 both returned 29/0;
    // rejecting it entirely greyed Review despite a safe, fresh raw proof.
    // It is NOT relabelled as any other format. An extra physical warning is
    // mandatory for that case before a single explicit 0x013D pilot.
    fun b48712FormatTuple(): Pair<Int, Int> =
        formatProof.rateCode to formatProof.linkedPulldownId
    fun b48712TargetTuple(): Pair<Int, Int>? = when (preview[CF.FORMAT]) {
        "1080i59.94" -> 29 to 0
        "HDp29.97" -> 29 to 1
        "HDp23.98" -> 23 to 2
        else -> null
    }
    fun b48712CurrentProofValid(): Boolean =
        formatProof.runId > 0 && formatProof.runId == getAll.runId &&
        !getAll.running && formatProof.width == 1920 &&
        formatProof.height == 1080 &&
        b48100FormatName(formatProof.receivedHex) != null &&
        getAll.completed == getAll.total &&
        getAll.fieldStatus["pulldown"] == "RX_APP_RAW_ENUM"
    fun b48712UnmappedTuple(): Boolean =
        formatProof.runId > 0 && formatProof.receivedHex.isNotBlank() &&
        b48100FormatName(formatProof.receivedHex) == null
    fun b48712FormatReviewBlocker(): String = when {
        !pairing.acceptWritten || !remote.available -> "Recorder not connected/paired"
        singleSetInFlight -> "Previous SET/admission active: ${formatAdmission.phase}: ${formatAdmission.reason}"
        getAll.running -> "Recorder GET still running, wait until idle"
        !b48712CurrentProofValid() ->
            "Fresh 0x813C required (format run=${formatProof.runId}, " +
                "codec run=${getAll.runId}, bytes=${formatProof.receivedHex.length / 2}, " +
                "size=${formatProof.width}x${formatProof.height}, " +
                "rate=${formatProof.rateCode}, mode=${formatProof.linkedPulldownId}); refresh GET"
        preview[CF.FORMAT] == null -> "Select a Record Format for this Pulldown first"
        draftPulldownForFormat(preview[CF.FORMAT].orEmpty()) != preview[CF.PULLDOWN] ->
            "Format/Pulldown preview must be one matching linked pair"
        b48100FormatBody(preview[CF.FORMAT]) == null ->
            "GET/preview only: no verified 0x013D target bytes for this format"
        !freshPulldownModeList ->
            "Get current supported Pulldown modes via 0x013E after fresh Codec GET"
        b48124ModeId(preview[CF.PULLDOWN]) !in pulldownModeOptions.options ->
            "Selected Pulldown is NOT advertised by current codec/profile"
        b48100FormatBody(preview[CF.FORMAT]) ==
            formatProof.receivedHex.replace(" ", "").uppercase() ->
            "Already matches selected recorder format+pulldown bytes"
        else -> "READY: one experimental 0x013D linked-pair SET; verify fresh GET + physical"
    }
    // B48.101: non-invasive diagnostics for the already verified 0x0136 path.
    // No automatic retries, relaxed guards, or changes to GattClient.
    fun b48101PrerollGateReason(): String = when {
        !pairing.acceptWritten || !remote.available -> "BLOCKED: recorder not connected / paired"
        singleSetInFlight -> "BLOCKED: previous SET or readback pending"
        getAll.running -> "BLOCKED: Codec GET is still running"
        getAll.runId <= 0 || getAll.completed != getAll.total ->
            "BLOCKED: fresh completed Codec GET required"
        getAll.fieldStatus["preroll"] != "RX_APP_DECODED" ||
            getAll.fieldValue["preroll"] !in listOf("On", "Off") ->
            "BLOCKED: typed 0x8135 On/Off response missing"
        preview[CF.PREROLL] !in listOf("On", "Off") ->
            "BLOCKED: select On or Off inside Pre-roll sheet"
        preview[CF.PREROLL] == getAll.fieldValue["preroll"] ->
            "BLOCKED: selected value already matches recorder GET"
        inputSetter.busy -> "BLOCKED: another input setter is running"
        else -> "READY: opposite Pre-roll selected; verify idle and STOPPED before one SET"
    }
    fun isIndividuallySettable(field: CF): Boolean = when (field) {
        CF.FORMAT, CF.PULLDOWN -> {
            b48712CurrentProofValid() && freshPulldownModeList &&
                b48124ModeId(preview[CF.PULLDOWN]) in pulldownModeOptions.options &&
                draftPulldownForFormat(preview[CF.FORMAT].orEmpty()) == preview[CF.PULLDOWN] &&
                b48100FormatBody(preview[CF.FORMAT]) != null &&
                b48100FormatBody(preview[CF.FORMAT]) !=
                    formatProof.receivedHex.replace(" ", "").uppercase() &&
                !singleSetInFlight &&
                pairing.acceptWritten && remote.available
        }
        CF.PREROLL -> preview[CF.PREROLL] in listOf("On", "Off") &&
            getAll.fieldValue["preroll"] in listOf("On", "Off") &&
            preview[CF.PREROLL] != getAll.fieldValue["preroll"] &&
            getAll.runId > 0 && !getAll.running && getAll.completed == getAll.total &&
            getAll.fieldStatus["preroll"] == "RX_APP_DECODED" &&
            !singleSetInFlight && !inputSetter.busy &&
            pairing.acceptWritten && remote.available
        CF.TRIGGER -> b4864CanPilotTrigger() // guarded independent Off/Auto pilot
        CF.SOURCE -> b4864CanPilotSource()
        CF.PROFILE -> b48106ProfileReady() // H265 any pair via B48.121, others B48.106
        CF.FAMILY, CF.COLOR -> b48121FamilyColorGate(field) == "READY"
        else -> false
    }
    // B48.103: the first B48.102 capture had multiple Codec/Format GETs but
    // most 0x013E button presses failed immediate busy-state admission.
    // Await native idle for at most 12s; do not queue extra GETs, and keep the
    // 0x013E list tied to exactly one live Codec GET run. This is GET ONLY.
    LaunchedEffect(b48103PulldownModeGetPendingRun) {
        val requestedRun = b48103PulldownModeGetPendingRun
        if (requestedRun < 0) return@LaunchedEffect
        var queued = false
        var reason = "GATT idle did not become safe within 12 seconds"
        android.util.Log.i("B48103PulldownGet",
            "MANUAL_LIST_GET_ARMED sourceRun=$requestedRun MAX_IDLE_WAIT_MS=12000 READONLY=true")
        for (attempt in 1..40) {
            val live = vm.gatt.b4846CodecGetAll.value
            val modes = vm.gatt.b48102PulldownModeList.value
            if (!pairing.acceptWritten || !remote.available || singleSetInFlight) {
                reason = "recorder disconnected or a SET operation started"
                break
            }
            if (live.runId != requestedRun || live.running ||
                live.completed != live.total ||
                live.fieldStatus["currentCodec"] != "RX_APP_DECODED" ||
                live.fieldStatus["pulldown"] != "RX_APP_RAW_ENUM") {
                reason = "fresh Codec/Format GET changed during admission; restart GET"
                break
            }
            if (modes.sourceGetRunId == requestedRun &&
                modes.status != "NOT_STARTED") {
                reason = "list request already made for this codec GET generation"
                break
            }
            if (vm.gatt.b48102ReadPulldownModesOncePerCodecGet()) {
                queued = true
                b48103PulldownModeGetNote =
                    "ONE read-only 0x013E queued from Codec GET run $requestedRun; awaiting 0x813E"
                android.util.Log.i("B48103PulldownGet",
                    "LIST_GET_QUEUED sourceRun=$requestedRun attempt=$attempt NO_SET=true")
                break
            }
            if (attempt % 5 == 0) {
                android.util.Log.i("B48103PulldownGet",
                    "WAIT_IDLE sourceRun=$requestedRun step=$attempt/40 NO_TX_YET=true")
            }
            if (attempt < 40) kotlinx.coroutines.delay(300L)
        }
        if (!queued) {
            b48103PulldownModeGetNote = "0x013E GET NOT SENT: $reason"
            android.util.Log.w("B48103PulldownGet", "NO_TX sourceRun=$requestedRun reason=$reason")
        }
        b48103PulldownModeGetPendingRun = -1
    }

    // B48.103: B48.102 hardware showed native idle=false twice despite a
    // valid fresh opposite typed GET (16:49:04 and 16:49:18). A single operator
    // confirmation now waits up to 12 seconds for the existing native guard.
    // A failed native admission sends ZERO packets. After ONE successful queue
    // we stop calling the sender and use the already proven post-SET GET path.
    // The pending request is composition-scoped: leaving CODEC cancels it.
    LaunchedEffect(b48103PrerollAdmissionTarget) {
        val target = b48103PrerollAdmissionTarget ?: return@LaunchedEffect
        val initialRun = b48103PrerollAdmissionRun
        val expectedPrior = if (target == "On") "Off" else "On"
        var admitted = false
        var stopReason = "safe GATT idle not reached within 12 seconds"
        android.util.Log.i("B48103PrerollAdmission",
            "OPERATOR_ONE_CONFIRM target=$target initialRun=$initialRun MAX_IDLE_WAIT_MS=12000 NO_AUTO_SET_RETRY")
        for (attempt in 1..40) {
            val live = vm.gatt.b4846CodecGetAll.value
            if (!singleSetInFlight || !pairing.acceptWritten || !remote.available) {
                stopReason = "pending request cancelled or recorder disconnected"
                break
            }
            if (live.runId != initialRun || live.running || live.completed != live.total ||
                live.fieldStatus["preroll"] != "RX_APP_DECODED" ||
                live.fieldValue["preroll"] != expectedPrior) {
                stopReason = "fresh opposite Pre-roll GET changed while waiting; refresh manually"
                break
            }
            // NEVER bypass native idle / pairing / packet / one-shot guards.
            if (vm.gatt.b4899SetPrerollOnce(target == "On")) {
                admitted = true
                b4898PreRollBeforeRun = initialRun
                b4899PreRollTarget = target
                b4898PreRollRequested = true
                b4898PreRollGetNote = "Pre-roll $target 0x0136 queued ONCE; awaiting fresh 0x8135 and physical check"
                B4875ControlEvidence.status[CF.PREROLL] =
                    "B48.103 native 0x0136 $target queued once; GET+physical not yet verified"
                lastSetMessage = "Pre-roll $target SET QUEUED once, waiting for fresh recorder GET"
                android.util.Log.i("B48103PrerollAdmission",
                    "NATIVE_ONE_TX_QUEUED target=$target attempt=$attempt fromRun=$initialRun NO_RETRY=true")
                break
            }
            if (attempt % 5 == 0) {
                android.util.Log.i("B48103PrerollAdmission",
                    "WAITING_FOR_NATIVE_IDLE target=$target step=$attempt/40 NO_TX_YET=true")
            }
            if (attempt < 40) kotlinx.coroutines.delay(300L)
        }
        if (!admitted) {
            lastSetMessage = "PRE-ROLL $target NOT TRANSMITTED: $stopReason"
            b4898PreRollGetNote = lastSetMessage
            B4875ControlEvidence.status[CF.PREROLL] = lastSetMessage
            singleSetInFlight = false
            android.util.Log.w("B48103PrerollAdmission",
                "NO_TX target=$target reason=$stopReason NO_RETRY=true")
        }
        b48103PrerollAdmissionTarget = null
    }

    // B48.99: request ONE fresh read-only GET after each explicit Pre-roll SET.
    // Retry GET admission is allowed; never retry or auto-reverse a SET.
    LaunchedEffect(b4898PreRollRequested, pairing.acceptWritten, remote.available) {
        if (!b4898PreRollRequested || b4899PreRollTarget == null) return@LaunchedEffect
        if (!pairing.acceptWritten || !remote.available) {
            b4898PreRollGetNote = "DISCONNECTED: Pre-roll ${b4899PreRollTarget ?: "?"} unverified; check recorder"
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(900L)
        var launched = false
        for (pass in 0 until 45) {
            if (!b4898PreRollRequested || !pairing.acceptWritten || !remote.available) break
            val s = vm.gatt.b4846CodecGetAll.value
            if (s.runId > b4898PreRollBeforeRun) { launched = true; break }
            if (!s.running && vm.gatt.b4846StartCodecGetAll()) {
                launched = true
                android.util.Log.i("B4898PrerollSet", "READONLY_POST_SET_GET_ADMITTED pass=$pass")
                break
            }
            kotlinx.coroutines.delay(300L)
        }
        b4898PreRollGetNote = if (launched)
            "Post-SET read-only Codec/Pre-roll GET requested; wait for typed 0x8135"
        else "NO POST-SET GET ADMISSION: manual Codec Refresh GET required; SET unverified"
    }
    LaunchedEffect(getAll.runId, getAll.running, getAll.fieldValue["preroll"],
        getAll.fieldStatus["preroll"], b4898PreRollRequested) {
        if (!b4898PreRollRequested || getAll.runId <= b4898PreRollBeforeRun ||
            getAll.running || getAll.completed != getAll.total) return@LaunchedEffect
        val target = b4899PreRollTarget ?: return@LaunchedEffect
        val freshMatch = getAll.fieldStatus["preroll"] == "RX_APP_DECODED" &&
            getAll.fieldValue["preroll"] == target
        val verdict = if (freshMatch)
            "PRE-ROLL $target GET MATCH (fresh 0x8135). Confirm recorder physically " +
                "$target and refresh again after reconnect. Hardware validation pending."
        else "PRE-ROLL $target SET UNVERIFIED: new GET did not confirm target. " +
            "Inspect recorder, restore safely if needed, NO automatic retry."
        b4898PreRollGetNote = verdict
        lastSetMessage = verdict
        B4875ControlEvidence.status[CF.PREROLL] = verdict
        b4898PreRollRequested = false
        b4899PreRollTarget = null
        singleSetInFlight = false
        android.util.Log.i("B4899PrerollSet", "POST_GET_COMPLETE target=$target matched=$freshMatch " +
            "run=${getAll.runId} rx=${getAll.fieldValue["preroll"]} " +
            "PHYSICAL_CONFIRM_REQUIRED=true")
    }

    // B48.71 only accepts a NEW completed typed RecordFormat+Pulldown GET;
    // PacketLink transport completion and generic ACK are NOT format success.
    LaunchedEffect(formatProof, requestedFormatSet) {
        val target = requestedFormatSet
        if (singleSetInFlight && target != null && formatAdmission.phase == "TX_QUEUED" &&
            formatProof.runId > formatSetBeforeRun) {
            val expected = b48100FormatBody(target)
            val matched = expected != null && formatProof.width == 1920 &&
                formatProof.height == 1080 &&
                formatProof.receivedHex.replace(" ", "").uppercase() == expected
            singleSetInFlight = false
            requestedFormatSet = null
            lastSetMessage = if (matched)
                "FORMAT POST-GET MATCH: $target, linked Pulldown ${draftPulldownForFormat(target)}. " +
                    "PHYSICAL recorder check and MANUAL RESTORE still required."
            else "FORMAT SET NOT VERIFIED: recorder returned rate=${formatProof.rateCode} " +
                "mode=${formatProof.linkedPulldownId}, expected $target. " +
                "Inspect physical recorder and restore; NO retry."
            // The actual pending FORMAT/PULLDOWN target is a combined 0x013D;
            // neither UI control is promoted to success from ACK alone.
            B4875ControlEvidence.status[requestedFormatAction ?: CF.FORMAT] = lastSetMessage
            requestedFormatAction = null
            android.util.Log.i("B4871FormatSet", "POST_GET " +
                "match=$matched expected=$target rate=${formatProof.rateCode} " +
                "pulldown=${formatProof.linkedPulldownId} runId=${formatProof.runId} " +
                "RESTORE_PENDING")
        }
    }
    LaunchedEffect(formatAdmission.phase, formatAdmission.reason, requestedFormatSet) {
        if (requestedFormatSet != null) {
            when (formatAdmission.phase) {
                "WAIT_IDLE" -> lastSetMessage = "Format SET WAITING: ${formatAdmission.reason}"
                "TX_QUEUED" -> lastSetMessage = "Format SET queued, waiting fresh 0x813C; NOT success yet"
                "NO_TX_REJECTED", "NO_TX_CANCELLED", "NO_TX_BUSY_TIMEOUT" -> {
                    singleSetInFlight = false
                    requestedFormatSet = null
                    lastSetMessage = "FORMAT NOT TRANSMITTED: ${formatAdmission.phase} " +
                        "${formatAdmission.reason}. No retry in this app session."
                    B4875ControlEvidence.status[requestedFormatAction ?: CF.FORMAT] = lastSetMessage
                    requestedFormatAction = null
                    android.util.Log.w("B4873FormatSet",lastSetMessage)
                }
            }
        }
    }
    // B48.73: one bounded, read-only post-SET Codec GET. Never resends SET.
    // B48.77: a 0x013B family switch may restart the recorder and interrupt BLE.
    // Resume READ-ONLY GET after a new pairing/Remote-ready state, never retry SET.
    LaunchedEffect(requestedCodecSet, pairing.acceptWritten, remote.available) {
        if (requestedCodecSet == null || !pairing.acceptWritten || !remote.available) return@LaunchedEffect
        kotlinx.coroutines.delay(if (b4877RestartPending) 1800L else 900L)
        var admitted = false
        for (attempt in 0 until 100) {
            if (!vm.tcsPairingState.value.acceptWritten ||
                !vm.tcsRemoteState.value.available) return@LaunchedEffect
            val now = vm.gatt.b4846CodecGetAll.value
            if (now.runId > b4873CodecSetBeforeRun) {
                admitted = true // fresh GET already in progress
                break
            }
            if (!now.running && vm.gatt.b4846StartCodecGetAll()) {
                admitted = true
                android.util.Log.i("B4873CodecSet","POST_SET_GET_ADMITTED noSetRetry=true")
                break
            }
            kotlinx.coroutines.delay(160L)
        }
        b4873CodecPostGetStatus = if (admitted) "Fresh post-SET Codec GET requested" else
            "Read-only post-SET GET not admitted, manually refresh Codec; SET NOT VERIFIED"
    }
    // A setter ACK is NOT success. These are the existing GET-backed mirrors.
    // Native setter starts a fresh InputExtended readback. Track that newer
    // generation, but NEVER promote retained old values to post-SET proof.
    LaunchedEffect(inputExtended.generation, requestedInputSet) {
        if (requestedInputSet?.first in listOf("triggerSource", "triggerEnabled") &&
            inputExtended.generation > b4862SourcePreGetGeneration) {
            triggerReadGeneration = inputExtended.generation
        }
    }
    LaunchedEffect(verified, inputSetter, inputExtended, freshTriggerPair) {
        val targetCodec = requestedCodecSet
        val targetInput = requestedInputSet
        if (singleSetInFlight && targetCodec != null && verified == targetCodec &&
            getAll.runId > b4873CodecSetBeforeRun &&
            getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED") {
            singleSetInFlight = false
            requestedCodecSet = null
            b4877RestartPending = false
            lastSetMessage = "CODEC READBACK MATCH: requested profile/color tuple returned by recorder. " +
                "Physical recorder check and MANUAL RESTORE still required."
            val attemptedControl = requestedCodecAction ?: B4872CodecPilotGate.attemptedBy ?: CF.FAMILY
            B4875ControlEvidence.status[attemptedControl] = lastSetMessage
            requestedCodecAction = null
            android.util.Log.i("B4872CodecSet", "GET_MATCHED_PHYSICAL_RESTORE_PENDING")
        }
        val nativeConfirmed = targetInput != null && inputSetter.confirmed &&
            inputSetter.key == targetInput.first && inputSetter.requestedValue == targetInput.second
        // B48.68 false timeout: 0x8069 and 0x806A both arrived in generation 5
        // BEFORE the unrelated 17-probe collector finished. Requiring
        // !inputExtended.running blocked a genuine paired typed GET match.
        // The new-generation typed maps exclude retained old cache values.
        val pairedAfterSet = inputExtended.generation > b4862SourcePreGetGeneration &&
            freshTriggerPair
        val actualSource = shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"])
        val actualEnabled = when (triggerFromInput) { "Off" -> 0; "On" -> 1; else -> null }
        val requestedValuePresent = when (targetInput?.first) {
            "triggerSource" -> actualSource == targetInput?.second
            "triggerEnabled" -> actualEnabled == targetInput?.second
            else -> false
        }
        if (singleSetInFlight && nativeConfirmed && pairedAfterSet && requestedValuePresent) {
            singleSetInFlight = false
            val kind = targetInput?.first
            requestedInputSet = null
            val previousMode = when (b4864BeforeEnabled) { "Off" -> 0; "On" -> 1; else -> null }
            val modeChangedDuringSourceSet = kind == "triggerSource" && previousMode != null &&
                actualEnabled != previousMode
            val sourceChangedDuringModeSet = kind == "triggerEnabled" &&
                b4864BeforeSource != null && actualSource != b4864BeforeSource
            lastSetMessage = (when {
                modeChangedDuringSourceSet -> "SOURCE GET MATCH, BUT Trigger changed on recorder " +
                    "($previousMode -> $actualEnabled). This is NOT an independent Trigger SET. "
                sourceChangedDuringModeSet -> "TRIGGER GET MATCH, recorder Source changed " +
                    "($b4864BeforeSource -> $actualSource) while in Auto mode. "
                else -> "POST-GET MATCH for $kind. "
            }) + "Trigger=" + (if (actualEnabled == 1) "Auto" else "Off") +
                ", Source ID=$actualSource. PHYSICAL CHECK and MANUAL RESTORE REQUIRED."
            android.util.Log.i("B4869TriggerSet", "NEW_GENERATION_PAIRED_GET_MATCH key=$kind " +
                "source=$actualSource enabled=$actualEnabled beforeSource=$b4864BeforeSource " +
                "beforeEnabled=$b4864BeforeEnabled modeChangedOnSource=$modeChangedDuringSourceSet " +
                "sourceChangedOnMode=$sourceChangedDuringModeSet PHYSICAL_RESTORE_PENDING")
        } else if (singleSetInFlight && targetInput != null && !inputSetter.busy &&
            inputSetter.key == targetInput.first && !inputSetter.confirmed &&
            inputSetter.requestedValue == targetInput.second) {
            singleSetInFlight = false
            requestedInputSet = null
            lastSetMessage = "SET NOT VERIFIED: ${inputSetter.status}. Do NOT retry. " +
                "Inspect recorder, manually restore original, capture evidence."
            android.util.Log.w("B4864TriggerSet", "SET_NOT_CONFIRMED key=${targetInput.first}")
        }
    }
    LaunchedEffect(singleSetInFlight) {
        if (singleSetInFlight) {
            kotlinx.coroutines.delay(if (requestedFormatSet != null || b4877RestartPending) 105000L else
                if (requestedInputSet != null) 45000L else 30000L)
            if (singleSetInFlight) {
                // Inspect current StateFlow after the delay, not the stale
                // Compose snapshot captured when this coroutine began.
                val target = requestedInputSet
                val formatTarget = requestedFormatSet
                val prerollTimedOut = b4898PreRollRequested
                val timedOutControl = if (prerollTimedOut) CF.PREROLL
                    else if (formatTarget != null) requestedFormatAction
                    else requestedCodecAction
                val formatNow = vm.gatt.b4871FormatRx.value
                val now = vm.gatt.inputExtendedSnapshot.value
                val setterNow = vm.gatt.inputSetterState.value
                val newGen = now.generation > b4862SourcePreGetGeneration
                val freshRequested = when (target?.first) {
                    "triggerSource" -> now.responseTypes["triggerSource"] == 0x8069 &&
                        shogunTriggerSourceId(now.rawPayloads["triggerSource"]) == target.second
                    "triggerEnabled" -> now.responseTypes["triggerEnabled"] == 0x806A &&
                        now.values["triggerEnabled"] == if (target.second == 1) "On" else "Off"
                    else -> false
                }
                val nativeMatch = target != null && !setterNow.busy && setterNow.confirmed &&
                    setterNow.key == target.first && setterNow.requestedValue == target.second
                val partial = target != null && newGen && freshRequested && nativeMatch
                singleSetInFlight = false
                requestedCodecSet = null
                b4877RestartPending = false
                requestedInputSet = null
                requestedFormatSet = null
                b4898PreRollRequested = false
                val prerollTargetAtTimeout = b4899PreRollTarget
                b4899PreRollTarget = null
                lastSetMessage = if (prerollTimedOut) {
                    "PRE-ROLL $prerollTargetAtTimeout POST-SET GET TIMEOUT: fresh target GET missing. " +
                        "Inspect recorder; no automatic retry or restore."
                } else if (formatTarget != null) {
                    "FORMAT SET UNVERIFIED / NO FRESH MATCHED GET. Latest typed proof " +
                        "run=${formatNow.runId}, rate=${formatNow.rateCode}, " +
                        "mode=${formatNow.linkedPulldownId}. Inspect and restore; no retry."
                } else if (partial) {
                    "TARGET GET MATCH (${target?.first}), but independent companion GET " +
                        "was incomplete. PHYSICAL CHECK + RESTORE REQUIRED. No automatic retry."
                } else {
                    "SET NOT VERIFIED: requested typed GET/ACK incomplete; check recorder " +
                        "and restore. No automatic retry."
                }
                if (timedOutControl != null) {
                    B4875ControlEvidence.status[timedOutControl] = lastSetMessage
                }
                requestedFormatAction = null
                requestedCodecAction = null
                android.util.Log.w("B4869TriggerSet", if (partial)
                    "PARTIAL_TARGET_GET_MATCH_COMPANION_MISSING"
                    else "SET_NOT_VERIFIED_TIMEOUT")
            }
        }
    }
    LaunchedEffect(pairing.acceptWritten) {
        if (!pairing.acceptWritten) {
            if (b4877RestartPending && singleSetInFlight && requestedCodecSet != null) {
                // A recorder restart is not an ACK and must not discard the
                // expected tuple. A reconnect permits only a fresh GET.
                lastSetMessage = "Codec restart/disconnect observed; waiting for manual reconnect " +
                    "and fresh typed recorder GET. NO SET retry; not yet confirmed."
                android.util.Log.w("B4877RestartSet", "LINK_LOST_EXPECT_FRESH_GET NO_AUTO_RETRY")
            } else {
                singleSetInFlight = false
                requestedCodecSet = null
                requestedInputSet = null
                requestedFormatSet = null
                b4898PreRollRequested = false
                b4899PreRollTarget = null
                b48103PrerollAdmissionTarget = null
                confirmationField = null
                recordingStoppedConfirmed = false
                lastSetMessage = "Disconnected: no active SET"
            }
        }
    }

    Column(Modifier.fillMaxSize().background(CBg)
        .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("RECORDER CODEC", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(when {
                    !freshCodec -> "Awaiting verified recorder codec"
                    codecLatestReadSucceeded -> "Current session recorder readback"
                    else -> "Last verified in this connection"
                }, color = CSecondary, fontSize = 11.sp)
            }
            Text(when {
                getAll.running -> "SYNCING"
                freshCodec && codecLatestReadSucceeded -> "LIVE"
                freshCodec -> "CACHED"
                else -> "AUTO"
            }, color = if (freshCodec && codecLatestReadSucceeded) CCyan else CSecondary,
                fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Same compact hierarchy as Audio/Output: debug evidence stays in
        // logcat and does not become a separate oversized module card.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Recorder state", color = CSecondary, fontSize = 11.sp)
            Text(when {
                getAll.running -> "SYNCING"
                freshCodec && codecLatestReadSucceeded -> "READ BACK"
                freshCodec -> "LAST VERIFIED"
                getAll.phase.startsWith("WAIT_MTU") -> "NEGOTIATING BLE"
                getAll.phase == "MTU_NOT_READY" -> "MTU NOT READY"
                else -> "NOT VERIFIED"
            }, color = if (freshCodec && codecLatestReadSucceeded) CCyan else CSecondary, fontSize = 11.sp,
                fontWeight = FontWeight.Bold)
        }
        if (getAll.running || lastGetAction != "Automatic codec GET not yet started") {
            Text("${getAll.phase}  •  ${getAll.completed}/${getAll.total} GET steps",
                color = CSecondary, fontSize = 10.sp)
        }

        // Top of CODEC: recorder information is always visible before codec selectors.
        // Space Remaining will only become a live value when its own GET mapping
        // and hardware RX are verified; do not substitute an operator-observed time.
        CSectionLabel("RECORDER INFORMATION")
        // A user-observed 04:13:16 is NOT a GET result; never hardcode it.
        CInfoRow("Time Remaining", extra.timeRemaining ?: "GET not verified")
        CInfoRow("Space Remaining", "GET not verified")
        // B48.125: separate, short sheets. Both select ONE shared linked pair.
        // Neither tap transmits. Pulldown never independently writes the recorder.
        CSettingRow(CF.FORMAT, deviceValue(CF.FORMAT), preview[CF.FORMAT],
            linkedDetail = pairedRecord.pulldown) {
            b48124PulldownFilter = preview[CF.PULLDOWN]?.takeIf {
                preview[CF.FORMAT] == null
            }
            sheet = CF.FORMAT
        }
        CSettingRow(CF.PULLDOWN, pairedRecord.pulldown, preview[CF.PULLDOWN]) {
            sheet = CF.PULLDOWN
        }
        Text("Separate selectors, linked result. One confirmed SET changes the " +
            "Format/Pulldown pair together; no independent Pulldown write.",
            color = CSecondary, fontSize = 10.sp)

        CSectionLabel("RECORDING CODEC")
        CSettingRow(CF.FAMILY, deviceValue(CF.FAMILY), preview[CF.FAMILY]) {
            preview.clear(); sheet = CF.FAMILY
        }
        CSettingRow(CF.PROFILE, deviceValue(CF.PROFILE), preview[CF.PROFILE]) {
            preview.clear(); sheet = CF.PROFILE
        }
        CSettingRow(CF.COLOR, deviceValue(CF.COLOR), preview[CF.COLOR]) {
            preview.clear(); sheet = CF.COLOR
        }

        CSectionLabel("INDIVIDUAL SET EVIDENCE")
        listOf(CF.FORMAT, CF.PULLDOWN, CF.FAMILY, CF.PROFILE, CF.COLOR).forEach { control ->
            Text("${control.title}: ${B4875ControlEvidence.display(control)}",
                color = CSecondary, fontSize = 10.sp)
        }
        Text("B48.124: Format/Pulldown linked draft and ONE guarded 0x013D pilot. " +
            "H.265 Profiles and Color remain frozen; Pre-roll unchanged. " +
            "Only fresh recorder GET plus physical verification proves format SET.",
            color = Color(0xFFFFC27A), fontSize = 11.sp)

        // B48.92: 0x013A received no 0x813A RX in live B48.91 evidence.
        // Replace its misleading diagnostic button with the already-proven
        // sequential read-only GET owner: 0x0643, 0x0135, 0x013C.
        // This launches no SET and performs no direct write outside existing GET.
        Button(onClick = {
            val admitted = vm.gatt.b4846StartCodecGetAll()
            b4892ManualGetStatus = if (admitted)
                "Read-only refresh queued: Codec / Pre-roll / Format + Pulldown"
            else "GET busy/not admitted; no recorder settings changed"
            android.util.Log.i("B4892CodecUI", "VERIFIED_GET_REFRESH admitted=$admitted " +
                "runBefore=${getAll.runId} noSet=true")
        }, enabled = pairing.acceptWritten && remote.available &&
            !getAll.running && !singleSetInFlight) {
            Text("Refresh recorder Codec GET")
        }
        Text("Read-only requests: 0x0643 Codec + Profile + Color; " +
            "0x0135 Pre-roll; 0x013C Record Format + Pulldown. " +
            "No 0x013A diagnostic or SET is sent by this button.",
            color = CSecondary, fontSize = 10.sp)
        Text(b4892ManualGetStatus, color = CSecondary, fontSize = 10.sp)
        Text("GET run ${getAll.runId}: Codec=${getAll.fieldStatus["currentCodec"] ?: "NOT_STARTED"}; " +
            "Pre-roll=${getAll.fieldStatus["preroll"] ?: "NOT_STARTED"}; " +
            "Format=${getAll.fieldStatus["recordFormat"] ?: "NOT_STARTED"}; " +
            "Pulldown=${getAll.fieldStatus["pulldown"] ?: "NOT_STARTED"}",
            color = CSecondary, fontSize = 10.sp)

        CSectionLabel("RECORD CONFIGURATION")
        CSettingRow(CF.PREROLL, deviceValue(CF.PREROLL), preview[CF.PREROLL]) { sheet = CF.PREROLL }
        // B48.70: Trigger Detect Off/Auto and Trigger Source now belong to INPUT.
        // CODEC has no Trigger or Trigger Source settings, sheets, or SET entry.
        if (requestedCodecSet != null) Text(b4873CodecPostGetStatus,
            color = CSecondary, fontSize = 11.sp)
        Text("B48.100 VERIFIED: Pre-roll ON (08 01) and OFF (08 00) both passed fresh " +
            "0x8135 GET and physical recorder checks. One attempt per direction per process; " +
            "no automatic repeat.", color = Color(0xFFFFC27A), fontSize = 11.sp)
        if (b48103PrerollAdmissionTarget != null) {
            Text("PRE-ROLL ${b48103PrerollAdmissionTarget}: waiting up to 12s for native idle; ZERO SET sent until admitted",
                color = Color(0xFFFFC27A), fontSize = 11.sp)
        }
        Text(b4898PreRollGetNote, color = CSecondary, fontSize = 11.sp)
        Text(lastSetMessage, color = if (singleSetInFlight) CCyan else CSecondary,
            fontSize = 11.sp, modifier = Modifier.padding(bottom = 15.dp))
    }

    val field = sheet
    if(field != null) {
        val value = deviceValue(field)
        val items = choices(field)
        // One reusable sheet style for all Codec options, matching Output/Audio.
        com.atomosremote.nativeapp.ui.theme.UnifiedRecorderSheet(onDismissRequest = { sheet = null },
            containerColor = Color(0xFF06161B), contentColor = Color.White) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text(field.title,
                    fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CURRENT VALUE", color = CSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(if (field == CF.TRIGGER && value != null) "VERIFIED TYPED GET"
                        else if (value != null) "READ BACK" else "UNAVAILABLE",
                        color = if (value != null) CCyan else CSecondary, fontSize = 10.sp)
                }
                Text(value ?: "Not reported by recorder", color = Color.White,
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (field == CF.FORMAT || field == CF.PULLDOWN) {
                    val selectedFormat = preview[CF.FORMAT]
                    val selectedMode = preview[CF.PULLDOWN]
                    Text(if (field == CF.FORMAT)
                            "Linked Pulldown: ${selectedMode ?: pairedRecord.pulldown ?: "Not read"}"
                        else "Linked Record Format: ${selectedFormat ?: pairedRecord.recordFormat ?: "Choose format"}",
                        color = CCyan, fontSize = 12.sp)
                    Text("Draft: ${selectedFormat ?: "Choose Record Format"}  /  " +
                        "${selectedMode ?: "Choose Pulldown"}",
                        color = CSecondary, fontSize = 11.sp)
                    Text("SET: ${b48712FormatReviewBlocker()}",
                        color = if (isIndividuallySettable(CF.FORMAT)) CCyan
                            else Color(0xFFFFC27A), fontSize = 11.sp)
                    // A blocked SET should NEVER silently disappear behind a sheet;
                    // expose exact reason and let operator obtain fresh READ-only data.
                    Button(onClick = {
                        val started = vm.gatt.b4846StartCodecGetAll()
                        android.util.Log.i("B48125FormatUI", "REFRESH_GET field=$field started=$started")
                    }, enabled = pairing.acceptWritten && remote.available &&
                        !getAll.running && !singleSetInFlight) {
                        Text("Refresh recorder GET")
                    }
                    Text(if (freshPulldownModeList)
                            "Pulldown support checked for this codec"
                        else "Supported Pulldown list not current. GET modes before SET.",
                        color = if (freshPulldownModeList) CCyan else CSecondary, fontSize = 11.sp)
                    Button(onClick = {
                        val fresh = getAll.runId > 0 && !getAll.running &&
                            getAll.completed == getAll.total &&
                            getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED" &&
                            getAll.fieldStatus["pulldown"] == "RX_APP_RAW_ENUM"
                        if (fresh && b48103PulldownModeGetPendingRun == -1) {
                            b48103PulldownModeGetPendingRun = getAll.runId
                            b48103PulldownModeGetNote = "Waiting for read-only mode list GET"
                        } else {
                            b48103PulldownModeGetNote = "GET modes blocked: refresh codec GET first"
                        }
                        android.util.Log.i("B48125FormatUI",
                            "MODE_GET_REQUEST field=$field fresh=$fresh run=${getAll.runId} noSET=true")
                    }, enabled = pairing.acceptWritten && remote.available &&
                        !getAll.running && pulldownModeOptions.status != "WAITING_RX" &&
                        !singleSetInFlight && b48103PulldownModeGetPendingRun == -1) {
                        Text("GET supported Pulldown modes")
                    }
                    if (b48103PulldownModeGetNote.isNotBlank())
                        Text(b48103PulldownModeGetNote, color = CSecondary, fontSize = 10.sp)
                }
                val statusKey = when(field) {
                    CF.FORMAT -> "recordFormat"
                    CF.FAMILY, CF.PROFILE, CF.COLOR -> "currentCodec"
                    CF.PULLDOWN -> "pulldown"
                    CF.PREROLL -> "preroll"
                    CF.TRIGGER -> "trigger"
                    CF.SOURCE -> "source"
                }
                Text(if (field == CF.TRIGGER || field == CF.SOURCE) {
                    val fieldFresh = if (field == CF.TRIGGER) b4869FreshMode else b4869FreshSource
                    "GET: ${if (fieldFresh) "FRESH_TYPED_RX" else triggerReadStatus}"
                } else "GET: ${getAll.fieldStatus[statusKey] ?: "NOT_STARTED"}",
                    color = CSecondary, fontSize = 10.sp)
                if (field == CF.PREROLL) {
                    Text("Recorder: ${getAll.fieldValue["preroll"] ?: "Not read"}  |  " +
                        "Selected: ${preview[CF.PREROLL] ?: "None"}",
                        color = CSecondary, fontSize = 11.sp)
                    Text(if (isIndividuallySettable(CF.PREROLL))
                            "READY: choose On/Off, then Confirm SET"
                        else b48101PrerollGateReason(),
                        color = if (isIndividuallySettable(CF.PREROLL)) CCyan
                            else Color(0xFFFFC27A), fontSize = 11.sp)
                    Button(onClick = {
                        val accepted = vm.gatt.b4846StartCodecGetAll()
                        android.util.Log.i("B48101PrerollGate",
                            "READONLY_GET_BUTTON accepted=$accepted run=${getAll.runId}")
                    }, enabled = pairing.acceptWritten && remote.available &&
                        !getAll.running && !singleSetInFlight) {
                        Text("Refresh GET")
                    }
                }
                HorizontalDivider(color = CEdge)
                if (field == CF.FORMAT) {
                    Text("CHOOSE RECORD FORMAT",
                        color = CCyan, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold)
                    if (b48124PulldownFilter != null) {
                        Text("Pulldown filter: ${b48124PulldownFilter}. " +
                            "Choose the matching frame rate below.",
                            color = CCyan, fontSize = 11.sp)
                        Button(onClick = { b48124PulldownFilter = null }) {
                            Text("Show all Record Formats")
                        }
                    }
                }
                if(items.isEmpty()) {
                    Text(if (field == CF.FORMAT) "No format matches selected Pulldown."
                        else "No choices available for this control.",
                        color = CSecondary, fontSize = 12.sp)
                } else items.forEach { item ->
                    val isActual = if (field == CF.FORMAT) item == pairedRecord.recordFormat
                        else if (field == CF.PULLDOWN) item == pairedRecord.pulldown
                        else item == value
                    val isDraft = preview[field] == item
                    val protocolOnly = field == CF.SOURCE && !isPhysicalShogunSourceChoice(item)
                    Row(Modifier.fillMaxWidth()
                        .border(1.dp, if (isDraft || isActual) CCyan else CEdge, RoundedCornerShape(11.dp))
                        .background(if (isDraft || isActual) CSelected else Color(0xFF071216), RoundedCornerShape(11.dp))
                        .clickable {
                            // B48.73: choosing a supported option goes DIRECTLY to
                            // local Review/Confirm. This click NEVER transmits a SET.
                            preview[field] = item
                            b48112ShowSetDetails = false
                            b4874DialogFeedback = ""
                            when (field) {
                                CF.FORMAT -> {
                                    draftPulldownForFormat(item)?.let { preview[CF.PULLDOWN] = it }
                                    b48124PulldownFilter = draftPulldownForFormat(item)
                                    android.util.Log.i("B48124LinkedFormat",
                                        "FORMAT_PREVIEW format=$item mode=${preview[CF.PULLDOWN]} " +
                                        "candidateTX=${b48100FormatBody(item) != null} noTX=true")
                                    recordingStoppedConfirmed = false
                                    b48712UnmappedConfirmed = false
                                    confirmationField = CF.FORMAT
                                }
                                CF.PULLDOWN -> {
                                    b48124PulldownFilter = item
                                    val linked = draftFormatsForPulldown(item)
                                    val oldDraft = preview[CF.FORMAT]
                                    val compatible = when {
                                        oldDraft in linked -> oldDraft
                                        pairedRecord.recordFormat in linked -> pairedRecord.recordFormat
                                        linked.size == 1 -> linked.first()
                                        else -> null
                                    }
                                    if (compatible == null) preview.remove(CF.FORMAT)
                                    else preview[CF.FORMAT] = compatible
                                    recordingStoppedConfirmed = false
                                    b48712UnmappedConfirmed = false
                                    // Mode alone with ambiguous rates opens NO confirmation;
                                    // use the Format selector from THIS separate sheet.
                                    confirmationField = if (compatible != null)
                                        CF.PULLDOWN else null
                                    android.util.Log.i("B48125FormatUI",
                                        "PULLDOWN_PREVIEW mode=$item candidate=$compatible " +
                                        "prior=$oldDraft supported=${freshPulldownModeList && b48124ModeId(item) in pulldownModeOptions.options} " +
                                        "noTX=true")
                                }
                                CF.FAMILY -> {
                                    // Family-only action: choose documented default
                                    // profile for target family, preserve verified color.
                                    preview.remove(CF.PROFILE); preview.remove(CF.COLOR)
                                    recordingStoppedConfirmed = false
                                    b4872FamilySwitchConfirmed = false
                                    confirmationField = CF.FAMILY
                                }
                                CF.PROFILE -> {
                                    // Profile-only action: preserve current family/color.
                                    preview.remove(CF.FAMILY); preview.remove(CF.COLOR)
                                    recordingStoppedConfirmed = false
                                    b48107RawRiskConfirmed = false
                                    confirmationField = CF.PROFILE
                                }
                                CF.COLOR -> {
                                    // Color-only action: preserve current family/profile.
                                    preview.remove(CF.FAMILY); preview.remove(CF.PROFILE)
                                    recordingStoppedConfirmed = false
                                    confirmationField = CF.COLOR
                                }
                                CF.PREROLL -> {
                                    recordingStoppedConfirmed = false
                                    confirmationField = CF.PREROLL
                                    android.util.Log.i("B48101PrerollGate",
                                        "PREVIEW_SELECTED target=$item " +
                                        "current=${getAll.fieldValue["preroll"]} " +
                                        "run=${getAll.runId} gate=${b48101PrerollGateReason()}")
                                }
                                CF.SOURCE, CF.TRIGGER -> Unit // Input tab owns these controls
                                else -> sheet = null
                            }
                        }
                        .padding(horizontal = 15.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(item, color = if(isDraft || isActual) CCyan else Color.White, fontSize = 13.sp)
                        Text(if (isActual) "DEVICE" else if (isDraft) "TO CONFIRM" else
                            if (protocolOnly) "UNTESTED" else "○",
                            color = if(isActual || isDraft) CCyan else CSecondary, fontSize = 10.sp)
                    }
                }
                if (field == CF.PULLDOWN) {
                    // The Pulldown sheet contains ONLY modes, never format rows.
                    // Keep a compatible draft if one exists; no guessed framerate.
                    val mode = preview[CF.PULLDOWN]
                    val linked = mode?.let { draftFormatsForPulldown(it) } ?: emptyList()
                    Text(if (linked.isEmpty()) "Choose Pulldown above"
                        else "Compatible: ${linked.joinToString(" / ")}",
                        color = CSecondary, fontSize = 11.sp)
                    if (preview[CF.FORMAT] !in linked && linked.isNotEmpty()) {
                        Text("Select a matching Record Format. Pulldown alone cannot " +
                            "choose between several frame rates.",
                            color = Color(0xFFFFC27A), fontSize = 11.sp)
                    }
                    Button(onClick = {
                        b48124PulldownFilter = mode
                        sheet = CF.FORMAT
                    }, enabled = !singleSetInFlight) {
                        Text("Choose linked Record Format")
                    }
                }
                if (field in listOf(CF.TRIGGER, CF.SOURCE, CF.FORMAT, CF.PULLDOWN)) {
                    Button(
                        onClick = {
                            recordingStoppedConfirmed = false
                            b48712UnmappedConfirmed = false
                            b4872FamilySwitchConfirmed = false
                            b4865ProtocolOnlyConfirmed = false
                            android.util.Log.i("B4872ReviewGate",
                                "OPEN field=$field formatBlocker=${b48712FormatReviewBlocker()} " +
                                    "codecBlocker=${b4874CodecReviewReason(field)}")
                            confirmationField = field
                        },
                        // Review is a LOCAL dialog and never sends a recorder SET.
                        // Do not grey it solely because a full read-only GET is
                        // still running. The actual SEND remains strictly gated.
                        enabled = !singleSetInFlight &&
                            (if (field == CF.FORMAT || field == CF.PULLDOWN)
                                preview[CF.FORMAT] in linkedRecordFormatDrafts
                             else pairing.acceptWritten && remote.available &&
                                !getAll.running && !inputSetter.busy &&
                                isIndividuallySettable(field)),
                        colors = ButtonDefaults.buttonColors(containerColor = CCyan,
                            contentColor = CCard)
                    ) { Text(when(field) {
                        CF.FORMAT -> "Review Record Format SET"
                        CF.PULLDOWN -> "Review linked Pulldown SET"
                        CF.FAMILY -> "Review ONE Codec SET"
                        CF.SOURCE -> "Review ONE Source SET"
                        CF.TRIGGER -> "Review ONE Trigger SET"
                        else -> "Review individual SET"
                    }) }
                }
                Text(if (field == CF.FORMAT || field == CF.PULLDOWN)
                    "B48.125: two separate sheets. Selection changes local draft only. " +
                        "One combined 0x013D trial after Review and approval, " +
                        "only for two known GET-mirrored target pairs. No retry."
                    else if (field == CF.SOURCE)
                        "All 11 official IDs have a REAL, independent 0x006C SET path. " +
                            "Extra confirmation is required for device-untested camera IDs. " +
                            "Source selection NEVER sends 0x006E Trigger SET. " +
                            "If recorder changes Trigger, the paired GET flags that change."
                    else if (field == CF.TRIGGER)
                        "Off and Auto are separate physical recorder modes: 0x806A " +
                            "reports 0=Off, 1=Auto. Choosing HDMI Source does not set Auto. " +
                            "This is a ONE-ATTEMPT independent 0x006E pilot, allowed only " +
                            "when a fresh Source ID 7/8 is present; Auto from Source None " +
                            "previously failed and remains BLOCKED. Recorder may reject."
                    else if (field == CF.PREROLL)
                        "B48.100 Pre-roll ON and OFF hardware-verified on 25 Nov. " +
                            "Each user-initiated SET requires fresh 0x8135 before and after; " +
                            "no automatic retry or restore."
                    else if (field in listOf(CF.FAMILY, CF.PROFILE, CF.COLOR))
                        "B48.121: H.265 profiles, H.265 Color and non-RAW Family are manual " +
                            "guarded SET trials, NOT recorder-verified fixes. Fresh 0x8643 " +
                            "GET, CmdResponse and physical check required. " +
                            "No retry. Review: ${b4874CodecReviewReason(field)}"
                    else "Preview only until you explicitly review and confirm a single SET.",
                    color = CSecondary, fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 20.dp))
            }
        }
    }

    // Two-step operator confirmation. No automatic retries and no optimistic state changes.
    val confirming = confirmationField
    if (confirming != null) {
        val b48112CompactConfirm = confirming == CF.PREROLL ||
            (confirming == CF.PROFILE && actualFamily == "H.265")
        val desiredDescription = when (confirming) {
            CF.FAMILY, CF.PROFILE, CF.COLOR -> {
                val tuple = codecSetTuple(confirming)
                val ref = refOf(tuple?.first)
                if (tuple != null && ref != null)
                    "${ref.family} ${ref.profile}, ${formats[tuple.second]} (single ${confirming.title} action)"
                else "${preview[confirming] ?: "No selection"} (not currently settable)"
            }
            CF.PULLDOWN -> "${preview[CF.PULLDOWN] ?: "No mode"} via linked Record Format ${preview[CF.FORMAT] ?: "none"}"
            else -> preview[confirming] ?: "Unavailable"
        }
        AlertDialog(
            onDismissRequest = {
                confirmationField = null
                recordingStoppedConfirmed = false
                b48712UnmappedConfirmed = false
                b4872FamilySwitchConfirmed = false
                b4865ProtocolOnlyConfirmed = false
            },
            title = { Text(if (b48112CompactConfirm) "Confirm SET" else "Confirm one recorder SET") },
            text = {
                if (b48112CompactConfirm && !b48112ShowSetDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${confirming.title}: ${deviceValue(confirming) ?: "Not read"}  →  " +
                            "${preview[confirming] ?: "No selection"}", fontSize = 13.sp)
                        val b48112Gate = if (confirming == CF.PREROLL)
                            b48101PrerollGateReason() else b4874CodecReviewReason(CF.PROFILE)
                        Text(if (b48112Gate.startsWith("READY"))
                                "Ready for one guarded SET. Verify on recorder after sending."
                            else b48112Gate,
                            fontSize = 11.sp, color = if (b48112Gate.startsWith("READY"))
                                CCyan else Color(0xFFFFC27A))
                        if (confirming == CF.PROFILE) {
                            Text("H.265 LQ / MQ / HQ / XQ: one new profile SET only. " +
                                "All different advertised pairs selectable; previous Android CmdError still unresolved.",
                                fontSize = 11.sp, color = CSecondary)
                        }
                        if (b4874DialogFeedback.isNotBlank()) Text(
                            b4874DialogFeedback, fontSize = 11.sp, color = Color(0xFFFFC27A))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = recordingStoppedConfirmed &&
                                    (confirming != CF.PROFILE || b48110H265PilotConfirmed),
                                onCheckedChange = { approved ->
                                    recordingStoppedConfirmed = approved
                                    if (confirming == CF.PROFILE)
                                        b48110H265PilotConfirmed = approved
                                }
                            )
                            Text("Recording stopped. I approve ONE SET, no automatic retry.",
                                fontSize = 12.sp)
                        }
                        Button(onClick = { b48112ShowSetDetails = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CEdge)) {
                            Text("Details")
                        }
                    }
                } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (b48112CompactConfirm) {
                        Button(onClick = { b48112ShowSetDetails = false },
                            colors = ButtonDefaults.buttonColors(containerColor = CEdge)) {
                            Text("Short view")
                        }
                    }
                    Text("Setting: ${confirming.title}\nRequested: $desiredDescription\n" +
                        "Current: ${deviceValue(confirming) ?: "Not read"}\n" +
                        "Recorder state will change only if the recorder accepts this command.")
                    Text("CONTROL STATUS: ${B4875ControlEvidence.display(confirming)}",
                        color = CSecondary, fontSize = 11.sp)
                    // B48.114: H.265 PROFILE uses its independent B48.110 native gate;
                    // do not display the obsolete B48.106 generic hold for this one pilot.
                    if (!(confirming == CF.FAMILY ||
                          (confirming == CF.COLOR && actualFamily == "H.265") ||
                          (confirming == CF.PROFILE && actualFamily == "H.265"))) {
                        B4875ControlEvidence.protocolHold(confirming, b48106ProfileReady())?.let { proofHold ->
                            Text(proofHold, color = Color(0xFFFFC27A), fontSize = 12.sp)
                        }
                    }
                    if (b4874DialogFeedback.isNotBlank()) Text(
                        b4874DialogFeedback, color = Color(0xFFFFC27A), fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recordingStoppedConfirmed,
                            onCheckedChange = { recordingStoppedConfirmed = it })
                        Text("I confirmed recording is STOPPED and the device can safely change settings.",
                            fontSize = 12.sp)
                    }
                    if (confirming == CF.PREROLL) {
                        Text("B48.101 ${b48101PrerollGateReason()}",
                            color = if (isIndividuallySettable(CF.PREROLL)) CCyan
                                else Color(0xFFFFC27A), fontSize = 11.sp)
                    }
                    if (confirming == CF.FORMAT || confirming == CF.PULLDOWN) {
                        Text("Format/Pulldown SEND gate: ${b48712FormatReviewBlocker()} " +
                            "| Admission: ${formatAdmission.phase} ${formatAdmission.reason}",
                            color = if (isIndividuallySettable(CF.FORMAT)) CCyan
                                else Color(0xFFFFC27A), fontSize = 11.sp)
                        if (!isIndividuallySettable(CF.FORMAT)) {
                            Button(onClick = {
                                val admitted = vm.gatt.b4846StartCodecGetAll()
                                android.util.Log.i("B4872ReviewGate", "READONLY_GET_FROM_REVIEW admitted=$admitted")
                                confirmationField = null
                            }, enabled = pairing.acceptWritten && remote.available &&
                                !getAll.running && !singleSetInFlight) {
                                Text("Refresh recorder GET before SET")
                            }
                        }
                    }
                    if (confirming in listOf(CF.FAMILY, CF.PROFILE, CF.COLOR) &&
                        preview[CF.FAMILY] != null && preview[CF.FAMILY] != actualFamily) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = b4872FamilySwitchConfirmed,
                                onCheckedChange = { b4872FamilySwitchConfirmed = it })
                            Text("I explicitly authorize ONE experimental 0x013F " +
                                "restart-capable family change. The target default profile " +
                                "and current verified color will be included. The recorder " +
                                "may reboot or disconnect. I will reconnect, verify its " +
                                "physical codec and restore manually. NO AUTO-RETRY.",
                                color = Color(0xFFFFC27A), fontSize = 11.sp)
                        }
                    }
                    if (confirming in listOf(CF.FAMILY, CF.PROFILE, CF.COLOR)) {
                        if (confirming == CF.PROFILE) {
                            Text("B48.123: H.265 LQ(50), MQ(51), HQ(52), XQ(53) touch-to-select " +
                                "profile SET trials (only fresh advertised targets). " +
                                "All different profile pairs selectable; Android CmdError still unresolved. " +
                                "0x013F SET payload is still experimental and may return CmdError. " +
                                "No automatic retry. ProRes / DNxHD / RAW unchanged.",
                                color = Color(0xFFFFC27A), fontSize = 11.sp)
                            if (actualFamily == "H.265") {
                                Text(
                                    "Current Record Format: " + (pairedRecord.recordFormat ?: "GET not verified") +
                                        " / Pulldown " + (pairedRecord.pulldown ?: "unverified") +
                                        ". Do not change format to satisfy an assumed Mac condition.",
                                    color = if (b48117H265HdP5994Readback) CCyan
                                        else Color(0xFFFFC27A), fontSize = 11.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = b48110H265PilotConfirmed,
                                        onCheckedChange = { b48110H265PilotConfirmed = it })
                                    Text("I approve ONE experimental H.265 same-family profile SET " +
                                        "from the fresh current profile to my selected target. " +
                                        "I will check the recorder and fresh GET after SET. " +
                                        "No automatic retry or rollback SET.",
                                        color = Color(0xFFFFC27A), fontSize = 11.sp)
                                }
                            }
                            // B48.108: human-readable, read-only H.265 proof matrix.
                            // This is NOT SET capability or permission to retry CmdError(0).
                            if (actualFamily == "H.265") {
                                Text("B48.108 H.265 LIVE READ-ONLY diagnostic: " +
                                    "current=${verified?.first}/${verified?.second}, " +
                                    "GET run=${getAll.runId}, " +
                                    "status=${getAll.fieldStatus["currentCodec"]}, " +
                                    "completed=${getAll.completed}/${getAll.total}",
                                    color = CSecondary, fontSize = 11.sp)
                                listOf(
                                    Triple("LQ", 16, 50), Triple("MQ", 17, 51),
                                    Triple("HQ", 18, 52), Triple("XQ", 19, 53)
                                ).forEach { (name, logical, raw) ->
                                    val supported = vm.gatt.b48106ProfileAdvertised(getAll.runId, logical)
                                    Text("H.265 $name: wire=$raw, " +
                                        "capability=${if (supported) "ADVERTISED_IN_THIS_GET" else "NOT_ADVERTISED_IN_THIS_GET"}",
                                        color = if (supported) CCyan else CSecondary,
                                        fontSize = 11.sp)
                                }
                                Button(
                                    onClick = {
                                        val supported = listOf(16, 17, 18, 19)
                                            .map { logical ->
                                                "${logical + 34}:${vm.gatt.b48106ProfileAdvertised(getAll.runId, logical)}"
                                            }.joinToString(",")
                                        android.util.Log.i("B48108H265Probe",
                                            "READ_ONLY_H265_GET run=${getAll.runId} " +
                                            "fresh=$freshCodec status=${getAll.fieldStatus["currentCodec"]} " +
                                            "currentLogical=${verified?.first} depth=${verified?.second} " +
                                            "capabilitiesRaw=$supported noSet=true " +
                                            "macTxStillRequired=true")
                                    },
                                    enabled = freshCodec && getAll.fieldStatus["currentCodec"] == "RX_APP_DECODED"
                                ) { Text("Log H.265 GET proof (no SET)") }
                                Text("H.265 profile SET: any different advertised LQ/MQ/HQ/XQ target. " +
                                    "After ACK2 + newer matching recorder GET, another MANUAL selection " +
                                    "is allowed. Check physical recorder after every change.",
                                    color = Color(0xFFFFC27A), fontSize = 11.sp)
                            }
                            if (actualFamily == "ProRes RAW") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = b48107RawRiskConfirmed,
                                        onCheckedChange = { b48107RawRiskConfirmed = it })
                                    Text("RAW profile change is EXPERIMENTAL. Recorder must " +
                                        "already be physically in ProRes RAW with compatible " +
                                        "camera/input and activation. It may request a reboot. " +
                                        "I will verify/reconnect and restore manually. No retry.",
                                        color = Color(0xFFFFC27A), fontSize = 11.sp)
                                }
                            }
                            if (actualFamily == "H.265") {
                                Text("B48.123: Previous H.265 profile automatically re-arms only " +
                                    "after correlated ACK2 and a NEW completed matching codec GET. " +
                                    "Still verify recorder physically after every touch SET. " +
                                    "No automatic transmission or retries.",
                                    color = CSecondary, fontSize = 11.sp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = b48106PreviousPhysicalConfirmed,
                                        onCheckedChange = { b48106PreviousPhysicalConfirmed = it })
                                    Text("I physically checked the PREVIOUS profile SET. If I switched " +
                                        "to another codec family using the recorder, I checked that " +
                                        "too. A fresh matching recorder GET is mandatory.",
                                        color = CSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                        if (confirming in listOf(CF.FAMILY, CF.COLOR)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = b48106PreviousPhysicalConfirmed,
                                    onCheckedChange = { b48106PreviousPhysicalConfirmed = it })
                                Text("I checked the PREVIOUS codec SET physically and refreshed the GET " +
                                    "before another independent action.",
                                    color = CSecondary, fontSize = 11.sp)
                            }
                        }
                        Text("Codec SEND gate: ${b4874CodecReviewReason(confirming)}",
                            color = CSecondary, fontSize = 11.sp)
                    }
                    if (confirming in listOf(CF.FORMAT, CF.PULLDOWN) && b48712UnmappedTuple()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = b48712UnmappedConfirmed,
                                onCheckedChange = { b48712UnmappedConfirmed = it })
                            Text("The full recorder GET currently reports rate " +
                                "${formatProof.rateCode} / pulldown ID ${formatProof.linkedPulldownId}, " +
                                "not one of the three mapped presets. I checked the physical " +
                                "recorder and approve ONE experimental change and manual restore.",
                                color = Color(0xFFFFC27A), fontSize = 11.sp)
                        }
                    }
                    if (confirming == CF.SOURCE &&
                        b4864SourceChoiceId(preview[CF.SOURCE]) !in physicalShogunTriggerIds) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = b4865ProtocolOnlyConfirmed,
                                onCheckedChange = { b4865ProtocolOnlyConfirmed = it })
                            Text("This camera source ID has a real 0x006C SET path, but this " +
                                "Shogun model has not yet accepted it in a physical test. " +
                                "It may be rejected. I approve ONE attempt and restore.",
                                color = CSecondary, fontSize = 11.sp)
                        }
                    }
                    Text((when (confirming) {
                        CF.FORMAT, CF.PULLDOWN -> "B48.124 ONE experimental 0x013D linked-pair SET " +
                            "after exact typed GET and current supported-mode list. " +
                            "Prior 0x013D SET was unverified; stop on failure. "
                        CF.FAMILY -> "Family SET held: previous 0x013F codec-family change returned CmdError (0). "
                        CF.PROFILE -> if (actualFamily == "H.265")
                            "B48.123 H.265 LQ/MQ/HQ/XQ: any advertised profile via touch. Re-arm ONLY after ACK2 and fresh matching GET. "
                            else "B48.107: ProRes/DNxHD/RAW paths unchanged. "
                        CF.COLOR -> "B48.121 H.265 color0/1/2 controlled one-shot; other codec families remain held. "
                        CF.PREROLL -> "B48.100 0x0136 ON (08 01) and OFF (08 00) " +
                            "are VERIFIED by fresh Android GET and physical recorder. "
                        CF.SOURCE -> "B48.68 sends ONLY Source SET 0x006C for ID1..11. " +
                            "Recorder may independently change Off/Auto. No Trigger SET chain. "
                        CF.TRIGGER -> "B48.68 sends ONLY Off/Auto SET 0x006E on Source ID7/8. " +
                            "Previously failed Auto-from-None remains blocked. No Source SET chain. "
                        else -> ""
                    }) + (when (confirming) {
                        CF.FORMAT, CF.PULLDOWN -> "Record Format and Pulldown form ONE linked 0x813C GET tuple. " +
                            "A format selection proposes ONE 0x013D command; Pulldown is never a second SET. " +
                            "No automatic retry. Verify both physical values."
                        CF.FAMILY -> "B48.122 family target is a SINGLE codec+color tuple: " +
                            "${codecSetTuple(CF.FAMILY)?.let { refOf(it.first)?.family + " / " + (formats.getOrNull(it.second) ?: "unknown color") } ?: "not validated"}. " +
                            "The previous H.265 color is NOT blindly reused. Code5 requires physical restart + GET."
                        CF.PROFILE -> "B48.123 keeps recorder-accepted explicit Color field 2 even when zero. " +
                            "Send one selected profile SET only. Confirm 0x813F ACK code2, fresh " +
                            "0x8643 selected raw ID and physical recorder. For reverse/next profile, " +
                            "refresh GET and confirm the previous physical state. No auto retry."
                        CF.COLOR -> "B48.121 Color 0->1 and 1->2 confirmed. B48.122 tests explicit zero 10 00 " +
                            "for 2->0. Fresh GET, physical check and manual restore required."
                        CF.PREROLL -> "ONE SET per direction per native GattClient lifetime, fresh typed 0x8135 target GET, " +
                            "physical confirmation required. No automatic retry or restore."
                        else -> "ONE SET attempt only; both new typed Source and Trigger " +
                            "GETs, physical verification and MANUAL restore are required."
                    }),
                        fontSize = 11.sp, color = CSecondary)
                }
                } // end B48.112 collapsible detail/compact confirmation
            },
            confirmButton = {
                // B48.74: never gray-out a SET button; a click with unmet
                // prerequisites performs ZERO recorder TX and shows the reason.
                Button(
                    enabled = true,
                    onClick = {
                        // B48.114: log exact H.265 gate at the user click, not a generic
                        // B48.106 PROFILE HOLD; no GattClient, PacketLink or wire changes.
                        if (confirming == CF.PROFILE && actualFamily == "H.265") {
                            val attempt = codecSetTuple(CF.PROFILE)
                            val nativeGate = if (attempt == null) "H265_TARGET_TUPLE_MISSING" else
                                vm.gatt.b48121CodecTrialGateReason(
                                    getAll.runId, "H265_PROFILE", attempt.first, attempt.second,
                                    b48106PreviousPhysicalConfirmed)
                            android.util.Log.i("B48114H265Gate",
                                "CONFIRM_CLICK from=${verified?.first}/${verified?.second} " +
                                    "selected=${preview[CF.PROFILE]} tuple=$attempt nativeGate=$nativeGate " +
                                    "uiReady=${b48106ProfileReady()} getRun=${getAll.runId} " +
                                    "getRunning=${getAll.running} getDone=${getAll.completed}/${getAll.total} " +
                                    "codecStatus=${getAll.fieldStatus["currentCodec"]} " +
                                    "paired=${pairing.acceptWritten} remote=${remote.available} " +
                                    "singleSetInFlight=$singleSetInFlight inputBusy=${inputSetter.busy} " +
                                    "h265HdP5994Readback=$b48117H265HdP5994Readback " +
                                    "formatRun=${formatProof.runId} fmtRaw=${formatProof.receivedHex} " +
                                    "stoppedApproved=$recordingStoppedConfirmed h265Approved=$b48110H265PilotConfirmed")
                        }
                        val b48121ControlledAction = (confirming == CF.PROFILE && actualFamily == "H.265") ||
                            confirming == CF.FAMILY || (confirming == CF.COLOR && actualFamily == "H.265")
                        val blocker = when {
                            // B48.121 has its own native same-run capability/physical gate.
                            // All unmodified codecs and Format/Pre-roll retain old holds.
                            !b48121ControlledAction &&
                                B4875ControlEvidence.protocolHold(confirming, b48106ProfileReady()) != null ->
                                B4875ControlEvidence.protocolHold(confirming, b48106ProfileReady())
                            confirming == CF.FAMILY && preview[CF.FAMILY] == actualFamily ->
                                "Restart pilot is for a different verified Codec family only"
                            !recordingStoppedConfirmed -> "Confirm recording STOPPED first"
                            !pairing.acceptWritten || !remote.available -> "Recorder not paired or disconnected"
                            singleSetInFlight -> "Previous SET still pending or waiting for GET"
                            confirming == CF.PROFILE && actualFamily == "ProRes RAW" &&
                                !b48107RawRiskConfirmed -> "Explicit experimental RAW risk approval required"
                            confirming == CF.PROFILE && actualFamily == "H.265" &&
                                !b48110H265PilotConfirmed -> "Approve one experimental H.265 profile SET first"
                            confirming in listOf(CF.FORMAT, CF.PULLDOWN) &&
                                b48712UnmappedTuple() && !b48712UnmappedConfirmed ->
                                "Unmapped raw format requires physical recorder confirmation"
                            confirming == CF.FAMILY && preview[CF.FAMILY] != actualFamily &&
                                !b4872FamilySwitchConfirmed -> "Approve default-profile family switch checkbox"
                            confirming == CF.PREROLL && !isIndividuallySettable(CF.PREROLL) ->
                                b48101PrerollGateReason()
                            // B48.118 actual H.265 four-profile native gate, only one attempt.
                            // Failed exact pairs remain blocked; native transport unchanged.
                            confirming == CF.PROFILE && actualFamily == "H.265" &&
                                !isIndividuallySettable(CF.PROFILE) -> {
                                val t = codecSetTuple(CF.PROFILE)
                                val reason = if (t == null) "H265_TARGET_OR_FRESH_GET_MISSING" else
                                    vm.gatt.b48121CodecTrialGateReason(
                                        getAll.runId, "H265_PROFILE", t.first, t.second,
                                        b48106PreviousPhysicalConfirmed)
                                "H.265 NOT transmitted: $reason. Refresh Codec GET / wait for idle; " +
                                    "no automatic SET or retry."
                            }
                            confirming in listOf(CF.FAMILY, CF.PROFILE, CF.COLOR) &&
                                !isIndividuallySettable(confirming) -> b4874CodecReviewReason(confirming)
                            confirming in listOf(CF.FORMAT, CF.PULLDOWN) &&
                                !isIndividuallySettable(CF.FORMAT) -> b48712FormatReviewBlocker()
                            confirming == CF.SOURCE &&
                                b4864SourceChoiceId(preview[CF.SOURCE]) !in physicalShogunTriggerIds &&
                                !b4865ProtocolOnlyConfirmed -> "Approve untested camera Source warning first"
                            confirming in listOf(CF.TRIGGER, CF.SOURCE) &&
                                !isIndividuallySettable(confirming) -> "Trigger/Source fresh GET or one-shot gate not ready"
                            else -> null
                        }
                        if (confirming == CF.PREROLL) {
                            android.util.Log.i("B48101PrerollGate",
                                "CONFIRM_CLICK current=${getAll.fieldValue["preroll"]} " +
                                "target=${preview[CF.PREROLL]} run=${getAll.runId} " +
                                "status=${getAll.fieldStatus["preroll"]} " +
                                "stopConfirmed=$recordingStoppedConfirmed " +
                                "formatPhase=${formatAdmission.phase} " +
                                "blocker=${blocker ?: "NONE"}")
                        }
                        if (blocker != null) {
                            lastSetMessage = "SET NOT TRANSMITTED: $blocker"
                            if (confirming == CF.FORMAT || confirming == CF.PULLDOWN)
                                android.util.Log.w("B48125FormatUI", "FORMAT_NO_TX reason=$blocker " +
                                    "format=${preview[CF.FORMAT]} mode=${preview[CF.PULLDOWN]} " +
                                    "getRun=${getAll.runId} formatRun=${formatProof.runId} " +
                                    "modesStatus=${pulldownModeOptions.status} " +
                                    "modesFrom=${pulldownModeOptions.sourceGetRunId} " +
                                    "admission=${formatAdmission.phase}/${formatAdmission.reason}")
                            B4875ControlEvidence.status[confirming] = lastSetMessage
                            b4874DialogFeedback = lastSetMessage
                            android.util.Log.w("B4875SetProof", "CONTROL=$confirming $lastSetMessage")
                        } else {
                        val queued = when (confirming) {
                            CF.PREROLL -> {
                                val target = preview[CF.PREROLL]
                                // Do not call native SET immediately: B48.102 had a
                                // valid fresh 0x8135, but transient GATT idle=false.
                                // One explicit confirmation arms a bounded admission
                                // window; ONLY a safe native queue emits 0x0136.
                                val approved = target in listOf("On", "Off") &&
                                    b48103PrerollAdmissionTarget == null
                                if (approved) {
                                    b48103PrerollAdmissionRun = getAll.runId
                                    b48103PrerollAdmissionTarget = target
                                    B4875ControlEvidence.status[CF.PREROLL] =
                                        "B48.103 waiting for native idle to send ONE 0x0136 $target; NO TX yet"
                                    b4898PreRollGetNote = "Pre-roll $target pending safe idle; no command sent yet"
                                } else {
                                    B4875ControlEvidence.status[CF.PREROLL] =
                                        "Pre-roll request NOT armed; invalid target or already pending"
                                }
                                android.util.Log.i("B48103PrerollAdmission",
                                    "OPERATOR_APPROVAL_ARMED=$approved target=$target fromRun=${getAll.runId} " +
                                        "noSetUntilSafeIdle=true")
                                approved
                            }
                            CF.FORMAT, CF.PULLDOWN -> {
                                val target = preview[CF.FORMAT]
                                val allowed = target != null && isIndividuallySettable(CF.FORMAT)
                                if (!allowed || target == null) false else {
                                    val beforeRun = formatProof.runId
                                    val ok = vm.gatt.b4873RequestFormatSet(target)
                                    if (ok) {
                                        requestedFormatSet = target
                                        requestedFormatAction = confirming
                                        formatSetBeforeRun = beforeRun
                                        B4875ControlEvidence.status[confirming] =
                                            "TX REQUESTED; awaiting actual 0x013D transport and new typed GET, not success"
                                    } else {
                                        B4875ControlEvidence.status[confirming] =
                                            "NOT TRANSMITTED: format GATT admission rejected"
                                    }
                                    android.util.Log.i("B4871FormatSet", "FORMAT_ONE_ATTEMPT " +
                                        "target=$target beforeRun=$beforeRun admitted=$ok " +
                                        "linkedPulldown=${draftPulldownForFormat(target)}")
                                    ok
                                }
                            }
                            CF.TRIGGER -> {
                                val target = when (preview[CF.TRIGGER]) { "Off" -> 0; "Auto" -> 1; else -> null }
                                val admitted = target != null && b4864CanPilotTrigger()
                                if (!admitted || target == null) false else {
                                    B4864TriggerPilotGate.attempted = true
                                    b4862SourcePreGetGeneration = inputExtended.generation
                                    b4864BeforeSource = shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"])
                                    b4864BeforeEnabled = triggerFromInput
                                    val ok = vm.gatt.setOfficialInputTriggerEnabled(target == 1)
                                    if (ok) requestedInputSet = "triggerEnabled" to target
                                    android.util.Log.i("B4868TriggerSet", "MODE_ONE_ATTEMPT " +
                                        "target=$target preGeneration=$b4862SourcePreGetGeneration " +
                                        "beforeSource=$b4864BeforeSource beforeMode=$b4864BeforeEnabled admitted=$ok")
                                    ok
                                }
                            }
                            CF.SOURCE -> {
                                val target = b4864SourceChoiceId(preview[CF.SOURCE])
                                val accepted = target != null && b4864CanPilotSource()
                                if (!accepted || target == null) false else {
                                    B4864TriggerPilotGate.attempted = true
                                    b4862SourcePreGetGeneration = inputExtended.generation
                                    b4864BeforeSource = shogunTriggerSourceId(inputExtended.rawPayloads["triggerSource"])
                                    b4864BeforeEnabled = triggerFromInput
                                    val ok = vm.gatt.setOfficialInputTriggerSource(target)
                                    if (ok) requestedInputSet = "triggerSource" to target
                                    android.util.Log.i("B4868TriggerSet", "SOURCE_ONE_ATTEMPT " +
                                        "target=$target preGeneration=$b4862SourcePreGetGeneration " +
                                        "sourceBefore=$b4864BeforeSource admitted=$ok")
                                    ok
                                }
                            }
                            CF.FAMILY, CF.PROFILE, CF.COLOR -> {
                                val tuple = codecSetTuple(confirming)
                                if (tuple == null || (!b48121ControlledAction &&
                                    confirming != CF.PROFILE && B4872CodecPilotGate.attempted) ||
                                    (confirming == CF.FAMILY && preview[CF.FAMILY] == actualFamily)) false else {
                                    // B48.80: don't consume one-shot BEFORE native admission.
                                    // A true queue result claims the gate for the app process;
                                    // ATT TX / recorder acceptance are still unverified.
                                    // B48.84: H.265 HQ family pilot uses 0x013F normal picker once; no fallback.
                                    val restartPilot = confirming == CF.FAMILY // B48.87 FAMILY is held
                                    val ok = if (b48121ControlledAction)
                                        vm.gatt.b48121SetCodecTrialOnce(getAll.runId,
                                            when (confirming) {
                                                CF.FAMILY -> "FAMILY"
                                                CF.COLOR -> "H265_COLOR"
                                                else -> "H265_PROFILE"
                                            }, tuple.first, tuple.second, b48106PreviousPhysicalConfirmed)
                                    else if (confirming == CF.PROFILE)
                                        vm.gatt.b48106SetSameFamilyProfileOnce(getAll.runId,
                                            tuple.first, tuple.second, b48106PreviousPhysicalConfirmed)
                                    else if (restartPilot)
                                        vm.gatt.activateOfficialCodecProfile(tuple.first, tuple.second)
                                    else vm.gatt.sendOfficialCodecProfile(tuple.first, tuple.second)
                                    b4877RestartPending = ok && restartPilot
                                    if (ok) {
                                        if (confirming != CF.PROFILE && !b48121ControlledAction) {
                                            B4872CodecPilotGate.attempted = true
                                            B4872CodecPilotGate.attemptedBy = confirming
                                        } else {
                                            // B48.121 requires new fresh GET + renewed physical approval.
                                            b48106PreviousPhysicalConfirmed = false
                                        }
                                        b4873CodecSetBeforeRun = getAll.runId
                                        requestedCodecSet = tuple
                                        requestedCodecAction = confirming
                                        B4875ControlEvidence.status[confirming] =
                                            "B48.121 guarded codec SET requested (0x013F E8); " +
                                                "awaiting CmdResponse and fresh 0x8643, physical check. NOT success"
                                    } else {
                                        B4875ControlEvidence.status[confirming] =
                                            "NOT TRANSMITTED: native codec action/idle/capability gate rejected; no SET sent"
                                    }
                                    if (confirming == CF.PROFILE && actualFamily == "H.265") {
                                        android.util.Log.i("B48121CodecPilot", "ONE_H265_PROFILE " +
                                            "target=${tuple.first}/${tuple.second} admitted=$ok " +
                                            "approved=$b48110H265PilotConfirmed noAutoRetry=true")
                                    }
                                    if (confirming == CF.PROFILE && actualFamily == "ProRes RAW") {
                                        android.util.Log.i("B48107RawSet", "ONE_RAW_PROFILE_PILOT " +
                                            "target=${tuple.first}/${tuple.second} admitted=$ok " +
                                            "rawRiskConfirmed=$b48107RawRiskConfirmed noAutoRetry=true")
                                    }
                                    android.util.Log.i("B48106ProfileSet", "ONE_SAME_FAMILY_PROFILE " +
                                        "opcode=0x013F logical=${tuple.first} bitDepth=${tuple.second} " +
                                        "admitted=$ok action=$confirming family=${refOf(tuple.first)?.family} " +
                                        "noAutoRetry=true")
                                    ok
                                }
                            }
                            else -> false
                        }
                        lastSetMessage = if (queued) {
                            if (confirming in listOf(CF.FORMAT, CF.PULLDOWN))
                                "ONE format+pulldown SET requested; waiting for safe GATT idle, NO_TX until accepted"
                            else if (confirming == CF.PREROLL)
                                "Pre-roll ${preview[CF.PREROLL]} operator-approved. Waiting for safe idle; NO SET yet."
                            else if (confirming == CF.FAMILY)
                                "ONE experimental family 0x013F SET queued with family-specific color; code5 may require reboot. " +
                                    "Refresh typed GET and verify physically. NOT confirmed."
                            else if (confirming == CF.PROFILE)
                                "ONE same-family profile 0x013F E8 queued. " +
                                    "Fresh 0x8643 and physical check mandatory; NO auto retry."
                            else "One SET queued for ${confirming.title}; awaiting recorder GET, NOT confirmed"
                        } else "SET NOT admitted. No recorder change verified; inspect gate/evidence."
                        singleSetInFlight = queued
                        b4874DialogFeedback = if (queued && confirming == CF.PREROLL)
                            "Pre-roll admission pending; ONE SET only after native safe idle, NOT yet transmitted"
                        else if (queued) "ONE SET requested; NOT hardware-confirmed" else
                            "SET NOT TRANSMITTED: native admission rejected; inspect GET/transport"
                        android.util.Log.i("B4855CodecSet", if (queued) "ONE_SET_QUEUED" else "SET_BLOCKED")
                        confirmationField = null
                        recordingStoppedConfirmed = false
                        b48712UnmappedConfirmed = false
                        b4872FamilySwitchConfirmed = false
                        b4865ProtocolOnlyConfirmed = false
                        b48110H265PilotConfirmed = false
                        if (queued) sheet = null
                        }
                    }
                ) { Text(if (b48112CompactConfirm) "Confirm SET" else when(confirming) {
                    CF.FORMAT -> "Send ONE Record Format SET"
                    CF.PULLDOWN -> "Send ONE Pulldown-Linked SET"
                    CF.FAMILY -> "Send ONE Codec SET"
                    CF.PROFILE -> "Send ONE Profile SET"
                    CF.COLOR -> "Send ONE Color SET"
                    CF.PREROLL -> "Send ONE Pre-roll ${preview[CF.PREROLL] ?: "?"} SET"
                    else -> "Send ONE SET"
                }) }
            },
            dismissButton = {
                Button(onClick = {
                    confirmationField = null
                    b48112ShowSetDetails = false
                    recordingStoppedConfirmed = false
                }, colors = ButtonDefaults.buttonColors(containerColor = CEdge)) { Text("Cancel") }
            },
            containerColor = Color(0xFF06161B),
            textContentColor = Color.White,
            titleContentColor = Color.White
        )
    }
}

@Composable
private fun CSectionLabel(label: String) {
    Text(label, color = CSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
private fun CSettingRow(field: CF, actual: String?, draft: String?,
    linkedDetail: String? = null, loading: Boolean = false, onClick: () -> Unit) {
    val detail = when (field) {
        CF.FORMAT -> "Linked recording standard / frame rate"
        CF.FAMILY -> "Current recording codec"
        CF.PROFILE -> "Compression profile from recorder"
        CF.COLOR -> "Bit depth and chroma format"
        CF.PULLDOWN -> "Pulldown mode"
        CF.PREROLL -> "Recorder pre-roll"
        CF.TRIGGER -> "Recording trigger state"
        CF.SOURCE -> "Trigger source"
    }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CCard),
        // Audio/Output use a muted outline, not a bright border on every row.
        border = BorderStroke(1.dp, CEdge)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Text("◇", color = CCyan, fontSize = 18.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(field.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(if (field == CF.FORMAT) {
                    if (draft != null) "Selected: $draft  ·  Pulldown: " +
                        (draftPulldownForFormat(draft) ?: "unverified")
                    else "Linked Pulldown: ${linkedDetail ?: "not read"}"
                } else if (draft != null) "Selected for review: $draft" else detail,
                    color = CSecondary, fontSize = 11.sp, maxLines = 2)
            }
            Text(actual ?: if (loading) "Reading..." else "Not read",
                color = if(actual != null) CCyan else CSecondary,
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (loading) "" else "›", color = Color.White, fontSize = 22.sp)
        }
    }
}

@Composable
private fun CInfoRow(label: String, value: String) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CCard), border = BorderStroke(1.dp, CEdge)) {
        Row(Modifier.fillMaxWidth().padding(17.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 13.sp)
            Text(value, color = if (value in listOf("Reading...", "Not reported", "GET pending")) CSecondary else CCyan, fontSize = 12.sp)
        }
    }
}


// B48.126: compact CODEC UI. The legacy screen is kept below as unreferenced
// source for byte-exact rollback; there are no additional recorder writers.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodecTopTabScreen(vm: AtomosViewModel, extra: CodecRecorderReadback = CodecRecorderReadback()) {
    val codec by vm.codecHardwareProfile.collectAsState()
    val get by vm.gatt.b4846CodecGetAll.collectAsState()
    val remaining by vm.gatt.b48178Remaining.collectAsState()
    val activation by vm.gatt.b48178Activation.collectAsState()
    val registrationUri = androidx.compose.ui.platform.LocalUriHandler.current
    val fmt by vm.gatt.b4871FormatRx.collectAsState()
    val admission by vm.gatt.b4873FormatAdmission.collectAsState()
    val b48133ModeList by vm.gatt.b48102PulldownModeList.collectAsState()
    val b48139Pulldown by vm.gatt.b48139PulldownState.collectAsState()
    val link by vm.tcsPairingState.collectAsState()
    val remote by vm.tcsRemoteState.collectAsState()
    val current = codec?.first?.let(::refOf)
    val depth = codec?.second
    val color = depth?.let { formats.getOrNull(it) }
    val connected = link.acceptWritten && remote.available
    val freshCodec = get.runId > 0 && !get.running && get.completed == get.total &&
        get.fieldStatus["currentCodec"] == "RX_APP_DECODED" && current != null
    val freshFormat = get.runId > 0 && fmt.runId == get.runId && !get.running &&
        get.completed == get.total && get.fieldStatus["pulldown"] == "RX_APP_RAW_ENUM"
    val b48133ModeFresh = freshCodec && freshFormat &&
        b48133ModeList.status == "RX_APP_DECODED" &&
        b48133ModeList.sourceGetRunId == get.runId
    val b48133Modes = if (b48133ModeFresh) b48133ModeList.options.toSet()
        else emptySet()
    val matchedKnown = if (freshFormat) b48100FormatName(fmt.receivedHex) else null
    val physicalH265HdP = current?.family == "H.265" && freshFormat &&
        fmt.receivedHex.replace(" ", "").uppercase() == "0A0A08800F10B808183B20001000"
    val formatDisplay = if (freshFormat)
        b48181FormatLabel(b48181NestedFormat(fmt.receivedHex, 1)) ?: "Format not mapped"
        else null
    // The current run's outer field 2 is authoritative, independent of format labels.
    // Never inherit a previous None from extra or a failed GET.
    val actualPulldown = if (freshFormat) when (fmt.linkedPulldownId) {
        0 -> "None"
        1 -> "2:2"
        2 -> "2:3"
        else -> "Not mapped (ID ${fmt.linkedPulldownId})"
    } else null
    val pair = CLinkedRecordState(formatDisplay, actualPulldown)
    var lastFormat by remember(connected) { mutableStateOf<CLinkedRecordState?>(pair.takeIf { freshFormat }) }
    LaunchedEffect(connected, freshFormat, pair) {
        if (!connected) lastFormat = null
        else if (freshFormat) lastFormat = pair
    }
    val cachedFormat = if (connected && fmt.runId > 0) b48181FormatLabel(b48181NestedFormat(fmt.receivedHex, 1)) else null
    val cachedMode = if (connected && fmt.runId > 0) when (fmt.linkedPulldownId) { 0 -> "None"; 1 -> "2:2"; 2 -> "2:3"; else -> null } else null
    val displayPair = if (connected && !freshFormat) lastFormat ?: CLinkedRecordState(cachedFormat, cachedMode) else pair
    LaunchedEffect(get.runId, freshFormat, fmt.receivedHex) {
        android.util.Log.i("B48176Pulldown", "READBACK run=${get.runId} proofRun=${fmt.runId} fresh=$freshFormat mode=${fmt.linkedPulldownId} display=$actualPulldown raw=${fmt.receivedHex}")
    }
    var sheet by remember { mutableStateOf<CF?>(null) }
    var formatFilter by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Tap a value to change it") }
    var waitingCodec by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var waitingCodecRun by remember { mutableStateOf(-1) }
    var b48129FamilyAck5 by remember { mutableStateOf(false) }
    var b48130RestartSubmitted by remember { mutableStateOf(false) }
    var b48130RestartDialogDeclined by remember { mutableStateOf(false) }
    // B48.135: native ACK5 state survives CODEC screen recreation. Never
    // infer reboot permission from an old UI string or stale local remember.
    val b48135NativeRebootPending by vm.gatt.b48135FamilyRebootPending.collectAsState()
    val b48135NativeRebootStage by vm.gatt.b48135FamilyRebootStage.collectAsState()
    var waitingFormat by remember { mutableStateOf<String?>(null) }
    var waitingFormatRun by remember { mutableStateOf(-1) }
    var selectedFormatIntent by remember { mutableStateOf<String?>(null) }
    var lastCompletedCodec by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingPreroll by remember { mutableStateOf<String?>(null) }
    val remainingBusy = connected && remaining.runId == get.runId && remaining.phase in
        setOf("TIME_WAIT", "SPACE_IDLE", "SPACE_WAIT")
    val formatReading = get.running || selectedFormatIntent != null || waitingFormat != null
    val codecReading = get.running || waitingCodec != null

    // B48.139 native pulldown GET readback is authoritative, no optimistic UI.
    LaunchedEffect(b48139Pulldown.phase, b48139Pulldown.seq,
        b48139Pulldown.observedMode) {
        if (b48139Pulldown.seq <= 0) return@LaunchedEffect
        status = when (b48139Pulldown.phase) {
            "WAIT_IDLE" -> "Pulldown request waiting for PacketLink idle..."
            "TX_QUEUED" -> "Pulldown transmitted; reading fresh recorder value..."
            "GET_MATCH" -> "Pulldown GET confirmed. Check physical recorder display."
            "GET_MISMATCH" -> "Pulldown not verified: recorder kept mode ID ${b48139Pulldown.observedMode}."
            "GET_TIMEOUT" -> "Pulldown GET timed out. Refresh CODEC before trying again."
            "NO_TX" -> "Pulldown not transmitted: ${b48139Pulldown.details}"
            else -> status
        }
    }

    // Adopt the connection prefetch, then recover a missing mandatory field
    // once on entry. Never re-send a SET or run during a pending restart.
    LaunchedEffect(vm, connected) {
        if (!connected) return@LaunchedEffect
        fun valid() = vm.tcsPairingState.value.acceptWritten && vm.tcsRemoteState.value.available &&
            vm.gatt.b48135FamilyRebootPending.value == null && waitingCodec == null &&
            waitingFormat == null && selectedFormatIntent == null && pendingPreroll == null &&
            vm.gatt.b48139PulldownState.value.phase !in setOf("WAIT_IDLE", "TX_QUEUED")
        suspend fun startOrAdopt(): Boolean = kotlinx.coroutines.withTimeoutOrNull(7000L) {
            while (valid()) {
                if (vm.gatt.b4846CodecGetAll.value.running || vm.gatt.b4846StartCodecGetAll())
                    return@withTimeoutOrNull true
                kotlinx.coroutines.delay(100L)
            }
            false
        } == true
        if (!startOrAdopt()) return@LaunchedEffect
        val finished = kotlinx.coroutines.withTimeoutOrNull(10000L) {
            while (valid() && vm.gatt.b4846CodecGetAll.value.running) kotlinx.coroutines.delay(80L)
            valid()
        } == true
        if (!finished) return@LaunchedEffect
        val result = vm.gatt.b4846CodecGetAll.value
        val incomplete = result.fieldStatus["currentCodec"] != "RX_APP_DECODED" ||
            result.fieldStatus["pulldown"] != "RX_APP_RAW_ENUM"
        if (incomplete && valid()) {
            val idle = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                while (valid() && (vm.gatt.b48178Remaining.value.phase == "TIME_WAIT" ||
                    vm.gatt.b48102PulldownModeList.value.status == "WAITING_RX")) kotlinx.coroutines.delay(80L)
                valid()
            } == true
            if (idle) {
                val queued = startOrAdopt()
                android.util.Log.i("B48181Codec", "ENTRY_INCOMPLETE_RECOVERY run=${result.runId} queued=$queued")
            }
        }
    }

    // Rehydrate pending restart when the operator comes back to CODEC tab.
    // The ACK5 ledger is owned by GATT, not the transient bottom sheet.
    LaunchedEffect(b48135NativeRebootPending, b48135NativeRebootStage) {
        val target = b48135NativeRebootPending
        when {
            target != null && b48135NativeRebootStage in
                listOf("ACK5_READY", "IDLE_TIMEOUT", "REMOTE_DISCONNECTED") -> {
                val isDnxAck3 = b48135NativeRebootStage == "ACK3_DNXHD_ACTIVATION_READY"
                if (waitingCodec == null) {
                    waitingCodec = target
                    waitingCodecRun = get.runId
                }
                b48129FamilyAck5 = true
                b48130RestartSubmitted = false
                status = if (isDnxAck3)
                    "Recorder returned DNxHD activation ACK3. Confirm one-time activation pilot; current codec unchanged."
                else "Family SET ACK5: restart required. Choose Restart now."
                android.util.Log.i("B48138DnxActivation", "RESTORED_NATIVE_PENDING target=$target " +
                    "stage=$b48135NativeRebootStage")
            }
            b48135NativeRebootStage == "WAIT_IDLE" -> {
                b48130RestartSubmitted = true
                b48129FamilyAck5 = false
                status = "Restart confirmed. Waiting for recorder transport to become idle..."
            }
            b48135NativeRebootStage == "TX_QUEUED" -> {
                b48130RestartSubmitted = true
                b48129FamilyAck5 = false
                status = "Restart command queued. Waiting for ACK1 and fresh recorder GET."
            }
            b48135NativeRebootStage == "ACK1_REBOOTING" -> {
                b48130RestartSubmitted = true
                b48129FamilyAck5 = false
                status = "Recorder returned rebooting ACK1. Reconnect and refresh."
            }
        }
    }

    // B48.133: request the official packed supported-mode list (0x013E)
    // once after each fresh codec GET; native transport guards control idle.
    // This is GET ONLY. Never use an old codec's mode list for a new family.
    LaunchedEffect(get.runId, freshCodec, freshFormat, connected) {
        if (!connected || !freshCodec || !freshFormat) return@LaunchedEffect
        repeat(65) {
            val modeNow = vm.gatt.b48102PulldownModeList.value
            if (modeNow.sourceGetRunId == get.runId &&
                modeNow.status in setOf("WAITING_RX", "RX_APP_DECODED", "RX_APP_INVALID", "TIMEOUT_NO_APP_RX"))
                return@LaunchedEffect
            if (vm.gatt.b48102ReadPulldownModesOncePerCodecGet()) return@LaunchedEffect
            kotlinx.coroutines.delay(250L)
        }
        android.util.Log.w("B48133ModeGET", "NO_MODE_GET currentRun=${get.runId} " +
            "noAutomaticFormatSET=true")
    }

    // Remaining values are independent of the Record Format decoder.
    // Native admission still protects the existing codec and mode-list GETs.
    LaunchedEffect(get.runId, freshCodec, freshFormat, connected) {
        if (!connected || !freshCodec) return@LaunchedEffect
        repeat(80) { pass ->
            if (vm.gatt.b48178Remaining.value.runId == get.runId) return@LaunchedEffect
            val modes = vm.gatt.b48102PulldownModeList.value
            val modeDone = modes.sourceGetRunId == get.runId &&
                modes.status in setOf("RX_APP_DECODED", "RX_APP_INVALID", "TIMEOUT_NO_APP_RX", "NO_TX_QUEUE_REJECTED")
            if ((modeDone || pass >= 4) && vm.gatt.b48178ReadRemainingForCodecRun(get.runId))
                return@LaunchedEffect
            kotlinx.coroutines.delay(100L)
        }
    }

    fun requestCodec(field: CF, item: String) {
        if (!freshCodec || !connected || codec == null) {
            status = "Recorder GET not ready. Refresh will read current values; no SET sent."
            if (connected && !get.running) vm.gatt.b4846StartCodecGetAll()
            return
        }
        val original = codec ?: return
        if (field == CF.FAMILY && item == current?.family) {
            status = "$item is already the active Codec Family"
            return
        }
        val tuple: Pair<Int, Int>? = when (field) {
            CF.FAMILY -> {
                // B48.132: Prefer established family defaults, but when a
                // recorder advertises only other profiles in that family use
                // its advertised member. Never fabricate an unsupported ID.
                // Each selection still sends one Family SET and requires
                // ACK5, the Restart dialog, ACK1 and fresh new-family GET.
                val candidates = when (item) {
                    "ProRes" -> listOf(4, 3, 2, 1, 5)
                    "DNxHD" -> listOf(7, 8, 6, 9)
                    "H.264" -> listOf(15, 14, 13)
                    "H.265" -> listOf(18, 17, 16, 19)
                    "ProRes RAW" -> listOf(11, 12)
                    else -> emptyList()
                }
                // B48.137: DNxHD 145/SQ and 220/HQ are 8-bit (depth=0),
                // while 220x/HQX is 10-bit (depth=1). B48.136 sent
                // 145/SQ wire11/depth1 and recorder twice replied CmdError(0).
                // Keep all other family targets and the proven ACK5/reboot flow
                // byte-exact. Each target is still recorder-advertised and
                // selected manually. Never auto retry another DNxHD tuple.
                val targetTuples: List<Pair<Int, Int>> = if (item == "DNxHD") {
                    listOf(7 to 0, 8 to 0, 6 to 0, 9 to 1)
                } else {
                    val familyDepth = if (item == "H.264") 2 else 0
                    candidates.map { it to familyDepth }
                }
                val available = targetTuples.filter { candidate ->
                    vm.gatt.b48106ProfileAdvertised(get.runId, candidate.first)
                }
                // Preserve B48.136 manual re-arm. After a CmdError(0), only
                // the operator's NEXT tap selects the next advertised tuple.
                val next = available.firstOrNull { candidate ->
                    !vm.gatt.b48133FamilyCandidateRejected(original, candidate)
                } ?: available.firstOrNull()
                if (item == "DNxHD") {
                    android.util.Log.i("B48137DnxFamily", "DNXHD_MANUAL_CANDIDATE from=$original " +
                        "available=$available selected=$next fromFreshGet=${get.runId} " +
                        "oneCommandAtATime=true autoRetry=false")
                }
                next
            }
            CF.PROFILE -> codecReferences.firstOrNull {
                it.family == current?.family && it.profile == item
            }?.logical?.let { id -> depth?.let { id to it } }
            CF.COLOR -> fmtId(item)?.let { newDepth -> original.first to newDepth }
            else -> null
        }
        if (tuple == null) {
            status = if (field == CF.FAMILY && item == "ProRes RAW")
                "ProRes RAW codec target unsupported in current device capabilities; no license status inferred."
            else "No additional advertised Family profile to try from this recorder state: $item. " +
                "A previous candidate may have returned CmdError (0); no automatic retry."
            return
        }
        if (tuple == original) { status = "$item is already the recorder value"; return }
        if (waitingCodec != null || waitingFormat != null || selectedFormatIntent != null) {
            status = "A SET or readback is pending. No second SET sent."
            return
        }
        val action = when (field) {
            CF.FAMILY -> "FAMILY"
            CF.COLOR -> "H265_COLOR"
            else -> "H265_PROFILE"
        }
        val previouslyVerified = lastCompletedCodec != null && lastCompletedCodec == original
        val reason = if (field == CF.PROFILE && current?.family != "H.265")
            vm.gatt.b48106ProfileGateReason(get.runId, tuple.first, tuple.second, previouslyVerified)
        else vm.gatt.b48121CodecTrialGateReason(get.runId, action,
            tuple.first, tuple.second, previouslyVerified)
        if (reason != "READY") {
            status = "SET not sent: $reason"
            android.util.Log.w("B48126CodecUI", "CODEC_NO_TX action=$field target=$tuple reason=$reason")
            return
        }
        // Preserve all existing GATT serializers and their native safety guards.
        val admitted = if (field == CF.PROFILE && current?.family != "H.265")
            vm.gatt.b48106SetSameFamilyProfileOnce(get.runId, tuple.first, tuple.second, previouslyVerified)
        else vm.gatt.b48121SetCodecTrialOnce(get.runId, action,
            tuple.first, tuple.second, previouslyVerified)
        status = if (admitted) "$item (${refOf(tuple.first)?.profile ?: "profile ID ${tuple.first}"}) requested. " +
            "Awaiting recorder ACK and fresh GET; not confirmed yet."
            else "SET not transmitted: recorder transport not ready"
        if (admitted && field == CF.FAMILY) {
            b48129FamilyAck5 = false
            b48130RestartSubmitted = false
            b48130RestartDialogDeclined = false
            status = "$item family change requested. Wait for recorder ACK; verify after restart if requested."
        }
        android.util.Log.i("B48126CodecUI", "DIRECT_TAP action=$field item=$item target=$tuple admitted=$admitted")
        if (admitted) {
            waitingCodec = tuple
            waitingCodecRun = get.runId
        }
    }

    // B48.133: format/pulldown are independently selected but ONE 0x013D
    // full tuple is transmitted. Current codec's 0x813E is mandatory.
    // Never send a value merely because it appears in a static menu.
    fun requestLinkedFormat(target: B48133LinkedTarget) {
        if (!b48133ModeFresh || target.modeId !in b48133Modes) {
            status = "Supported Pulldown modes GET not ready for current codec. " +
                "Refresh to read 0x813E; no SET transmitted."
            return
        }
        if (!connected || waitingCodec != null || waitingFormat != null ||
            selectedFormatIntent != null) {
            status = "Disconnected or another change pending; no SET sent"
            return
        }
        if (freshFormat && target.bodyHex == fmt.receivedHex.replace(" ", "").uppercase()) {
            status = "${target.format} / ${target.pulldown} already selected"
            return
        }
        // Mac full RX tuple is an experimental outgoing SET candidate, NOT
        // proof that Android 0x013D is accepted by this recorder firmware.
        selectedFormatIntent = "${target.format}|${target.pulldown}"
        status = "Reading recorder; then ONE linked ${target.format} / ${target.pulldown} request..."
        android.util.Log.i("B48133FormatUI", "LINKED_TARGET from=${fmt.receivedHex} " +
            "target=$selectedFormatIntent body=${target.bodyHex} modeGET=${b48133ModeList.options} " +
            "MacRXOnly=true oneManualTap=true")
    }

    fun requestFormat(target: String) {
        // Preserve current mode when a fully observed tuple exists; otherwise
        // choose only an observed, advertised combination for the new format.
        val option = b48133LinkedTarget(target, pair.pulldown ?: "")
            ?.takeIf { it.modeId in b48133Modes }
            ?: b48133LinkedTargets.firstOrNull { it.format == target && it.modeId in b48133Modes }
        if (option == null) {
            status = "$target is not available in the current recorder-supported modes; no SET sent"
            return
        }
        requestLinkedFormat(option)
    }

    LaunchedEffect(selectedFormatIntent, get.runId, get.running, fmt.runId,
        link.acceptWritten, remote.available) {
        val target = selectedFormatIntent ?: return@LaunchedEffect
        if (!connected) {
            selectedFormatIntent = null
            status = "Disconnected; linked Format/Pulldown SET cancelled"
            return@LaunchedEffect
        }
        if (!freshFormat) return@LaunchedEffect
        val requested = b48133LinkedTargets.firstOrNull {
            "${it.format}|${it.pulldown}" == target && it.modeId in b48133Modes
        }
        if (requested == null) {
            selectedFormatIntent = null
            status = "Fresh supported-mode proof lost; no Format/Pulldown SET transmitted"
            return@LaunchedEffect
        }
        val accepted = vm.gatt.b4873RequestFormatSet(target)
        selectedFormatIntent = null
        status = if (accepted) "${requested.format} / ${requested.pulldown} requested. " +
            "Waiting for recorder 0x813C readback."
            else "Linked Format/Pulldown SET not transmitted; latest GET or native gate not ready"
        android.util.Log.i("B48133FormatUI", "LINKED_SEND target=$target accepted=$accepted " +
            "body=${requested.bodyHex} getRun=${get.runId}")
        if (accepted) { waitingFormat = target; waitingFormatRun = get.runId }
    }

    // Observe the native idle/admission state; never repeat a SET automatically.
    LaunchedEffect(admission.phase, admission.reason, fmt.runId, fmt.receivedHex, waitingFormat) {
        val target = waitingFormat ?: return@LaunchedEffect
        when (admission.phase) {
            "WAIT_IDLE" -> status = "Waiting for safe recorder connection..."
            "NO_TX_REJECTED", "NO_TX_CANCELLED", "NO_TX_BUSY_TIMEOUT" -> {
                status = "Format NOT transmitted: ${admission.reason}"
                waitingFormat = null
            }
            "TX_QUEUED" -> {
                if (fmt.runId > waitingFormatRun) {
                    val match = b48133LinkedTargets.firstOrNull {
                        "${it.format}|${it.pulldown}" == target
                    }?.bodyHex == fmt.receivedHex.replace(" ", "").uppercase()
                    status = if (match) "$target matches fresh recorder GET. Confirm on recorder screen."
                        else "Format not verified: fresh recorder GET differs from $target"
                    waitingFormat = null
                } else status = "Format SET queued. Waiting for fresh recorder GET..."
            }
        }
    }

    // A bounded pending indicator is not a SET permission or a success signal.
    LaunchedEffect(waitingFormat) {
        val target = waitingFormat ?: return@LaunchedEffect
        kotlinx.coroutines.delay(30000L)
        if (waitingFormat == target) {
            waitingFormat = null
            status = "Format readback timed out. No automatic SET retry; refresh recorder GET."
        }
    }

    // B48.129: a correlated 0x813F ACK5 is only a request for a manual
    // restart. Do NOT clear the pending target on the first pre-reboot GET.
    // Do NOT perform a restart or a second SET from Android.
    LaunchedEffect(remote.lastStatus, waitingCodec) {
        if (waitingCodec != null &&
            refOf(waitingCodec?.first)?.family != current?.family &&
            remote.lastStatus?.contains("Codec SET rejected: CmdError (0)") == true) {
            status = "Recorder rejected this Family target (CmdError 0). " +
                "No restart command. Reading unchanged recorder state; select another family after GET."
            android.util.Log.i("B48132FamilyUI", "CMDERROR0_WAIT_FRESH_GET " +
                "target=$waitingCodec noAutoSetRetry=true")
        }
        if (waitingCodec != null &&
            remote.lastStatus?.contains("Codec Family: CmdOkRebootRequired") == true) {
            b48129FamilyAck5 = true
            android.util.Log.i("B48129FamilyUI", "ACK5_WAIT_MANUAL_RESTART status=${remote.lastStatus}")
            status = "Codec Family ACK5. Confirm Restart now to send the one-time 0x013A activation pilot."
        }
    }

    // Only GET retries are allowed. NO repeated codec SET is generated by the UI.
    LaunchedEffect(waitingCodec) {
        val target = waitingCodec ?: return@LaunchedEffect
        kotlinx.coroutines.delay(850L)
        // B48.128 family reboot can take longer than profile readback.
        // This loop issues READ-ONLY GETs after reconnect, NEVER retries SET.
        val familySwitch = current?.family != refOf(target.first)?.family
        repeat(if (familySwitch) 240 else 140) { attempt ->
            if (waitingCodec != target) return@LaunchedEffect
            val now = vm.gatt.b4846CodecGetAll.value
            val currentPair = vm.codecHardwareProfile.value
            if (now.runId > waitingCodecRun && !now.running &&
                now.fieldStatus["currentCodec"] == "RX_APP_DECODED") {
                val verifiedFamily = familySwitch &&
                    vm.gatt.b48131FamilySwitchVerified(now.runId)
                if (familySwitch && b48135NativeRebootStage == "REBOOT_REJECTED") {
                    b48129FamilyAck5 = false
                    status = "Recorder rejected restart. Fresh GET still reports $currentPair. " +
                        "Next manual Family selection is available; no automatic SET retry."
                    android.util.Log.i("B48136FamilyAttempt", "UI_REBOOT_REJECTED_REARM " +
                        "target=$target actual=$currentPair freshRun=${now.runId}")
                    waitingCodec = null
                    return@LaunchedEffect
                }
                if (currentPair == target || verifiedFamily) {
                    lastCompletedCodec = currentPair
                    b48129FamilyAck5 = false
                    status = if (verifiedFamily)
                        "Recorder GET confirms new ${refOf(currentPair?.first ?: -1)?.family} family; " +
                            "actual profile is ${refOf(currentPair?.first ?: -1)?.profile}. " +
                            "Next family/profile tap available. Check physical recorder."
                    else "Recorder GET confirms ${refOf(target.first)?.family} ${refOf(target.first)?.profile}. Verify physical screen."
                    android.util.Log.i("B48131FamilyUI", "VERIFIED_AND_REARMED target=$target " +
                        "actual=$currentPair run=${now.runId} nextManualTapAvailable=true")
                    waitingCodec = null
                    return@LaunchedEffect
                }
                if (familySwitch && (b48129FamilyAck5 ||
                    b48135NativeRebootPending == target ||
                    b48135NativeRebootStage in listOf("WAIT_IDLE", "TX_QUEUED", "ACK1_REBOOTING"))) {
                    status = when (b48135NativeRebootStage) {
                        "ACK3_DNXHD_ACTIVATION_READY" ->
                            "DNxHD activation ACK3: confirm optional activation pilot. Current recorder value $currentPair."
                        "WAIT_IDLE" -> "Activation confirmed, waiting for transport idle; current value $currentPair."
                        "TX_QUEUED", "ACK1_REBOOTING" ->
                            "Family activation pending reboot/fresh GET; current value $currentPair."
                        else -> "Family ACK5 received. Tap Restart now; current value $currentPair."
                    }
                    // Keep waiting for post-restart GET, not optimistic success.
                } else {
                    status = "Codec SET not verified: recorder still reports $currentPair, requested $target"
                    waitingCodec = null
                    return@LaunchedEffect
                }
            }
            if (vm.tcsPairingState.value.acceptWritten && vm.tcsRemoteState.value.available &&
                !now.running && attempt % 4 == 0) {
                vm.gatt.b4846StartCodecGetAll() // read-only, no SET replay
            }
            kotlinx.coroutines.delay(350L)
        }
        if (waitingCodec == target) {
            status = if (familySwitch && (b48135NativeRebootPending == target ||
                b48135NativeRebootStage in listOf("WAIT_IDLE", "TX_QUEUED", "ACK1_REBOOTING")))
                "Family activation pending. Restart if prompted; reconnect and refresh."
            else "No fresh codec readback. Check device/restart status; no SET retry."
            // Native pending ACK5 remains the authority even if this UI timer expires.
            waitingCodec = null
        }
    }

    LaunchedEffect(pendingPreroll) {
        val target = pendingPreroll ?: return@LaunchedEffect
        if (get.fieldValue["preroll"] !in listOf("On", "Off")) {
            pendingPreroll = null; status = "Pre-roll unavailable on current recorder mode"; return@LaunchedEffect
        }
        repeat(40) { attempt ->
            if (pendingPreroll != target || !vm.tcsPairingState.value.acceptWritten ||
                !vm.tcsRemoteState.value.available) return@LaunchedEffect
            if (vm.gatt.b4899SetPrerollOnce(target == "On")) {
                status = "Pre-roll $target queued. Awaiting GET; not yet confirmed."
                android.util.Log.i("B48126CodecUI", "PREROLL_ONE_TAP target=$target attempt=$attempt")
                pendingPreroll = null
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(300L)
        }
        status = "Pre-roll not transmitted: recorder transport not idle"
        pendingPreroll = null
    }

    val items = when (sheet) {
        CF.FORMAT -> if (current?.family == "H.265" && b48133Modes.size <= 1)
            listOfNotNull(pair.recordFormat)
            else if (b48133ModeFresh) b48133LinkedTargets.filter {
                it.modeId in b48133Modes && (formatFilter == null || it.pulldown == formatFilter)
            }.map { it.format }.distinct()
            else listOfNotNull(pair.recordFormat)
        CF.PULLDOWN -> if (b48133ModeFresh) listOf("None", "2:2", "2:3")
            .filter { (b48124ModeId(it) ?: -1) in b48133Modes }
            else listOfNotNull(pair.pulldown)
        CF.FAMILY -> families.filter { family ->
            codecReferences.any { ref -> ref.family == family && ref.logical != null &&
                vm.gatt.b48106ProfileAdvertised(get.runId, ref.logical) }
        }
        CF.PROFILE -> codecReferences.filter { it.family == current?.family &&
            it.logical != null && vm.gatt.b48106ProfileAdvertised(get.runId, it.logical) }
            .map { it.profile }
        CF.COLOR -> if (current?.family == "H.265") formats else emptyList()
        CF.PREROLL -> if (get.fieldValue["preroll"] in listOf("On", "Off"))
            listOf("Off", "On") else emptyList()
        else -> emptyList()
    }

    Column(Modifier.fillMaxSize().background(CBg)
        .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("CODEC", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(if (connected) if (get.running) "Reading recorder..." else "Recorder connected"
                    else "Recorder disconnected", color = CSecondary, fontSize = 11.sp)
            }
            Text("Refresh", modifier = Modifier.clickable {
                if (remainingBusy) {
                    status = "Refreshing media values..."
                    return@clickable
                }
                val ok = vm.gatt.b4846StartCodecGetAll()
                status = if (ok) "Refreshing recorder values..." else "GET busy, retry shortly"
            }.padding(8.dp), color = CCyan, fontSize = 12.sp)
        }
        B48174RecorderStatus(vm)
        if (connected && (get.running || remainingBusy || waitingCodec != null || waitingFormat != null)) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = CCyan)
        }
        CSectionLabel("RECORDER")
        val remainingReading = get.running || waitingCodec != null || waitingFormat != null || remainingBusy
        val currentRemaining = remaining.takeIf { connected }
        val duration = currentRemaining?.seconds?.let { seconds ->
            "%02d:%02d:%02d".format(java.util.Locale.US, seconds / 3600L,
                (seconds % 3600L) / 60L, seconds % 60L)
        }
        val durationDisplay = duration ?: if (connected && remainingReading) "Reading..." else "Not reported"
        CInfoRow("Time Remaining", durationDisplay)
        CSectionLabel("RECORD FORMAT")
        // B48.139 operator requested Record Format GET-only display.
        CInfoRow("Record Format", displayPair.recordFormat ?: "GET pending")
        CSettingRow(CF.PULLDOWN, displayPair.pulldown, null,
            loading = formatReading || b48139Pulldown.phase in setOf("WAIT_IDLE", "TX_QUEUED")) {
            sheet = CF.PULLDOWN
        }
        CSectionLabel("CODEC")
        CSettingRow(CF.FAMILY, current?.family, null, loading = codecReading) { sheet = CF.FAMILY }
        CSettingRow(CF.PROFILE, current?.profile, null, loading = codecReading) { sheet = CF.PROFILE }
        CSettingRow(CF.COLOR, color, null, loading = codecReading) { sheet = CF.COLOR }
        if (get.fieldValue["preroll"] in listOf("On", "Off")) {
            CSectionLabel("RECORDING")
            CSettingRow(CF.PREROLL, get.fieldValue["preroll"], null) { sheet = CF.PREROLL }
        }
        if (b48130RestartDialogDeclined && !b48130RestartSubmitted &&
            b48135NativeRebootPending != null) {
            Button(onClick = {
                b48130RestartDialogDeclined = false
                b48129FamilyAck5 = true
            }) { Text("Restart family switch") }
        }
        Text(status, color = if (status.contains("not", ignoreCase = true) ||
            status.contains("error", ignoreCase = true)) Color(0xFFFFC27A) else CCyan,
            fontSize = 12.sp)
        if (remote.lastStatus?.contains("Codec", ignoreCase = true) == true &&
            (waitingCodec != null || remote.lastStatus?.contains("Reboot", ignoreCase = true) == true)) {
            Text(remote.lastStatus ?: "", color = CSecondary, fontSize = 11.sp)
        }
    }

    // Activation is a license/account action; never issue a recorder reboot for ACK3/7.
    activation?.let { feature ->
        AlertDialog(
            onDismissRequest = { vm.gatt.b48178DismissActivation() },
            title = { Text("Activation required") },
            text = { Text(if (feature == "DNxHD")
                "DNxHD requires activation to record or use licensed features. Open My Atomos to activate, or select Close to continue without activation."
                else "The recorder reported that $feature may require activation. To check or activate, open My Atomos.") },
            confirmButton = { Button(onClick = {
                val opened = runCatching { registrationUri.openUri("https://my.atomos.com/admin/product-registrations") }.isSuccess
                if (opened) vm.gatt.b48178DismissActivation()
                else status = "Unable to open My Atomos. Please try again."
            }) { Text("Activate") } },
            dismissButton = { Button(onClick = { vm.gatt.b48178DismissActivation() }) { Text("Close") } }
        )
    }

    // Existing ACK5-only restart flow, with concise professional copy.
    if (b48135NativeRebootPending != null && !b48130RestartSubmitted &&
        !b48130RestartDialogDeclined && b48135NativeRebootStage in
            listOf("ACK5_READY", "IDLE_TIMEOUT", "REMOTE_DISCONNECTED")) {
        val restartTarget = b48135NativeRebootPending
        AlertDialog(
            onDismissRequest = {
                b48129FamilyAck5 = false
                b48130RestartDialogDeclined = true
                status = "Restart deferred."
            },
            title = { Text("Restart required") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restart the recorder to apply the selected codec. Stop recording before continuing.")
                    Text("If this codec is not activated, you can still switch to it, but recording and licensed features will remain unavailable until activation.")
                    Text("Activate in My Atomos", color = CCyan, modifier = Modifier.clickable {
                        runCatching { registrationUri.openUri("https://my.atomos.com/admin/product-registrations") }
                            .onFailure { status = "Unable to open My Atomos. Please try again." }
                    }.padding(vertical = 4.dp))
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = restartTarget
                    val ok = target != null &&
                        vm.gatt.b48135RequestFamilyRebootWhenIdle(target.first, target.second)
                    if (ok) {
                        b48130RestartSubmitted = true
                        b48129FamilyAck5 = false
                        status = "Restart requested. Reconnect to verify the selected codec."
                    } else status = "Restart not available. Refresh recorder values and try again."
                }) { Text("Restart now") }
            },
            dismissButton = {
                Button(onClick = {
                    b48129FamilyAck5 = false
                    b48130RestartDialogDeclined = true
                    status = "Restart deferred."
                    waitingCodec = null
                }) { Text("Close") }
            }
        )
    }

    if (sheet != null) {
        val field = sheet ?: CF.FORMAT
        val actual = when (field) {
            CF.FORMAT -> pair.recordFormat
            CF.PULLDOWN -> pair.pulldown
            CF.FAMILY -> current?.family
            CF.PROFILE -> current?.profile
            CF.COLOR -> color
            CF.PREROLL -> get.fieldValue["preroll"]
            else -> null
        }
        com.atomosremote.nativeapp.ui.theme.UnifiedRecorderSheet(onDismissRequest = { sheet = null },
            containerColor = Color(0xFF06161B), contentColor = Color.White) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(field.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (get.running || (field in listOf(CF.FORMAT, CF.PULLDOWN) && formatReading) ||
                        (field in listOf(CF.FAMILY, CF.PROFILE, CF.COLOR) && codecReading))
                        CircularProgressIndicator(modifier = Modifier.height(16.dp),
                            strokeWidth = 2.dp, color = CCyan)
                    Text("Current: ${actual ?: "Not read"}", color = CCyan, fontSize = 12.sp)
                }
                HorizontalDivider(color = CEdge)
                if (!b48133ModeFresh && field in listOf(CF.FORMAT, CF.PULLDOWN))
                    Text("Reading supported formats for the current codec (0x813E). " +
                        "Existing value stays visible until GET completes.",
                        color = CSecondary, fontSize = 12.sp)
                if (items.isEmpty()) Text("No recorder-advertised options in current mode",
                    color = CSecondary, fontSize = 12.sp)
                items.forEach { item ->
                    Row(Modifier.fillMaxWidth()
                        .border(1.dp, if (item == actual) CCyan else CEdge, RoundedCornerShape(11.dp))
                        .background(if (item == actual) CSelected else Color(0xFF071216), RoundedCornerShape(11.dp))
                        .clickable {
                            if (remainingBusy) {
                                status = "Reading remaining media values. Please wait for the refresh to finish."
                                return@clickable
                            }
                            sheet = null
                            when (field) {
                                CF.FORMAT -> requestFormat(item)
                                CF.PULLDOWN -> {
                                    val modeId = b48124ModeId(item)
                                    if (item == pair.pulldown) {
                                        status = "Pulldown $item is already selected"
                                    } else if (b48139Pulldown.phase == "GET_TIMEOUT" && get.runId <= b48139Pulldown.sourceGetRun) {
                                        status = "Refresh CODEC for a new typed GET before retrying."
                                    } else if (!b48133ModeFresh || (modeId ?: -1) !in b48133Modes) {
                                        status = "Mode $item not returned by fresh 0x813E. No SET sent."
                                    } else if (waitingCodec != null || waitingFormat != null || b48139Pulldown.phase in setOf("WAIT_IDLE", "TX_QUEUED")) {
                                        status = "Codec command in progress. Pulldown not sent."
                                    } else {
                                        val queued = vm.gatt.b48139RequestPulldownOnly(modeId!!)
                                        status = if (queued)
                                            "Pulldown $item requested. Checking fresh recorder GET..."
                                        else "Pulldown not sent: recorder GET or transport not ready"
                                        android.util.Log.i("B48139Pulldown", "UI_TAP mode=$item " +
                                            "id=$modeId queued=$queued currentFormat=${pair.recordFormat}")
                                    }
                                }
                                CF.FAMILY, CF.PROFILE, CF.COLOR -> requestCodec(field, item)
                                CF.PREROLL -> {
                                    if (item == get.fieldValue["preroll"]) status = "Pre-roll already $item"
                                    else if (waitingCodec == null && waitingFormat == null) pendingPreroll = item
                                    else status = "Previous operation pending; no Pre-roll SET sent"
                                }
                                else -> Unit
                            }
                        }.padding(horizontal = 15.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(if (item == actual) "◉" else "○", color = if (item == actual) CCyan else CSecondary, fontSize = 19.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(item, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(if (item == actual) "CURRENT" else "›", color = CSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
