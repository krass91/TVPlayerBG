package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.AppTab
import kotlinx.coroutines.delay

@Composable
fun TVPlayerApp(controller: AppController) {
    var splashVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1850)
        splashVisible = false
    }

    val view = LocalView.current
    val context = LocalContext.current
    val activity = context.findActivity()
    val isTelevision = remember {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    // Immersive system bars only while the full-screen player is open.
    DisposableEffect(controller.isFullscreen) {
        if (activity != null) {
            val insets = WindowCompat.getInsetsController(activity.window, view)
            if (controller.isFullscreen) {
                insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insets.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    // Back: cancel numeric channel entry, close the in-player channel list, or leave fullscreen.
    BackHandler(
        enabled = controller.isFullscreen || controller.showFullscreenChannels || controller.channelInput.isNotEmpty()
    ) {
        when {
            controller.channelInput.isNotEmpty() -> controller.cancelChannelInput()
            controller.showFullscreenChannels -> controller.closeFullscreenChannels()
            controller.isFullscreen -> controller.exitFullscreen()
        }
    }

    // Auto-dismiss the custom toast pill.
    val toast = controller.toastMessage
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400)
            if (controller.toastMessage == toast) controller.consumeToast()
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .onPreviewKeyEvent { event -> handleRemoteKey(controller, event) }
    ) {
        val wide = maxWidth >= 840.dp
        if (controller.isFullscreen && controller.selectedChannel != null) {
            FullscreenPlayer(controller, requestInitialFocus = isTelevision)
        } else {
            MainScaffold(controller, isTelevision)
        }

        // Numeric channel entry (TV remote digits) — visible in normal and full-screen playback.
        if (controller.channelInput.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (controller.isFullscreen) 76.dp else 26.dp)
                    .zIndex(8f)
            ) {
                ChannelNumberOverlay(controller.channelInput)
            }
        }

        // Transient toast pill.
        toast?.let { message ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (wide) 36.dp else 88.dp)
                    .zIndex(6f)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xF51B1B24))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(6.dp).background(Palette.Cyan, CircleShape))
                    Text(message, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 13.5.sp), color = Color.White)
                }
            }
        }

        // Add / edit source modal.
        if (controller.addSourceOpen) {
            Box(Modifier.fillMaxSize().zIndex(7f)) {
                AddSourceDialog(controller)
            }
        }

        // Launch ignition overlay.
        AnimatedVisibility(
            visible = splashVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(520)),
            modifier = Modifier.zIndex(10f)
        ) {
            SplashScreen()
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * TV remote keys:
 *  - 0–9 / numpad accumulate a channel number (committed after 1.7 s or with OK),
 *  - CH+ / CH−, Page Up/Down and Media Next/Previous zap channels,
 *  - Media Play/Pause controls playback,
 *  - MENU / GUIDE toggles the fullscreen channel list.
 * D-pad directions and OK are left to Compose focus navigation.
 */
private fun handleRemoteKey(controller: AppController, event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    // Any key press wakes the fullscreen controls and restarts their auto-hide timer.
    controller.noteInteraction()
    if (controller.addSourceOpen) return false
    val code = event.nativeKeyEvent.keyCode

    val digitsAllowed = controller.isFullscreen || controller.tab == AppTab.HOME
    if (digitsAllowed) {
        val digit = when (code) {
            in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> ('0' + (code - AndroidKeyEvent.KEYCODE_0))
            in AndroidKeyEvent.KEYCODE_NUMPAD_0..AndroidKeyEvent.KEYCODE_NUMPAD_9 -> ('0' + (code - AndroidKeyEvent.KEYCODE_NUMPAD_0))
            else -> null
        }
        if (digit != null) {
            controller.handleChannelDigit(digit)
            return true
        }
        if (code == AndroidKeyEvent.KEYCODE_DEL || code == AndroidKeyEvent.KEYCODE_FORWARD_DEL) {
            if (controller.channelInput.isNotEmpty()) {
                controller.handleChannelBackspace()
                return true
            }
        }
        if ((code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER || code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER) &&
            controller.channelInput.isNotEmpty()
        ) {
            controller.commitChannelInputNow()
            return true
        }
    }

    if (controller.isFullscreen || controller.tab == AppTab.HOME) {
        when (code) {
            AndroidKeyEvent.KEYCODE_CHANNEL_UP,
            AndroidKeyEvent.KEYCODE_PAGE_UP,
            AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
                controller.prevNextChannel(1)
                return true
            }
            AndroidKeyEvent.KEYCODE_CHANNEL_DOWN,
            AndroidKeyEvent.KEYCODE_PAGE_DOWN,
            AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                controller.prevNextChannel(-1)
                return true
            }
            // Fire TV remotes have |<< and >>| buttons (KEYCODE_MEDIA_REWIND / FAST_FORWARD):
            // while a recording plays from the archive they seek −10 / +10 s, otherwise they zap.
            AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (controller.archiveProgramme != null) controller.seekArchiveBy(-10_000L)
                else controller.prevNextChannel(-1)
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (controller.archiveProgramme != null) controller.seekArchiveBy(10_000L)
                else controller.prevNextChannel(1)
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                controller.togglePlayPause()
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (controller.status != com.tvplayerbg.app.PlaybackStatus.PLAYING &&
                    controller.status != com.tvplayerbg.app.PlaybackStatus.ERROR
                ) {
                    controller.togglePlayPause()
                }
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (controller.status == com.tvplayerbg.app.PlaybackStatus.PLAYING) controller.togglePlayPause()
                return true
            }
        }
    }

    if (controller.isFullscreen && code == AndroidKeyEvent.KEYCODE_GUIDE) {
        controller.toggleFullscreenGuide()
        return true
    }
    if (controller.isFullscreen && code == AndroidKeyEvent.KEYCODE_MENU) {
        controller.toggleFullscreenChannels()
        return true
    }
    return false
}

@Composable
private fun MainScaffold(controller: AppController, isTelevision: Boolean) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val wide = maxWidth >= 840.dp
        if (wide) {
            val sidebarWidth: Dp = if (maxWidth >= 1180.dp) 300.dp else 240.dp
            Row(Modifier.fillMaxSize()) {
                Sidebar(controller, sidebarWidth, requestInitialFocus = isTelevision)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    MainContent(controller, wide = true)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                MobileTopBar(controller)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    MainContent(controller, wide = false)
                }
                MobileBottomBar(controller, requestInitialFocus = isTelevision)
            }
        }
    }
}

@Composable
private fun MainContent(controller: AppController, wide: Boolean) {
    Box(Modifier.fillMaxSize()) {
        when (controller.tab) {
            AppTab.HOME -> HomeScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.CHANNELS -> ChannelsScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.GUIDE -> GuideScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.FAVORITES -> FavoritesScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.SEARCH -> SearchScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.SOURCES -> SourcesScreen(controller, wide, Modifier.fillMaxSize())
            AppTab.SETTINGS -> SettingsScreen(controller, wide, Modifier.fillMaxSize())
        }
        // The live picture is shown only on the Home screen (right-side panel); other tabs never
        // show a minimised floating player / preview card.
    }
}

// ---------------------------------------------------------------- wide sidebar (Arc modern sidebar)

@Composable
private fun Sidebar(controller: AppController, width: Dp, requestInitialFocus: Boolean = false) {
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            delay(400)
            runCatching { initialFocus.requestFocus() }
        }
    }
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .padding(start = 24.dp, end = 18.dp, top = 26.dp, bottom = 20.dp)
    ) {
        // Profile / home badge.
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Palette.Cyan, Palette.Blue, Palette.Violet)))
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("BG", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 0.4.sp), color = Color.White)
        }
        Spacer(Modifier.height(96.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppTab.entries.forEach { tab ->
                SidebarNavItem(
                    tab = tab,
                    selected = controller.tab == tab,
                    requester = if (controller.tab == tab) initialFocus else null,
                    onClick = {
                        controller.selectTab(tab)
                        if (tab == AppTab.SOURCES) controller.refreshProfiles()
                    }
                )
            }
        }

        Spacer(Modifier.weight(1f))
        BrandLockup(markSize = 34.dp, fontSize = 22.sp)
    }
}

@Composable
private fun SidebarNavItem(
    tab: AppTab,
    selected: Boolean,
    requester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bg by animateColorAsState(
        when {
            focused -> Color(0xFF1E1E27)
            selected -> Color(0xFF0E0E13)
            else -> Color.Transparent
        },
        tween(140), label = "navBg"
    )
    val border by animateColorAsState(
        when {
            focused -> Color.White
            selected -> Color.White.copy(alpha = 0.82f)
            else -> Color.Transparent
        },
        tween(140), label = "navBorder"
    )
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, tween(140), label = "navScale")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(
                width = when {
                    focused -> 2.dp
                    selected -> 1.5.dp
                    else -> 0.dp
                },
                color = border,
                shape = shape
            )
            .focusClickable(onClick = onClick) { focused = it }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = if (selected || focused) Color.White else Color(0xFFB6B6C4),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = tab.label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 17.sp
            ),
            color = if (selected || focused) Color.White else Color(0xFFC9C9D5),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------- mobile chrome

@Composable
private fun MobileTopBar(controller: AppController) {
    Column(Modifier.fillMaxWidth().background(Palette.Bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandLockup(
                markSize = 30.dp,
                fontSize = 19.sp,
                modifier = Modifier.focusClick { controller.selectTab(AppTab.HOME) }
            )
            Spacer(Modifier.weight(1f))
            CircleIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = tr("Търсене"),
                onClick = { controller.openSearch() },
                size = 38.dp,
                iconSize = 19.dp,
                background = Color(0xFF121218),
                borderColor = Palette.Stroke
            )
            Spacer(Modifier.width(8.dp))
            CircleIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = tr("Настройки"),
                onClick = { controller.selectTab(AppTab.SETTINGS) },
                size = 38.dp,
                iconSize = 19.dp,
                background = Color(0xFF121218),
                borderColor = Palette.Stroke
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.StrokeSoft))
    }
}

@Composable
private fun MobileBottomBar(controller: AppController, requestInitialFocus: Boolean = false) {
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            delay(400)
            runCatching { initialFocus.requestFocus() }
        }
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFA0A0A0E))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.StrokeSoft))
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTab.bottomBarItems.forEach { tab ->
                val selected = controller.tab == tab
                var focused by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (selected) Modifier.focusRequester(initialFocus) else Modifier)
                        .focusClickable(onClick = { controller.selectTab(tab) }) { focused = it },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    selected -> Color.White.copy(alpha = 0.14f)
                                    focused -> Color.White.copy(alpha = 0.09f)
                                    else -> Color.Transparent
                                }
                            )
                            .border(if (focused) 1.5.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected || focused) Color.White else Palette.TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.sp
                        ),
                        color = if (selected) Color.White else if (focused) Color.White else Palette.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
