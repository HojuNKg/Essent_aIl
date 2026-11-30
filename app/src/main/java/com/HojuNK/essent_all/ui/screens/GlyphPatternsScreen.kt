package com.HojuNK.essent_all.ui.screens

import com.HojuNK.essent_all.util.*

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.view.Surface as ViewSurface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.HojuNK.essent_all.R
import com.HojuNK.essent_all.*
import com.HojuNK.essent_all.model.*
import com.HojuNK.essent_all.util.*
import com.HojuNK.essent_all.ui.components.*
import com.HojuNK.essent_all.ui.editor.GlyphAddPanel
import com.HojuNK.essent_all.EssentialKeyService
import kotlinx.coroutines.launch
import java.util.UUID

enum class GlyphFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    SINGLE(R.string.tap_single),
    LONG(R.string.tap_long),
    DOUBLE(R.string.tap_double),
    TRIPLE(R.string.tap_triple)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GlyphPatternsScreen(
    keyMap: KeyMap,
    apps: List<AppInfo>?,
    onOpenSettings: () -> Unit,
    onEditPattern: (Macro) -> Unit,
    onShowAccessibilityError: () -> Unit,
    isSelectionMode: Boolean = false,
    onSelectionModeChange: (Boolean) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val radialMenuState = LocalRadialMenuState.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val glyphActive by GlyphController.glyphActive.collectAsState()

    LaunchedEffect(Unit) {
        GlyphController.init(ctx)
    }

    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val topBarBg = if (useDark) Color.Black else Color.White
    val textColor = if (useDark) Color.White else Color.Black
    val mutedColor = if (useDark) Color.Gray else Color.DarkGray
    
    var showViewAndSortDialog by remember { mutableStateOf(false) }

    var localSelectionMode by remember { mutableStateOf(isSelectionMode) }
    LaunchedEffect(isSelectionMode) {
        localSelectionMode = isSelectionMode
    }
    val updateSelectionMode: (Boolean) -> Unit = { active ->
        localSelectionMode = active
        onSelectionModeChange(active)
    }

    var selectedPatternIds by remember { mutableStateOf(setOf<String>()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val staggeredGridState = rememberLazyStaggeredGridState()

    BackHandler(enabled = localSelectionMode) {
        updateSelectionMode(false)
        selectedPatternIds = emptySet()
    }

    val sortedPatterns = remember(keyMap.glyphPatterns, keyMap.glyphPatternsSortOption, keyMap.glyphPatternsSortAscending) {
        val base = keyMap.glyphPatterns.map { if (it.createdAt <= 0L) it.copy(createdAt = System.currentTimeMillis()) else it }
        val ascending = keyMap.glyphPatternsSortAscending
        when (keyMap.glyphPatternsSortOption) {
            ListSortOption.CREATION_DATE -> if (ascending) base.sortedBy { it.createdAt } else base.sortedByDescending { it.createdAt }
            ListSortOption.ALPHABETICAL -> if (ascending) base.sortedBy { it.title.lowercase() } else base.sortedByDescending { it.title.lowercase() }
            ListSortOption.RANKING -> if (ascending) base else base.reversed()
        }
    }

    var selectedFilters by remember { mutableStateOf(setOf<GlyphFilter>()) }

    val filteredPatterns = remember(sortedPatterns, selectedFilters, keyMap) {
        sortedPatterns.filter { pattern ->
            val actionStr = "${Config.ACTION_GLYPH_PATTERN_PREFIX}${pattern.id}"
            if (selectedFilters.isEmpty()) true
            else selectedFilters.any { filter ->
                when (filter) {
                    GlyphFilter.SINGLE -> keyMap.single == actionStr
                    GlyphFilter.LONG -> keyMap.long == actionStr
                    GlyphFilter.DOUBLE -> keyMap.double == actionStr
                    GlyphFilter.TRIPLE -> keyMap.triple == actionStr
                    else -> false
                }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val rotation = ctx.display?.rotation ?: ViewSurface.ROTATION_0
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nothingBlur(enabled = radialMenuState != null),
            topBar = {
                if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                    TopAppBar(
                        title = {
                            if (localSelectionMode) {
                                Text(stringResource(R.string.selected_count, selectedPatternIds.size), color = textColor, fontWeight = FontWeight.Bold)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TypewriterTitle(targetText = stringResource(R.string.games_title), animate = false)
                                    Text(" (бета)", color = Color.Gray, fontWeight = FontWeight.Light, fontSize = 20.sp)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            actionIconContentColor = textColor,
                            navigationIconContentColor = textColor,
                            titleContentColor = textColor
                        ),
                        modifier = Modifier
                            .drawBehind {
                                val blurHeight = 45.dp.toPx()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(topBarBg, topBarBg.copy(alpha = 0.5f)),
                                        startY = 0f,
                                        endY = size.height
                                    ),
                                    size = size
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(topBarBg.copy(alpha = 0.5f), Color.Transparent),
                                        startY = size.height,
                                        endY = size.height + blurHeight
                                    ),
                                    topLeft = Offset(0f, size.height),
                                    size = Size(size.width, blurHeight)
                                )
                            },
                        navigationIcon = {
                            if (localSelectionMode) {
                                IconButton(onClick = { updateSelectionMode(false); selectedPatternIds = emptySet() }) {
                                    Icon(Icons.Default.Close, null, tint = textColor)
                                }
                            } else if (onBack != null) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = textColor)
                                }
                            }
                        },
                        actions = {
                            if (localSelectionMode) {
                                val isAllSelected = filteredPatterns.isNotEmpty() && filteredPatterns.all { selectedPatternIds.contains(it.id) }
                                IconButton(onClick = {
                                    selectedPatternIds = if (isAllSelected) emptySet() else filteredPatterns.map { it.id }.toSet()
                                }) {
                                    Icon(if (isAllSelected) Icons.Default.Deselect else Icons.Default.SelectAll, null, tint = textColor)
                                }
                            } else {
                                IconButton(onClick = { updateSelectionMode(true) }) {
                                    Icon(Icons.Default.Checklist, null, tint = textColor)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .combinedClickable(
                                            onClick = {
                                                val nextMode = if (keyMap.glyphPatternsViewMode == EventsViewMode.STRIPES) EventsViewMode.RECTANGLES else EventsViewMode.STRIPES
                                                scope.launch { Config.setGlyphPatternsViewMode(ctx, nextMode) }
                                            },
                                            onLongClick = { showViewAndSortDialog = true }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (keyMap.glyphPatternsViewMode == EventsViewMode.STRIPES) Icons.Default.ViewStream else Icons.Default.GridView,
                                        contentDescription = null,
                                        tint = textColor
                                    )
                                }
                                IconButton(onClick = {
                                    GlyphController.toggleGlyph(ctx)
                                }) {
                                    Icon(
                                        Icons.Default.Lightbulb,
                                        contentDescription = null,
                                        tint = if (glyphActive) Color(0xFFFFD700) else textColor
                                    )
                                }
                                IconButton(onClick = onOpenSettings) {
                                    Icon(Icons.Default.Settings, null, tint = textColor)
                                }
                            }
                        }
                    )
                }
            },
            floatingActionButtonPosition = if (isLandscape && rotation == ViewSurface.ROTATION_270) FabPosition.Start else FabPosition.End,
            floatingActionButton = {
                if (!localSelectionMode) {
                    FloatingActionButton(
                        onClick = { 
                            onEditPattern(Macro(UUID.randomUUID().toString(), "✨", "", actions = emptyList(), isEnabled = true))
                        },
                        containerColor = if (useDark) Color.Gray else Color.DarkGray,
                        contentColor = Color.White,
                        modifier = Modifier.padding(
                            bottom = getScreenBottomPadding(onBack),
                            start = if (isLandscape && rotation == ViewSurface.ROTATION_270) 135.dp else 0.dp,
                            end = if (isLandscape && rotation == ViewSurface.ROTATION_90) 135.dp else 0.dp
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                }
            }
        ) { inner ->
            val topPadding = if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                inner.calculateTopPadding()
            } else {
                0.dp
            }
            
            val startPadding = if (isLandscape) {
                if (rotation == ViewSurface.ROTATION_270) 130.dp else 80.dp
            } else 0.dp
            
            val endPadding = if (isLandscape) {
                if (rotation == ViewSurface.ROTATION_90) 130.dp else 80.dp
            } else 0.dp
            
            if (sortedPatterns.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = topPadding, start = startPadding, end = endPadding), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.no_macros_msg), color = mutedColor, textAlign = TextAlign.Center)
                }
            } else {
                val isStripeMode = keyMap.glyphPatternsViewMode == EventsViewMode.STRIPES
                val numColumns = if (configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                    if (isStripeMode) 2 else 4
                } else {
                    if (isStripeMode) 1 else 2
                }
                
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyVerticalStaggeredGrid(
                        state = staggeredGridState,
                        columns = StaggeredGridCells.Fixed(numColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .dragSelect(
                                enabled = localSelectionMode,
                                staggeredGridState = staggeredGridState,
                                ids = filteredPatterns.map { it.id },
                                selected = selectedPatternIds,
                                onSelectionChange = { selectedPatternIds = it }
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp + startPadding,
                            end = 16.dp + endPadding,
                            top = topPadding + 16.dp,
                            bottom = inner.calculateBottomPadding() + 16.dp + (if (isLandscape) 0.dp else getScreenBottomPadding(onBack))
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            val restFilters = remember { listOf(GlyphFilter.SINGLE, GlyphFilter.LONG, GlyphFilter.DOUBLE, GlyphFilter.TRIPLE) }
                            val innerCardBg = if (useDark) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
                            val borderColor = if (useDark) Color.Gray.copy(alpha = 0.3f) else Color.LightGray
                            val cardBg = if (useDark) Color.Black else Color.White
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(start = 75.dp, end = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(restFilters, key = { it.name }) { filter ->
                                        val isSelected = selectedFilters.contains(filter)
                                        Surface(
                                            onClick = {
                                                selectedFilters = if (selectedFilters.contains(filter)) {
                                                    selectedFilters - filter
                                                } else {
                                                    selectedFilters + filter
                                                }
                                            },
                                            shape = RoundedCornerShape(20.dp),
                                            color = if (isSelected) textColor else innerCardBg,
                                            border = if (!isSelected) BorderStroke(1.dp, borderColor) else null,
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = stringResource(filter.labelRes),
                                                    color = if (isSelected) cardBg else textColor,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                0.0f to topBarBg,
                                                0.7f to topBarBg,
                                                1.0f to topBarBg.copy(alpha = 0f)
                                            )
                                        )
                                        .padding(end = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    val isSelected = selectedFilters.isEmpty()
                                    val showCross = selectedFilters.isNotEmpty()

                                    Surface(
                                        onClick = { selectedFilters = emptySet() },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (isSelected) textColor else innerCardBg,
                                        border = if (!isSelected) BorderStroke(1.dp, borderColor) else null,
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (showCross) {
                                                Icon(Icons.Default.Close, contentDescription = null, tint = mutedColor, modifier = Modifier.size(16.dp))
                                            } else {
                                                Text(
                                                    text = stringResource(GlyphFilter.ALL.labelRes),
                                                    color = if (isSelected) cardBg else textColor,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(filteredPatterns, key = { _, pattern -> pattern.id }) { index, pattern ->
                            val isSelected = selectedPatternIds.contains(pattern.id)
                            val onSelectToggle = {
                                selectedPatternIds = if (isSelected) selectedPatternIds - pattern.id else selectedPatternIds + pattern.id
                            }
                                if (isStripeMode) {
                                    StripeMacroItem(
                                        keyMap = keyMap,
                                        macro = pattern,
                                        isSelectionMode = localSelectionMode,
                                        isSelected = isSelected,
                                        onSelectToggle = onSelectToggle,
                                        onToggle = { enabled ->
                                            scope.launch {
                                                val updated = pattern.copy(isEnabled = enabled)
                                                Config.updateGlyphPattern(ctx, updated)
                                            }
                                        },
                                        onEdit = { onEditPattern(pattern) },
                                        onDuplicate = {
                                            val newPattern = pattern.copy(id = UUID.randomUUID().toString(), title = "${pattern.title} (копия)", createdAt = System.currentTimeMillis())
                                            scope.launch { Config.updateGlyphPattern(ctx, newPattern) }
                                        },
                                        onDelete = {
                                            scope.launch { Config.deleteGlyphPattern(ctx, pattern.id) }
                                        }
                                    )
                                } else {
                                    RectangleMacroItem(
                                        keyMap = keyMap,
                                        macro = pattern,
                                        isSelectionMode = localSelectionMode,
                                        isSelected = isSelected,
                                        onSelectToggle = onSelectToggle,
                                        onToggle = { enabled ->
                                            scope.launch {
                                                val updated = pattern.copy(isEnabled = enabled)
                                                Config.updateGlyphPattern(ctx, updated)
                                            }
                                        },
                                        onEdit = { onEditPattern(pattern) },
                                        onDuplicate = {
                                            val newPattern = pattern.copy(id = UUID.randomUUID().toString(), title = "${pattern.title} (копия)", createdAt = System.currentTimeMillis())
                                            scope.launch { Config.updateGlyphPattern(ctx, newPattern) }
                                        },
                                        onDelete = {
                                            scope.launch { Config.deleteGlyphPattern(ctx, pattern.id) }
                                        },
                                        onPlay = {
                                            GlyphController.playGlyphPattern(pattern, ctx)
                                        }
                                    )
                                }
                        }
                    }
                }
            }
        }

        if (localSelectionMode) {
            val panelModifier = when {
                isLandscape && rotation == ViewSurface.ROTATION_90 -> Modifier.align(Alignment.CenterEnd)
                isLandscape && rotation == ViewSurface.ROTATION_270 -> Modifier.align(Alignment.CenterStart)
                else -> Modifier.align(Alignment.BottomCenter)
            }
            MacroSelectionBottomPanel(
                selectedCount = selectedPatternIds.size,
                isLandscape = isLandscape,
                rotation = rotation,
                onEnable = {
                    val ids = selectedPatternIds
                    scope.launch {
                        ids.forEach { id ->
                            keyMap.glyphPatterns.find { it.id == id }?.let { p ->
                                Config.updateGlyphPattern(ctx, p.copy(isEnabled = true))
                            }
                        }
                    }
                    updateSelectionMode(false)
                    selectedPatternIds = emptySet()
                },
                onDisable = {
                    val ids = selectedPatternIds
                    scope.launch {
                        ids.forEach { id ->
                            keyMap.glyphPatterns.find { it.id == id }?.let { p ->
                                Config.updateGlyphPattern(ctx, p.copy(isEnabled = false))
                            }
                        }
                    }
                    updateSelectionMode(false)
                    selectedPatternIds = emptySet()
                },
                onDuplicate = {
                    val idsToDup = selectedPatternIds
                    scope.launch {
                        idsToDup.forEach { id ->
                            keyMap.glyphPatterns.find { it.id == id }?.let { p ->
                                val newPattern = p.copy(id = UUID.randomUUID().toString(), title = "${p.title} (копия)", createdAt = System.currentTimeMillis())
                                Config.updateGlyphPattern(ctx, newPattern)
                            }
                        }
                    }
                    updateSelectionMode(false)
                    selectedPatternIds = emptySet()
                },
                onDelete = {
                    showBatchDeleteConfirm = true
                },
                modifier = panelModifier
            )
        }

        if (showBatchDeleteConfirm) {
            ConfirmDeleteDialog(
                title = stringResource(R.string.delete_selected_q, selectedPatternIds.size),
                onConfirm = { dontAskAgain ->
                    if (dontAskAgain) {
                        scope.launch { Config.setConfirmDeletion(ctx, false) }
                    }
                    val idsToDelete = selectedPatternIds
                    scope.launch {
                        idsToDelete.forEach { id -> Config.deleteGlyphPattern(ctx, id) }
                    }
                    showBatchDeleteConfirm = false
                    updateSelectionMode(false)
                    selectedPatternIds = emptySet()
                },
                onDismiss = { showBatchDeleteConfirm = false }
            )
        }

        if (showViewAndSortDialog) {
            ViewAndSortDialog(
                viewMode = keyMap.glyphPatternsViewMode,
                onViewModeChange = { scope.launch { Config.setGlyphPatternsViewMode(ctx, it) } },
                sortOption = keyMap.glyphPatternsSortOption,
                onSortOptionChange = { scope.launch { Config.setGlyphPatternsSortOption(ctx, it) } },
                sortAscending = keyMap.glyphPatternsSortAscending,
                onSortAscendingToggle = { scope.launch { Config.setGlyphPatternsSortAscending(ctx, !keyMap.glyphPatternsSortAscending) } },
                showRankingOption = false,
                onDismiss = { showViewAndSortDialog = false }
            )
        }
    }
}
