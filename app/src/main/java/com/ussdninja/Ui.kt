package com.ussdninja

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.collectLatest

private fun granted(ctx: Context, p: String) =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

private val runtimePerms: Array<String> = buildList {
    add(Manifest.permission.CALL_PHONE)
    add(Manifest.permission.READ_PHONE_STATE)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

// =====================================================================================
// Screen
// =====================================================================================
@Composable
fun DashboardScreen(vm: MainViewModel = viewModel()) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collectLatest { snack.showSnackbar(it, duration = SnackbarDuration.Short) }
    }
    val run by RunnerEngine.state.collectAsStateWithLifecycle()

    val view = LocalView.current
    val running = run.phase == Phase.RUNNING
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snack) { Snackbar(it, containerColor = Lime, contentColor = Ink) }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Header() }
            item { StatusBanner(run) }
            item { NumbersCard(vm) }
            item { ReplyCard(vm) }
            item { LastCard(vm) }
            item { RunnerCard(vm, run) }
            item { DiagnosticsCard(vm) }
            item { GuideCard() }
            item { LogCard(run) }
            item {
                Text("Built with questionable amounts of caffeine ☕",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun Header() {
    val tag = rememberSaveable { Jokes.tagline.random() }
    Row(Modifier.padding(top = 8.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🥷", fontSize = 34.sp)
                Spacer(Modifier.width(10.dp))
                Text("USSD NINJA", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Lime)
            }
            Text(tag, color = Muted, fontSize = 13.sp)
        }
        IconButton(onClick = { Auth.lock() }) {
            Text("🔒", fontSize = 22.sp)
        }
    }
}

// =====================================================================================
// Reusable pieces
// =====================================================================================
@Composable
private fun NinjaCard(
    emoji: String, title: String, tag: String, accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(title, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text(tag, color = Muted, fontSize = 12.sp)
                }
            }
            content()
        }
    }
}

@Composable
private fun StatChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

// =====================================================================================
// Live banner
// =====================================================================================
@Composable
private fun StatusBanner(run: RunState) {
    val accent = when (run.phase) {
        Phase.RUNNING -> Lime; Phase.PAUSED -> Amber; Phase.FINISHED -> Cyan
        Phase.CANCELLED -> Pink; Phase.IDLE -> MaterialTheme.colorScheme.outline
    }
    val emoji = when (run.phase) {
        Phase.RUNNING -> "🥷"; Phase.PAUSED -> "🍵"; Phase.FINISHED -> "🏆"
        Phase.CANCELLED -> "💨"; Phase.IDLE -> "😴"
    }
    val label = when (run.phase) {
        Phase.RUNNING -> if (run.pausing) "PAUSING…" else "LIVE"
        Phase.PAUSED -> "PAUSED"; Phase.FINISHED -> "MISSION COMPLETE"
        Phase.CANCELLED -> "CANCELLED"; Phase.IDLE -> "STANDBY"
    }
    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
        border = BorderStroke(1.5.dp, accent)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 34.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    AnimatedContent(run.banner, label = "banner") {
                        Text(it, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (run.phase == Phase.RUNNING || run.phase == Phase.PAUSED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip("Round ${run.round}/${run.totalRounds}", Lime)
                    StatChip("${run.index}/${run.total}", Cyan)
                    StatChip("✅ ${run.ok}  ⚠ ${run.failed}", Amber)
                    if (run.degraded) StatChip("🧩 auto-fallback", Pink)
                }
                if (run.ussd.isNotEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().background(Ink, RoundedCornerShape(12.dp)).padding(12.dp)
                    ) {
                        Text(run.ussd, fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = Lime)
                    }
                }
                val done = ((run.round - 1).coerceAtLeast(0) * run.total + run.index).toFloat()
                val all = (run.totalRounds * run.total).coerceAtLeast(1).toFloat()
                LinearProgressIndicator(
                    progress = { (done / all).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), color = accent,
                    trackColor = accent.copy(alpha = 0.2f)
                )
            } else if (run.phase == Phase.FINISHED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip("✅ ${run.ok}", Lime); StatChip("⚠ ${run.failed}", Amber)
                }
            }
        }
    }
}

// =====================================================================================
// 1. Numbers card
// =====================================================================================
@Composable
private fun NumbersCard(vm: MainViewModel) {
    val count by vm.count.collectAsStateWithLifecycle()
    var draft by rememberSaveable { mutableStateOf("") }
    var showBulk by rememberSaveable { mutableStateOf(false) }
    var showBrowse by rememberSaveable { mutableStateOf(false) }
    var showClear by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    NinjaCard("🎯", "Numbers", "numbers · exactly 6 digits each", Lime) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("%,d".format(count), fontSize = 44.sp, fontWeight = FontWeight.Black, color = Lime)
            Spacer(Modifier.width(8.dp))
            Text("in the vault", color = Muted, modifier = Modifier.padding(bottom = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = Validate.sanitize(it, 80) },
                label = { Text("6-digit number") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("${Validate.digitCount(draft)}/6 digits") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { if (vm.addNumbers(draft)) draft = "" }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Add")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showBulk = true }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp)) { Text("📋 Bulk paste", maxLines = 1, fontSize = 13.sp) }
            OutlinedButton(onClick = { showBrowse = true }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp)) { Text("🔎 Browse", maxLines = 1, fontSize = 13.sp) }
            TextButton(onClick = { showClear = true }, enabled = count > 0,
                contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("🗑 Clear", color = if (count > 0) MaterialTheme.colorScheme.error else Muted, fontSize = 13.sp)
            }
        }
    }

    if (showBulk) {
        AlertDialog(
            onDismissRequest = { showBulk = false },
            title = { Text("Bulk paste 📋") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste hundreds or thousands. Separate with spaces, commas or new lines. " +
                        "Anything that isn't exactly 6 digits is rejected with prejudice.", fontSize = 13.sp, color = Muted)
                    OutlinedTextField(
                        value = vm.bulkDraft, onValueChange = { vm.bulkDraft = it },
                        minLines = 6, maxLines = 10, modifier = Modifier.fillMaxWidth()
                    )
                    Text("${Validate.tokens(vm.bulkDraft).size} entries detected", fontSize = 12.sp, color = Muted)
                    TextButton(onClick = { clipboard.getText()?.text?.let { vm.bulkDraft = it } }) {
                        Text("📎 Paste from clipboard")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (vm.addNumbers(vm.bulkDraft, bulk = true)) { vm.bulkDraft = ""; showBulk = false }
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showBulk = false }) { Text("Close") } }
        )
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("Wipe the whole vault? 🗑") },
            text = { Text("All %,d numbers will be deleted. The ninja will not remember them.".format(count)) },
            confirmButton = {
                Button(onClick = { vm.clearAll(); showClear = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Wipe it") }
            },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("Nope") } }
        )
    }
    if (showBrowse) BrowseSheet(vm) { showBrowse = false; vm.queryText = "" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseSheet(vm: MainViewModel, onClose: () -> Unit) {
    val results by vm.results.collectAsStateWithLifecycle()
    val matches by vm.matches.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight(0.85f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = vm.queryText, onValueChange = { vm.queryText = Validate.sanitize(it, 6).trim() },
                label = { Text("Search / filter digits") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("%,d match(es)${if (matches > 300) " · showing first 300" else ""}".format(matches),
                    color = Muted, fontSize = 13.sp)
                if (vm.queryText.isNotBlank() && matches > 0) {
                    TextButton(onClick = { vm.deleteMatching() }) {
                        Text("Delete all matches", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(results, key = { it.id }) { n ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(n.value, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                        TextButton(onClick = { vm.deleteNumber(n.id) }) { Text("✕", color = Pink) }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// =====================================================================================
// 2 + 3. Single-slot cards (rebly_number, last-number)
// =====================================================================================
@Composable
private fun SingleSlotCard(
    slotKey: String, emoji: String, title: String, tag: String, accent: Color,
    current: String?, label: String, rule: String, maxDigits: Int,
    onSave: (String) -> Boolean, onDelete: () -> Unit
) {
    var draft by rememberSaveable(slotKey) { mutableStateOf("") }
    NinjaCard(emoji, title, tag, accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (current == null) {
                Text("Empty slot — nothing stored", color = Muted)
            } else {
                Text("Stored:", color = Muted)
                Spacer(Modifier.width(10.dp))
                Text(current, fontFamily = FontFamily.Monospace, fontSize = 28.sp, fontWeight = FontWeight.Black, color = accent)
            }
        }
        OutlinedTextField(
            value = draft, onValueChange = { draft = Validate.sanitize(it, maxDigits + 12) },
            label = { Text(if (current == null) label else "New value (replaces $current)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text(rule) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (onSave(draft)) draft = "" }, modifier = Modifier.weight(1f)) {
                Text(if (current == null) "Save" else "Update")
            }
            OutlinedButton(onClick = onDelete, enabled = current != null, modifier = Modifier.weight(1f)) {
                Text("Delete")
            }
        }
    }
}

@Composable
private fun ReplyCard(vm: MainViewModel) {
    val v by Store.reply.collectAsStateWithLifecycle()
    SingleSlotCard(
        "reply", "💬", "Reply Number", "rebly_number · exactly 4 digits · only ONE", Pink,
        v, "4-digit reply", "Exactly 4 digits. One slot. No buffet.", 4,
        onSave = vm::saveReply, onDelete = vm::deleteReply
    )
}

@Composable
private fun LastCard(vm: MainViewModel) {
    val v by Store.last.collectAsStateWithLifecycle()
    SingleSlotCard(
        "last", "🏁", "Last Number", "last-number · 4+ digits (more than 3) · only ONE", Cyan,
        v, "Last number", "4 or more digits. Appended as *277*<6-digit>*<this>#", 20,
        onSave = vm::saveLast, onDelete = vm::deleteLast
    )
}

// =====================================================================================
// 4. Runner card
// =====================================================================================
@Composable
private fun RunnerCard(vm: MainViewModel, run: RunState) {
    val ctx = LocalContext.current
    val count by vm.count.collectAsStateWithLifecycle()
    val sim by Store.sim.collectAsStateWithLifecycle()
    val dialOnly by Store.dialOnly.collectAsStateWithLifecycle()
    var rounds by rememberSaveable { mutableStateOf(Store.rounds.value) }
    var pendingStart by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (pendingStart) {
            pendingStart = false
            if (granted(ctx, Manifest.permission.CALL_PHONE)) vm.start(rounds) else vm.say(Jokes.noCallPerm.random())
        }
    }

    val busy = run.phase == Phase.RUNNING || run.phase == Phase.PAUSED
    val r = rounds.toIntOrNull() ?: 0
    val hasTelephony = remember {
        ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEPHONY)
    }

    NinjaCard("🚀", "Runner", "loop control · USSD: *277*<6-digit>*<last>#", Amber) {
        if (!hasTelephony) {
            Text("📵 No telephony radio on this device — it can't dial USSD (tablet/Wi-Fi-only?). " +
                "Everything else above still works fine.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        OutlinedTextField(
            value = rounds, onValueChange = { rounds = it.filter { c -> c in '0'..'9' }.take(4) },
            label = { Text("Rounds (wareeg)") }, singleLine = true, enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text(if (r > 0 && count > 0) "= %,d dials in total".format(r.toLong() * count) else "How many full cycles through the vault") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (run.phase == Phase.PAUSED) vm.resume()
                    else if (!granted(ctx, Manifest.permission.CALL_PHONE)) { pendingStart = true; launcher.launch(runtimePerms) }
                    else vm.start(rounds)
                },
                enabled = hasTelephony && (!busy || run.phase == Phase.PAUSED),
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)
            ) { Text(if (run.phase == Phase.PAUSED) "▶ Resume" else "🚀 Start", maxLines = 1, fontSize = 13.sp) }
            FilledTonalButton(
                onClick = vm::pause, enabled = run.phase == Phase.RUNNING && !run.pausing,
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)
            ) { Text("⏸ Pause", maxLines = 1, fontSize = 13.sp) }
            OutlinedButton(
                onClick = vm::cancel, enabled = busy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)
            ) { Text("🛑 Cancel", maxLines = 1, fontSize = 13.sp) }
        }
        Text("SIM to dial with (dual-SIM phones)", color = Muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(sim == -1, { Store.setSim(-1) }, { Text("Default") }, enabled = !busy)
            FilterChip(sim == 0, { Store.setSim(0) }, { Text("SIM 1") }, enabled = !busy)
            FilterChip(sim == 1, { Store.setSim(1) }, { Text("SIM 2") }, enabled = !busy)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Dial-only fallback", fontWeight = FontWeight.Bold)
                Text("If the helper is off: dial each code, put the reply on your clipboard and let YOU tap Send.",
                    color = Muted, fontSize = 12.sp)
            }
            Switch(dialOnly, { Store.setDialOnly(it) }, enabled = !busy)
        }
    }
}

// =====================================================================================
// Setup guide
// =====================================================================================
@Composable
private fun StatusRow(label: String, ok: Boolean, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (ok) "🟢" else "🔴", fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(detail, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun GuideCard() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    val a11yOn = remember(tick) { UssdAccessibilityService.isEnabled(ctx) }
    val callOk = remember(tick) { granted(ctx, Manifest.permission.CALL_PHONE) }
    val notifOk = remember(tick) { Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS) }
    val battOk = remember(tick) {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    val connected by UssdBridge.connected.collectAsStateWithLifecycle()
    val verified by Store.verified.collectAsStateWithLifecycle()
    val loose by Store.looseMatch.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(!a11yOn) }

    NinjaCard("🛠", "Setup Guide", "accessibility · permissions · OEM battery killers", Cyan) {
        StatusRow("Accessibility helper", a11yOn,
            if (!a11yOn) "OFF — do step 1" else if (connected) "ON and connected" else "ON (waking up…)")
        StatusRow("Call permission", callOk, if (callOk) "granted" else "needed to dial USSD")
        StatusRow("Notifications", notifOk, if (notifOk) "granted" else "needed for the run notification")
        StatusRow("Battery unrestricted", battOk, if (battOk) "OK" else "XOS/HiOS/One UI may kill long runs")
        StatusRow("Auto-typing in USSD pop-up", verified,
            if (verified) "verified on this phone ✔" else "not verified yet — try a 1-number test run")

        TextButton(onClick = { open = !open }) { Text(if (open) "Hide steps ▲" else "Show steps ▼") }
        if (open) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. Turn on the helper: Settings → Accessibility → find “USSD Ninja Helper” → ON.", fontSize = 13.sp)
                Text("   Toggle greyed out (Android 13+, app installed from a file)? Open App info → ⋮ menu → " +
                    "“Allow restricted settings”, then try again.", fontSize = 12.sp, color = Muted)
                Text("2. Grant call + notification permission.", fontSize = 13.sp)
                Text("3. Set battery to Unrestricted and allow Autostart. ${Oem.tip()}", fontSize = 13.sp)
                Text("If a USSD dialog shows up but nothing gets typed, your OEM may block automation on this Android " +
                    "version. Try Compatibility mode below; if it still fails, use Dial-only fallback — the app " +
                    "still dials the whole queue and puts the reply on your clipboard.", fontSize = 12.sp, color = Muted)
            }
        }
        OutlinedButton(onClick = { Oem.openAccessibility(ctx) }, Modifier.fillMaxWidth()) { Text("1 · Open Accessibility settings") }
        OutlinedButton(onClick = { permLauncher.launch(runtimePerms) }, Modifier.fillMaxWidth()) { Text("2 · Grant permissions") }
        OutlinedButton(onClick = { Oem.openBattery(ctx) }, Modifier.fillMaxWidth()) { Text("3 · Battery: don't optimize this app") }
        OutlinedButton(onClick = { Oem.openOemManager(ctx) }, Modifier.fillMaxWidth()) { Text("3b · Open phone's power manager (Phone Master / Device Care)") }
        OutlinedButton(onClick = { Oem.openAppInfo(ctx) }, Modifier.fillMaxWidth()) { Text("App info (Allow restricted settings)") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Compatibility mode", fontWeight = FontWeight.Bold)
                Text("Accept USSD dialogs from ANY app window (for odd OEM dialer packages).", color = Muted, fontSize = 12.sp)
            }
            Switch(loose, { Store.setLoose(it) })
        }
    }
}

// =====================================================================================
// Log
// =====================================================================================
@Composable
private fun LogCard(run: RunState) {
    NinjaCard("📜", "Live Execution Log", "latest first", Muted) {
        if (run.log.isEmpty()) {
            Text("Nothing yet. The ninja is bored.", color = Muted, fontSize = 13.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                run.log.takeLast(40).asReversed().forEach { l ->
                    Text(
                        "${l.time}  ${l.text}", fontFamily = FontFamily.Monospace, fontSize = 11.5.sp,
                        color = when (l.kind) { 1 -> Lime; 2 -> Amber; else -> MaterialTheme.colorScheme.onSurface }
                    )
                }
            }
            TextButton(onClick = { RunnerEngine.clearLog() }) { Text("Clear log") }
        }
    }
}

// =====================================================================================
// Diagnostics — self-check, resilience status, crash history
// =====================================================================================
@Composable
private fun DiagnosticsCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val h = remember(tick) { DeviceHealth.snapshot(ctx) }
    var crashTick by remember { mutableIntStateOf(0) }
    val crashCount = remember(crashTick) { Store.crashCount }
    val lastCrash = remember(crashTick) { Store.lastCrash }

    NinjaCard("🧪", "Diagnostics", "self-check · resilience status · crash history", Cyan) {
        StatusRow("Telephony radio", h.hasTelephony, if (h.hasTelephony) "present" else "missing — no USSD possible")
        StatusRow("SIM ready", h.hasSim, if (h.hasSim) "ready" else "not detected")
        StatusRow("Airplane mode", !h.airplaneMode, if (h.airplaneMode) "ON — turn it off to dial" else "off")
        StatusRow("Call line free", h.callIdle, if (h.callIdle) "idle, ready to dial" else "busy — steps will wait briefly")
        StatusRow("Accessibility helper", h.a11yOn, if (!h.a11yOn) "off (dial-only fallback will be used)" else if (h.a11yConnected) "connected" else "enabled, waking up")
        StatusRow("Battery unrestricted", h.battUnrestricted, if (h.battUnrestricted) "OK — safe for long runs" else "OEM may kill long runs")
        StatusRow("Numbers vault", vm.dbHealthy, if (vm.dbHealthy) "healthy" else "storage fault — Numbers card degraded")

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Crash history", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    if (crashCount == 0) "None recorded. Smooth sailing. ⛵"
                    else "$crashCount recorded · last: ${lastCrash ?: "?"}",
                    color = Muted, fontSize = 11.sp
                )
            }
            if (crashCount > 0) {
                TextButton(onClick = { Store.clearCrashes(); crashTick++ }) { Text("Clear") }
            }
        }
        Text(
            "If the app ever restarts mid-run (OEM task-killer, low memory, an unexpected error), " +
            "progress, counters and the recent log are restored automatically — just tap Resume " +
            "on the Runner card. If the accessibility helper gets killed mid-run, the app switches " +
            "itself to dial-only mode for the rest of the queue instead of stalling.",
            color = Muted, fontSize = 11.sp
        )
        OutlinedButton(onClick = { tick++ }, Modifier.fillMaxWidth()) { Text("🔄 Re-run self-check") }
    }
}
