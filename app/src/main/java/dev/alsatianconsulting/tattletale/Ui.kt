package dev.alsatianconsulting.tattletale

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Palette {
    val background = Color(0xFF000000)
    val card = Color(0xFF1C1C1E)
    val divider = Color(0xFF2C2C2E)
    val secondary = Color(0xFF8E8E93)
    val text = Color(0xFFF2F2F7)
    val chrome = Color(0xFF2C2C2E)

    fun tier(t: Tier) = when (t) {
        Tier.Passive -> Color(0xFF34C759)
        Tier.Permission -> Color(0xFFFF9F0A)
        Tier.Special -> Color(0xFFFF375F)
        Tier.Permissions -> Color(0xFF0A84FF)
        Tier.SpecialAccess -> Color(0xFFBF5AF2)
    }

    fun tracking(t: Tracking) = when (t) {
        Tracking.Identifier -> Color(0xFFFF453A)
        Tracking.Fingerprint -> Color(0xFFFF9F0A)
        Tracking.Personal -> Color(0xFFBF5AF2)
        Tracking.Low -> Color(0xFF8E8E93)
    }
}

private fun tierIcon(t: Tier) = when (t) {
    Tier.Passive -> Icons.Outlined.Visibility
    Tier.Permission -> Icons.Outlined.Shield
    Tier.Special -> Icons.Outlined.Science
    Tier.Permissions -> Icons.Outlined.Key
    Tier.SpecialAccess -> Icons.Outlined.ToggleOn
}

fun Category.unlocked(c: Context): Boolean = when {
    special != null -> special.granted(c)
    permissions.isEmpty() -> true
    else -> permissions.any { PermissionProbes.granted(c, it) }
}

// ---------------------------------------------------------------- app

@Composable
fun TattletaleApp() {
    var open by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Palette.background)) {
        when (val id = open) {
            null -> HomeScreen(onOpen = { open = it })
            else -> {
                BackHandler { open = null }
                DetailScreen(Catalog.byId(id), onBack = { open = null })
            }
        }
    }
}

@Composable
private fun CircleButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Palette.chrome).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, tint = Palette.text) }
}

@Composable
private fun TopBar(title: String, left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        left()
        Text(title, Modifier.weight(1f), color = Palette.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        right()
    }
}

// ---------------------------------------------------------------- home

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var about by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Tattletale",
            left = { CircleButton(Icons.Outlined.Info, "About") { about = true } },
            right = {
                if (exporting) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), color = Palette.text) }
                else CircleButton(Icons.Outlined.Share, "Share a report") {
                    exporting = true
                    scope.launch {
                        val text = withContext(Dispatchers.IO) { Export.report(context) }
                        exporting = false
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json")
                            .putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, "Tattletale report"), "Share report"))
                    }
                }
            })
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item {
                Text("What any app on this phone can learn about you, and how far each value follows you.",
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = Palette.secondary, fontSize = 15.sp)
            }
            Tier.entries.forEach { tier ->
                val cats = Catalog.all.filter { it.tier == tier }
                item(key = "h-${tier.name}") {
                    Row(Modifier.padding(start = 24.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tierIcon(tier), null, tint = Palette.tier(tier), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(tier.title, color = Palette.tier(tier), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                item(key = "c-${tier.name}-$tick") {
                    Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(26.dp)).background(Palette.card)) {
                        cats.forEachIndexed { i, cat ->
                            CategoryRow(cat, locked = !cat.unlocked(context)) { onOpen(cat.id) }
                            if (i < cats.size - 1) HorizontalDivider(Modifier.padding(start = 80.dp), color = Palette.divider)
                        }
                    }
                }
                item(key = "f-${tier.name}") {
                    Text(tier.footer, Modifier.padding(horizontal = 28.dp, vertical = 10.dp), color = Palette.secondary, fontSize = 14.sp)
                }
            }
            item {
                Text("Tattletale reads these on this phone only. Nothing leaves it unless you share a report.",
                    Modifier.padding(horizontal = 28.dp, vertical = 24.dp).navigationBarsPadding(), color = Palette.secondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
    if (about) {
        ModalBottomSheet(onDismissRequest = { about = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palette.card) {
            Column(Modifier.padding(24.dp).navigationBarsPadding()) {
                Text("About Tattletale", color = Palette.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text("Each screen shows the real values this phone hands to apps, grouped by what it takes to get them. Tap (i) on any value for what it is, what it links to, what resets it, what it's used for, and whether it can track you.",
                    color = Palette.text, fontSize = 15.sp)
                Spacer(Modifier.height(16.dp))
                Tracking.entries.forEach { t ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Palette.tracking(t)))
                        Spacer(Modifier.width(10.dp))
                        Text(t.label, color = Palette.text, fontSize = 15.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Tattletale has no internet permission. Alsatian Consulting · Apache-2.0 · version ${BuildInfo.version(LocalContext.current)}",
                    color = Palette.secondary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CategoryRow(cat: Category, locked: Boolean, onClick: () -> Unit) {
    val tint = Palette.tier(cat.tier)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(cat.icon, null, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(cat.title, color = Palette.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text(cat.subtitle, color = Palette.secondary, fontSize = 14.sp)
        }
        if (locked) Icon(Icons.Outlined.Lock, "Not allowed yet", tint = Palette.secondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Outlined.ChevronRight, null, tint = Palette.secondary)
    }
}

// ---------------------------------------------------------------- detail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(cat: Category, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<Report?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var run by remember { mutableIntStateOf(0) }
    var showing by remember { mutableStateOf<Item?>(null) }
    var clip by remember { mutableStateOf<String?>(null) }
    var unlocked by remember { mutableStateOf(cat.unlocked(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        unlocked = cat.unlocked(context); run++
    }
    val askHealth = rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) {
        unlocked = cat.unlocked(context); run++
    }
    LifecycleResumeEffect(Unit) {
        val now = cat.unlocked(context)
        if (now != unlocked) { unlocked = now; run++ }
        onPauseOrDispose { }
    }
    LaunchedEffect(run) {
        report = null; error = null
        runCatching { withContext(Dispatchers.IO) { cat.collect(context) } }
            .onSuccess { report = it }.onFailure { error = "${it.javaClass.simpleName}: ${it.message}" }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(cat.title,
            left = { CircleButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack) },
            right = { CircleButton(Icons.Outlined.Refresh, "Read again") { run++ } })
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 40.dp)) {
            item {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Palette.tier(cat.tier).copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(cat.icon, null, tint = Palette.tier(cat.tier))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(cat.blurb, color = Palette.secondary, fontSize = 15.sp)
                }
            }
            if (!unlocked) item {
                Column(Modifier.padding(16.dp).clip(RoundedCornerShape(20.dp)).background(Palette.card).padding(16.dp)) {
                    Text(if (cat.special != null) "${cat.special.title} is off" else "Not allowed yet", color = Palette.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(if (cat.special != null) "Turn on ${cat.special.title} for Tattletale in Settings to see what an app with it learns."
                         else "Allow it to see exactly what an app gets once you say yes. You can take it back in Settings.",
                        color = Palette.secondary, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        when {
                            cat.special == Special.Health -> askHealth.launch(HealthProbe.permissions)
                            cat.special != null -> cat.special.intent(context)?.let { runCatching { context.startActivity(it) } }
                            else -> ask.launch(cat.permissions.toTypedArray())
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = Palette.tier(cat.tier))) {
                        Text(if (cat.special != null && cat.special != Special.Health) "Open Settings" else "Allow", color = Color.Black)
                    }
                }
            }
            if (unlocked && cat.special != null && cat.special != Special.Health) item {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${cat.special.title} is on for Tattletale.", color = Palette.tier(cat.tier), fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (cat.special == Special.DeviceAdmin) {
                            // An admin removes itself; Settings' screen for this only adds.
                            context.getSystemService(android.app.admin.DevicePolicyManager::class.java).removeActiveAdmin(AdminReceiver.component(context))
                            unlocked = false; run++
                        } else cat.special.intent(context)?.let { runCatching { context.startActivity(it) } }
                    }, colors = ButtonDefaults.buttonColors(containerColor = Palette.chrome)) { Text("Turn off", color = Palette.text) }
                }
            }
            if (cat.id == "clipboard") item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Button(onClick = { clip = SpecialProbes.readClipboard(context) }, colors = ButtonDefaults.buttonColors(containerColor = Palette.chrome)) {
                        Text("Read the clipboard", color = Palette.text)
                    }
                    clip?.let { Text(it, Modifier.padding(top = 8.dp), color = Palette.text, fontFamily = FontFamily.Monospace) }
                }
            }
            report?.notice?.let { n -> item { Text(n, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = Palette.tier(cat.tier), fontSize = 14.sp) } }
            when {
                error != null -> item { Text("Could not read: $error", Modifier.padding(24.dp), color = Palette.tracking(Tracking.Identifier)) }
                report == null -> item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.tier(cat.tier)) }
                }
                else -> report!!.groups.forEach { g ->
                    item {
                        Text(g.title, Modifier.padding(start = 28.dp, top = 18.dp, bottom = 8.dp), color = Palette.secondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    item {
                        Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(Palette.card)) {
                            g.items.forEachIndexed { i, it ->
                                ValueRow(it) { showing = it }
                                if (i < g.items.size - 1) HorizontalDivider(Modifier.padding(start = 16.dp), color = Palette.divider)
                            }
                        }
                    }
                    g.note?.let { n -> item { Text(n, Modifier.padding(horizontal = 28.dp, vertical = 8.dp), color = Palette.secondary, fontSize = 13.sp) } }
                }
            }
        }
    }
    showing?.let { InfoSheet(it) { showing = null } }
}

@Composable
private fun ValueRow(item: Item, onInfo: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                item.info?.let { Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.tracking(it.tracking))); Spacer(Modifier.width(8.dp)) }
                Text(item.label, color = Palette.secondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(3.dp))
            SelectionContainer {
                Text(item.value, color = Palette.text, fontSize = 15.sp, fontFamily = if (item.info != null && item.mono) FontFamily.Monospace else FontFamily.Default, maxLines = 40)
            }
        }
        if (item.info != null) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onInfo), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Info, "What this is", tint = Palette.secondary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(item: Item, onDismiss: () -> Unit) {
    val info = item.info ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palette.card) {
        LazyColumn(Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) {
            item {
                Text(item.label, color = Palette.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SelectionContainer { Text(item.value, color = Palette.secondary, fontFamily = FontFamily.Monospace, fontSize = 14.sp, maxLines = 6) }
                Spacer(Modifier.height(16.dp))
                val tc = Palette.tracking(info.tracking)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tc.copy(alpha = 0.15f)).padding(14.dp)) {
                    Text(info.tracking.label, color = tc, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(info.why, color = Palette.text, fontSize = 14.sp)
                }
            }
            items(listOf("What it is" to info.what, "What it links to" to info.correlates, "What resets it" to info.resets, "Common uses" to info.uses)) { (h, b) ->
                Column(Modifier.padding(top = 18.dp)) {
                    Text(h, color = Palette.secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(b, color = Palette.text, fontSize = 15.sp)
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

object BuildInfo {
    fun version(c: Context): String = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "?"
}
