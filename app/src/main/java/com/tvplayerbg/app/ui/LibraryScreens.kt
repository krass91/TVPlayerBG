package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.trf
import com.tvplayerbg.app.util.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.AppController
import com.tvplayerbg.app.AppTab
import com.tvplayerbg.app.model.Category
import com.tvplayerbg.app.model.Channel
import kotlinx.coroutines.delay

@Composable
private fun ScreenScaffold(
    controller: AppController,
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    Box(modifier.fillMaxSize().background(Palette.Bg)) {
        // Soft Arc-style top aura.
        Box(
            Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Palette.Blue.copy(alpha = 0.20f), Palette.Violet.copy(alpha = 0.08f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(220f, -40f),
                        radius = 900f
                    )
                )
        )
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 30.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = 11.sp),
                        color = Palette.Cyan
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.6).sp),
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    actions()
                }
            }
            content()
        }
    }
}

@Composable
private fun ChannelGrid(
    controller: AppController,
    list: List<Channel>,
    enableFocusPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val showNumbers = controller.prefs.showNumbers()
    // No inline/focus preview here: the live picture lives only on the Home screen. Selecting a
    // channel in this grid opens it directly on the big screen (fullscreen).
    BoxWithConstraints(modifier.fillMaxSize()) {
        val phoneGrid = maxWidth < 700.dp
        val columns = if (!phoneGrid) GridCells.Adaptive(minSize = 176.dp) else GridCells.Fixed(2)
        val previewOpen = controller.previewChannel != null
        LazyVerticalGrid(
            columns = columns,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = if (phoneGrid) 20.dp else 48.dp, end = if (phoneGrid) 20.dp else 48.dp, top = 10.dp, bottom = if (previewOpen) 350.dp else 130.dp),
            horizontalArrangement = Arrangement.spacedBy(if (phoneGrid) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (phoneGrid) 10.dp else 14.dp)
        ) {
            items(list, key = { it.key() }) { ch ->
                ChannelTile(
                    channel = ch,
                    isFavorite = controller.isFavorite(ch),
                    isPlaying = controller.playingChannel?.key() == ch.key(),
                    showNumber = showNumbers,
                    onFavorite = { controller.toggleFavorite(ch) },
                    onClick = { controller.openChannelFullscreen(ch) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ChannelsScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    val channels = controller.channels
    val categories = controller.categories.filter { it.id != Category.ALL && it.id != Category.FAVOURITES }
    val validIds = remember(categories) { categories.map { it.id }.toSet() + Category.ALL }
    val categoryId = if (controller.selectedCategoryId in validIds) controller.selectedCategoryId else Category.ALL
    val list = when (categoryId) {
        Category.ALL -> channels
        else -> channels.filter { it.groupKey() == categoryId }
    }
    if (wide) {
        // Wide layout uses a slightly tighter header block so the grid stays above the fold.
        Column(modifier.fillMaxSize().background(Palette.Bg)) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(260.dp).background(
                        Brush.radialGradient(
                            listOf(Palette.Blue.copy(alpha = 0.20f), Palette.Violet.copy(alpha = 0.08f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(220f, -40f),
                            radius = 900f
                        )
                    )
                )
                Column(Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("БИБЛИОТЕКА"), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = 11.sp), color = Palette.Cyan)
                            Spacer(Modifier.height(5.dp))
                            Text(tr("Канали"), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.6.sp)), color = Color.White)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                trf("{0} канала  •  {1}", channels.size, controller.activeProfile?.displayName() ?: "TVPlayerBG"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            GhostPill(tr("Търсене"), Icons.Rounded.Search, { controller.selectTab(AppTab.SEARCH) }, height = 44.dp)
                            GhostPill(tr("Обнови"), Icons.Rounded.Refresh, { controller.refreshChannels(true) }, height = 44.dp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "cat-all") {
                            CategoryChip(tr("Всички"), channels.size, categoryId == Category.ALL) { controller.selectedCategoryId = Category.ALL }
                        }
                        items(categories, key = { "cat-${it.id}" }) { cat ->
                            CategoryChip(cat.name, cat.count, categoryId == cat.id) { controller.selectedCategoryId = cat.id }
                        }
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                if (list.isEmpty()) {
                    EmptyState(Icons.Rounded.LiveTv, tr("Няма канали"), tr("В тази категория все още няма канали. Изберете друга категория или обновете източника."))
                } else {
                    ChannelGrid(controller, list, enableFocusPreview = true)
                }
            }
        }
        return
    }

    // Phones / narrow widths.
    BoxWithConstraints(modifier.fillMaxSize().background(Palette.Bg)) {
        val hp = 20.dp
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(240.dp).background(
                        Brush.radialGradient(
                            listOf(Palette.Blue.copy(alpha = 0.22f), Palette.Violet.copy(alpha = 0.08f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(80f, 0f),
                            radius = 600f
                        )
                    )
                )
                Column(Modifier.fillMaxWidth().padding(start = hp, end = hp, top = 14.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("БИБЛИОТЕКА"), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, fontSize = 10.sp), color = Palette.Cyan)
                            Text(tr("Канали"), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 27.sp), color = Color.White)
                            Text(trf("{0} канала  •  {1}", channels.size, controller.activeProfile?.displayName() ?: "TVPlayerBG"), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = Palette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        CircleIconButton(Icons.Rounded.Search, tr("Търсене"), { controller.selectTab(AppTab.SEARCH) }, size = 42.dp, background = Color(0xFF121218), borderColor = Palette.Stroke)
                        Spacer(Modifier.width(8.dp))
                        CircleIconButton(Icons.Rounded.Refresh, tr("Обнови"), { controller.refreshChannels(true) }, size = 42.dp, background = Color(0xFF121218), borderColor = Palette.Stroke)
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
                        item(key = "cat-all-m") {
                            CategoryChip(tr("Всички"), channels.size, categoryId == Category.ALL) { controller.selectedCategoryId = Category.ALL }
                        }
                        items(categories, key = { "cat-m-${it.id}" }) { cat ->
                            CategoryChip(cat.name, cat.count, categoryId == cat.id) { controller.selectedCategoryId = cat.id }
                        }
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                if (list.isEmpty()) {
                    EmptyState(Icons.Rounded.LiveTv, tr("Няма канали"), tr("В тази категория все още няма канали. Изберете друга категория или обновете източника."))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = hp, end = hp, top = 12.dp, bottom = if (controller.previewChannel != null) 330.dp else 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.key() }) { ch ->
                            ChannelTile(
                                channel = ch,
                                isFavorite = controller.isFavorite(ch),
                                isPlaying = controller.playingChannel?.key() == ch.key(),
                                showNumber = controller.prefs.showNumbers(),
                                onFavorite = { controller.toggleFavorite(ch) },
                                onClick = { controller.openChannelFullscreen(ch) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    val favorites = controller.favorites
    ScreenScaffold(
        controller = controller,
        eyebrow = tr("КОЛЕКЦИЯ"),
        title = tr("Любими канали"),
        subtitle = if (favorites.isEmpty()) tr("Запазете каналите, които гледате най-често") else trf("{0} запазени канала  •  {1}", favorites.size, controller.activeProfile?.displayName() ?: "TVPlayerBG"),
        modifier = modifier
    ) {
        if (favorites.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = tr("Няма любими канали"),
                    body = tr("Натиснете сърцето върху канал или върху „Добави в любими“ в началния екран, за да го запазите тук за бърз достъп."),
                    action = {
                        PrimaryPill(tr("Разгледай каналите"), Icons.Rounded.LiveTv, { controller.selectTab(AppTab.CHANNELS) })
                    },
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        } else {
            ChannelGrid(controller, favorites, enableFocusPreview = true)
        }
    }
}

@Composable
fun SearchScreen(controller: AppController, wide: Boolean, modifier: Modifier = Modifier) {
    val query = controller.searchQuery
    val results = controller.searchChannels(query)
    val categories = controller.categories.filter { it.id != Category.ALL && it.id != Category.FAVOURITES && it.count > 0 }
    val focusManager = LocalFocusManager.current
    var fieldFocused by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize().background(Palette.Bg)) {
        val compactSearch = maxWidth < 700.dp
        Box(
            Modifier.fillMaxWidth().height(300.dp).background(
                Brush.radialGradient(
                    listOf(Palette.Violet.copy(alpha = 0.20f), Palette.Blue.copy(alpha = 0.08f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(120f, -60f),
                    radius = 900f
                )
            )
        )
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val phone = maxWidth < 700.dp
                val hp = if (phone) 20.dp else 48.dp
                Column(Modifier.fillMaxWidth().padding(start = hp, end = hp, top = if (phone) 14.dp else 30.dp, bottom = 8.dp)) {
                    Text(tr("ОТКРИЙ"), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = 11.sp), color = Palette.Cyan)
                    Spacer(Modifier.height(5.dp))
                    Text(tr("Търсене"), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (phone) 28.sp else 36.sp, lineHeight = if (phone) 33.sp else 42.sp, letterSpacing = (-0.6).sp), color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("Намерете канал по име, номер или категория"),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (phone) 13.sp else 14.sp),
                        color = Palette.TextSecondary
                    )
                    Spacer(Modifier.height(if (phone) 12.dp else 16.dp))
                    // Large Arc-style search field.
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(if (phone) 1f else 0.72f)
                            .height(if (phone) 52.dp else 58.dp)
                            .clip(shape)
                            .background(Color(0xF2121218))
                            .border(if (fieldFocused) 2.dp else 1.dp, if (fieldFocused) Color.White.copy(alpha = 0.85f) else Palette.Stroke, shape)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = if (fieldFocused) Color.White else Palette.TextSecondary, modifier = Modifier.size(22.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    tr("Търсете канал, група или номер…"),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = if (phone) 14.sp else 16.sp),
                                    color = Palette.TextTertiary,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { controller.searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = DMSans, fontWeight = FontWeight.Medium, fontSize = if (phone) 15.sp else 17.sp, color = Color.White),
                                cursorBrush = SolidColor(Palette.Cyan),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { fieldFocused = it.isFocused }
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .focusClick { controller.searchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = tr("Изчисти"), tint = Color.White, modifier = Modifier.size(17.dp))
                            }
                        }
                    }

                    if (query.isBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Text(tr("Категории"), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Palette.TextSecondary)
                        Spacer(Modifier.height(9.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 12.dp)) {
                            items(categories, key = { "search-cat-${it.id}" }) { cat ->
                                CategoryChip(cat.name, cat.count, selected = false) {
                                    controller.searchQuery = cat.name
                                    focusManager.clearFocus()
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (results.isEmpty()) trf("Няма намерени канали за „{0}“", query) else trf("Намерени: {0} {1}", results.size, tr(if (results.size == 1) "канал" else "канала")),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                when {
                    query.isBlank() -> {
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = if (compactSearch) tr("Търсене на канали") else tr("Търсете във всички канали"),
                            body = tr("Въведете име, част от името, номер или категория. Резултатите се показват веднага, а избраният канал се отваря директно в началния екран."),
                            modifier = Modifier.padding(top = if (compactSearch) 4.dp else 18.dp)
                        )
                    }
                    results.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = tr("Няма съвпадения"),
                            body = tr("Опитайте с друга дума или изберете категория от бързите предложения по-горе."),
                            modifier = Modifier.padding(top = 18.dp)
                        )
                    }
                    else -> ChannelGrid(controller, results)
                }
            }
        }
    }
}
