package com.pebble.player.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Profile
import com.pebble.player.data.Store
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * TV-safe text input that NEVER triggers the soft keyboard when merely receiving D-pad focus.
 * Users navigate onto it freely with the remote, and only pressing OK/Enter opens the keyboard.
 * Pressing Back or IME Search/Done closes the keyboard and returns focus cleanly to the button.
 */
@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: String = "search",
    imeAction: ImeAction = ImeAction.Search,
    accent: Color = MaterialTheme.colorScheme.primary,
    onSubmit: () -> Unit = {},
    height: Dp = 58.dp,
    maxLength: Int = 64,
) {
    val kb = LocalSoftwareKeyboardController.current
    val focusMgr = LocalFocusManager.current
    val lowRam = LocalLowRam.current
    val shellFocus = remember { FocusRequester() }
    val inputFocus = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    fun finishEditing() {
        editing = false
        kb?.hide()
        focusMgr.clearFocus(force = false)
        onSubmit()
        runCatching { shellFocus.requestFocus() }
    }

    LaunchedEffect(editing) {
        if (editing) {
            delay(40)
            runCatching { inputFocus.requestFocus() }
            kb?.show()
        }
    }

    BackHandler(editing) { finishEditing() }

    val borderCol by animateColorAsState(
        targetValue = when {
            editing -> accent
            focused -> Color.White
            else -> Color.White.copy(alpha = 0.16f)
        },
        animationSpec = tween(if (lowRam) 0 else 160),
        label = "tvFieldBorder",
    )
    val bgCol by animateColorAsState(
        targetValue = when {
            editing -> Color(0xFF1F1C2E)
            focused -> Color(0xFF231F36)
            else -> Color.White.copy(alpha = 0.08f)
        },
        animationSpec = tween(if (lowRam) 0 else 160),
        label = "tvFieldBg",
    )
    val sc by animateFloatAsState(
        targetValue = if ((focused || editing) && !lowRam) 1.015f else 1f,
        animationSpec = tween(if (lowRam) 0 else 160, easing = FastOutSlowInEasing),
        label = "tvFieldScale",
    )

    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .clip(RoundedCornerShape(height / 2))
            .background(bgCol)
            .border(if (focused || editing) 2.5.dp else 1.dp, borderCol, RoundedCornerShape(height / 2))
            .focusRequester(shellFocus)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .onPreviewKeyEvent { ev ->
                if (ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!editing) {
                            editing = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        if (editing) {
                            finishEditing()
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .clickable {
                if (!editing) editing = true
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (focused || editing) accent else Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                leadingIcon,
                null,
                Modifier.size(20.dp),
                tint = if (focused || editing) Color.White else Color.White.copy(alpha = 0.85f),
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (editing) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        color = Color.White.copy(alpha = 0.45f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(it.take(maxLength)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onSearch = { finishEditing() },
                        onDone = { finishEditing() },
                        onGo = { finishEditing() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocus),
                )
            } else {
                Text(
                    text = value.ifBlank { placeholder },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (value.isNotBlank()) Color.White else Color.White.copy(alpha = 0.56f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value.isNotEmpty() && !editing) {
            Box(
                Modifier
                    .size(36.dp)
                    .tvFocusRing(CircleShape, focusedColor = Color.White, focusedWidth = 2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon("close", t("Clear"), Modifier.size(18.dp), tint = Color.White)
            }
        } else if (focused && !editing) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    "OK",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}

/** Cinematic TV focusable pill button used across TV onboarding, shell, and dialogs. */
@Composable
internal fun TvActionPill(
    text: String,
    icon: String? = null,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.06f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tvPillScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> Color.White
            primary -> cs.primary
            else -> Color.White.copy(alpha = 0.14f)
        },
        animationSpec = tween(if (lowRam) 0 else 150),
        label = "tvPillBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            focused -> Color(0xFF0E0C16)
            primary -> cs.onPrimary
            else -> Color.White
        },
        animationSpec = tween(if (lowRam) 0 else 150),
        label = "tvPillFg",
    )
    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(height / 2))
            .background(bg)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = if (primary) 0f else 0.14f),
                shape = RoundedCornerShape(height / 2),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = fg)
        Text(
            text,
            color = fg,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            softWrap = true,
        )
    }
}

private const val TV_ONB_LAST = 5

/**
 * Full-screen cinematic Android TV / Google TV onboarding & profile setup.
 * Designed strictly for 10-foot living-room screens with D-pad navigation, zero tablet/phone chrome,
 * exact in-app icons, and OK-to-edit text input so the keyboard never pops up unexpectedly.
 */
@Composable
fun TvOnboarding(prefs: Prefs, store: Store) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lowRam = LocalLowRam.current
    val accent = cs.primary
    var step by remember { mutableIntStateOf(0) }
    var back by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(prefs.profile) }
    val ramMb = remember { totalRamMb(ctx) }
    val startFocus = remember { FocusRequester() }

    fun go(n: Int) {
        back = n < step
        step = n.coerceIn(0, TV_ONB_LAST)
    }

    fun finish() = scope.launch {
        store.saveProfile(profile)
        store.put(K.onb, true)
    }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { startFocus.requestFocus() }
    }

    BackHandler(step in 1 until TV_ONB_LAST) { go(step - 1) }

    val stepInfo = when (step) {
        0 -> t("Welcome to Pebble") to (t("Your videos, your style.") + " " + t("Everything stays on your device."))
        1 -> t("What should we call you?") to t("Your name shows in the greeting. You can skip this.")
        2 -> t("Pick your avatar") to t("Choose an emoji and a color.")
        3 -> t("Appearance") to t("Theme, colors and layout")
        4 -> t("Playback and feel") to t("Switch on what you like.")
        else -> t("Setting things up") to t("Ready to go")
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF090710)),
    ) {
        // Atmospheric living-room glow using the selected accent color.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.2f),
                    radius = size.width * 0.72f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF7B61FF).copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.86f),
                    radius = size.width * 0.65f,
                ),
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 44.dp, vertical = 28.dp),
        ) {
            // Top bar: exact app logo + step pills + Skip button.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StaticMark(42.dp)
                Text(
                    "Pebble",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.weight(1f))
                if (step < TV_ONB_LAST) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (i in 0 until TV_ONB_LAST) {
                            val w by animateDpAsState(
                                targetValue = if (i == step) 34.dp else 10.dp,
                                animationSpec = tween(if (lowRam) 0 else 220),
                                label = "tvDotW",
                            )
                            val col by animateColorAsState(
                                targetValue = when {
                                    i == step -> accent
                                    i < step -> accent.copy(alpha = 0.55f)
                                    else -> Color.White.copy(alpha = 0.2f)
                                },
                                animationSpec = tween(if (lowRam) 0 else 180),
                                label = "tvDotC",
                            )
                            Box(Modifier.height(8.dp).width(w).clip(CircleShape).background(col))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    TvActionPill(t("Skip"), height = 42.dp) { finish() }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Main widescreen 2-column TV setup area.
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(44.dp),
            ) {
                // Left cinematic hero column.
                Column(
                    Modifier.weight(0.42f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (step == 0) {
                        AppMark(112)
                    } else {
                        Box(
                            Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Avatar(profile, 66.dp)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Crossfade(stepInfo, animationSpec = tween(if (lowRam) 0 else 220), label = "tvOnbTitle") { (title, sub) ->
                        Column {
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                lineHeight = 40.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                sub,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.72f),
                                lineHeight = 24.sp,
                            )
                        }
                    }
                    if (step in 1 until TV_ONB_LAST) {
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accent.copy(alpha = 0.2f))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon("tv", null, Modifier.size(16.dp), tint = accent)
                            Text(
                                t("Step {0} of {1}", step, TV_ONB_LAST - 1),
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Right interactive TV card panel.
                Box(
                    Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(32.dp))
                        .background(Color(0xFF13101E).copy(alpha = 0.88f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(32.dp))
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            if (lowRam) {
                                fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                            } else {
                                val dir = if (back) -1 else 1
                                (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 4 } + fadeIn(tween(240))) togetherWith
                                    (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -dir * it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "tvOnbStep",
                    ) { s ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            when (s) {
                                0 -> {
                                    Text(
                                        t("TV Mode"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accent,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.4.sp,
                                    )
                                    Text(
                                        t("Make Pebble work the way you like"),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TvInfoChip("tv", "Android TV")
                                        if (ramMb > 0) TvInfoChip("memory", "$ramMb MB RAM")
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    TvActionPill(
                                        text = t("Get started"),
                                        icon = "arrow_forward",
                                        primary = true,
                                        modifier = Modifier.focusRequester(startFocus),
                                        height = 56.dp,
                                    ) { go(1) }
                                }
                                1 -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                        Avatar(profile, 72.dp)
                                        Column {
                                            Text(
                                                profile.name.ifBlank { t("Guest") },
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                t("Your profile"),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.65f),
                                            )
                                        }
                                    }
                                    TvTextField(
                                        value = profile.name,
                                        onValueChange = { profile = profile.copy(name = it.take(24)) },
                                        placeholder = t("Your name"),
                                        leadingIcon = "edit",
                                        imeAction = ImeAction.Done,
                                        accent = accent,
                                        modifier = Modifier.fillMaxWidth(),
                                        maxLength = 24,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TvActionPill(t("Back"), "arrow_back") { go(0) }
                                        TvActionPill(t("Next"), "arrow_forward", primary = true) { go(2) }
                                    }
                                }
                                2 -> {
                                    EmojiColorPicker(profile, compact = true) { profile = it }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TvActionPill(t("Back"), "arrow_back") { go(1) }
                                        TvActionPill(t("Next"), "arrow_forward", primary = true) { go(3) }
                                    }
                                }
                                3 -> {
                                    val modes = listOf(
                                        Triple(0, "contrast", t("Same as device")),
                                        Triple(1, "light_mode", t("Light")),
                                        Triple(2, "dark_mode", t("Dark")),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        modes.forEach { (id, icon, label) ->
                                            val sel = prefs.theme == id
                                            Column(
                                                Modifier
                                                    .weight(1f)
                                                    .tvFocusRing(RoundedCornerShape(22.dp), focusedColor = Color.White, focusedWidth = 2.5.dp)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .background(if (sel) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.07f))
                                                    .border(
                                                        1.5.dp,
                                                        if (sel) accent else Color.White.copy(alpha = 0.12f),
                                                        RoundedCornerShape(22.dp),
                                                    )
                                                    .clickable { scope.launch { store.put(K.theme, id) } }
                                                    .padding(vertical = 16.dp, horizontal = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(icon, null, Modifier.size(26.dp), tint = if (sel) accent else Color.White)
                                                Text(
                                                    label,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 2,
                                                    lineHeight = 16.sp,
                                                )
                                            }
                                        }
                                    }
                                    SwatchGrid(selected = prefs.accent, autoOption = false, enabled = true, compact = true) { c ->
                                        scope.launch { store.put(K.accent, c) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TvActionPill(t("Back"), "arrow_back") { go(2) }
                                        TvActionPill(t("Next"), "arrow_forward", primary = true) { go(4) }
                                    }
                                }
                                4 -> {
                                    TvOnbToggle(
                                        icon = "play_circle",
                                        title = t("Autoplay"),
                                        sub = t("Start as soon as a video opens"),
                                        checked = prefs.autoplay,
                                    ) { v -> scope.launch { store.put(K.autoplay, v) } }
                                    TvOnbToggle(
                                        icon = "history",
                                        title = t("Resume where you stopped"),
                                        sub = t("Continue from your last position"),
                                        checked = prefs.resume,
                                    ) { v -> scope.launch { store.put(K.resume, v) } }
                                    TvOnbToggle(
                                        icon = "memory",
                                        title = t("Low-RAM mode"),
                                        sub = if (ramMb > 0) "Detected $ramMb MB RAM" else "1 GB RAM optimization",
                                        checked = resolveLowRam(ctx, prefs.lowRamMode),
                                    ) { v -> scope.launch { store.put(K.lowRamMode, if (v) 1 else 2) } }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TvActionPill(t("Back"), "arrow_back") { go(3) }
                                        TvActionPill(t("Finish"), "check", primary = true) { go(TV_ONB_LAST) }
                                    }
                                }
                                else -> TvProcessingPane(prefs, profile, store) { finish() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvInfoChip(icon: String, label: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.9f))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TvOnbToggle(icon: String, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(RoundedCornerShape(22.dp), focusedColor = Color.White, focusedWidth = 2.5.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (checked) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (checked) accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (checked) accent else Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(sub, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }
        PebbleSwitch(checked, onChange)
    }
}

@Composable
private fun TvProcessingPane(prefs: Prefs, profile: Profile, store: Store, onFinished: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    val labels = listOf(
        t("Saving your profile") to profile.name.ifBlank { t("Guest") },
        t("Applying your theme") to listOf(t("System"), t("Light"), t("Dark"))[prefs.theme.coerceIn(0, 2)],
        t("Tuning playback") to t("TV Mode"),
        t("Getting everything ready") to t("Ready to go"),
    )
    var done by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        store.saveProfile(profile)
        val stepDelay = if (lowRam) 320L else 460L
        for (i in labels.indices) {
            delay(stepDelay)
            done = i + 1
        }
        delay(280)
        finished = true
        delay(1000)
        onFinished()
    }

    val progress by animateFloatAsState(
        targetValue = done / labels.size.toFloat(),
        animationSpec = tween(if (lowRam) 120 else 320, easing = FastOutSlowInEasing),
        label = "tvOnbProg",
    )

    Column(
        Modifier.fillMaxWidth().heightIn(min = 260.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                color = accent,
                trackColor = Color.White.copy(alpha = 0.14f),
                strokeWidth = 6.dp,
            )
            if (finished) {
                Box(
                    Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("check", null, Modifier.size(44.dp), tint = Color.White)
                }
            } else {
                Avatar(profile, 78.dp)
            }
        }
        Text(
            if (finished) (if (profile.name.isBlank()) t("You're all set") else t("You're all set, {0}", profile.name))
            else t("Setting things up"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            labels.forEachIndexed { i, (label, v) ->
                val ok = i < done
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = if (ok) 0.1f else 0.04f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (ok) accent else Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ok) Icon("check", null, Modifier.size(16.dp), tint = Color.White)
                    }
                    Text(
                        label,
                        color = Color.White.copy(alpha = if (ok) 1f else 0.55f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                    )
                    Text(
                        v,
                        color = accent.copy(alpha = if (ok) 1f else 0f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Widescreen TV profile editor with OK-to-edit name field so D-pad never pops up the keyboard. */
@Composable
fun TvProfileDialog(p: Profile, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var cur by remember { mutableStateOf(p) }
    val accent = MaterialTheme.colorScheme.primary
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 56.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFF141120))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(32.dp))
                    .padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    StaticMark(40.dp)
                    Text(t("Your profile"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                    TvActionPill(t("Cancel"), "close", height = 46.dp, onClick = onDismiss)
                    TvActionPill(t("Save"), "check", primary = true, height = 46.dp) { onSave(cur) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                    Column(
                        Modifier.width(260.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Avatar(cur, 112.dp)
                        TvTextField(
                            value = cur.name,
                            onValueChange = { cur = cur.copy(name = it.take(24)) },
                            placeholder = t("Name"),
                            leadingIcon = "edit",
                            imeAction = ImeAction.Done,
                            accent = accent,
                            modifier = Modifier.fillMaxWidth(),
                            maxLength = 24,
                        )
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        EmojiColorPicker(cur, compact = true) { cur = it }
                    }
                }
            }
        }
    }
}
