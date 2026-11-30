package com.HojuNK.essent_all.ui.screens

import com.HojuNK.essent_all.util.*

import android.content.Context
import android.view.Surface as ViewSurface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import com.HojuNK.essent_all.util.*
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import com.HojuNK.essent_all.ui.components.calculateRadialHover
import com.HojuNK.essent_all.util.getDistance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import com.HojuNK.essent_all.model.LocalRadialMenu
import com.HojuNK.essent_all.model.LocalRadialMenuState
import com.HojuNK.essent_all.model.RadialAction
import com.HojuNK.essent_all.model.RadialMenuState
import com.HojuNK.essent_all.util.nothingBlur
import com.HojuNK.essent_all.AppInfo
import com.HojuNK.essent_all.ClipboardHistoryManager
import com.HojuNK.essent_all.util.getScreenBottomPadding
import com.HojuNK.essent_all.ClipboardItem
import com.HojuNK.essent_all.Config
import com.HojuNK.essent_all.EventsViewMode
import com.HojuNK.essent_all.ListSortOption
import com.HojuNK.essent_all.KeyMap
import com.HojuNK.essent_all.R
import com.HojuNK.essent_all.ui.components.ClipboardCard
import com.HojuNK.essent_all.ui.components.extractCardImageInfo
import com.HojuNK.essent_all.ui.components.TypewriterTitle
import com.HojuNK.essent_all.ui.components.ViewAndSortDialog
import com.HojuNK.essent_all.ui.components.NoteFilter
import com.HojuNK.essent_all.ui.components.hasLink
import com.HojuNK.essent_all.ui.components.hasFormatting
import com.HojuNK.essent_all.ui.components.stripHtmlAndStructures
import com.HojuNK.essent_all.ui.editor.NotesEditor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
val noteOppositePairs = listOf(
    Pair(NoteFilter.PINNED, NoteFilter.UNPINNED),
    Pair(NoteFilter.FAVORITES, NoteFilter.NOT_FAVORITES),
    Pair(NoteFilter.WITH_PHOTO, NoteFilter.WITHOUT_PHOTO),
    Pair(NoteFilter.SHORT, NoteFilter.LONG)
)

sealed class NoteFilterItem {
    data class Single(val filter: NoteFilter) : NoteFilterItem()
    data class PairItem(val first: NoteFilter, val second: NoteFilter) : NoteFilterItem()
}

val noteFilterItems = listOf(
    NoteFilterItem.Single(NoteFilter.ALL),
    NoteFilterItem.Single(NoteFilter.CLIPBOARD),
    NoteFilterItem.Single(NoteFilter.NOTES),
    NoteFilterItem.PairItem(NoteFilter.PINNED, NoteFilter.UNPINNED),
    NoteFilterItem.PairItem(NoteFilter.FAVORITES, NoteFilter.NOT_FAVORITES),
    NoteFilterItem.PairItem(NoteFilter.WITH_PHOTO, NoteFilter.WITHOUT_PHOTO),
    NoteFilterItem.PairItem(NoteFilter.SHORT, NoteFilter.LONG),
    NoteFilterItem.Single(NoteFilter.LINKS),
    NoteFilterItem.Single(NoteFilter.FORMATTED),
    NoteFilterItem.Single(NoteFilter.PLAIN_TEXT)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    keyMap: KeyMap,
    apps: List<AppInfo>?,
    onOpenSettings: () -> Unit,
    onShowAccessibilityError: () -> Unit,
    onBack: (() -> Unit)? = null,
    onEditorToggle: ((Boolean) -> Unit)? = null,
    isSelectionMode: Boolean = false,
    onSelectionModeChange: (Boolean) -> Unit = {},
    onSelectedCountChanged: (Int) -> Unit = {},
    onSelectAllActionChanged: (() -> Unit) -> Unit = {},
    isSearchActive: Boolean = false,
    onSearchActiveChange: (Boolean) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val rotation = context.display?.rotation ?: ViewSurface.ROTATION_0
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val scope = rememberCoroutineScope()

    var selectedDetailItem by remember { mutableStateOf<ClipboardItem?>(null) }
    var isCreatingNewItem by remember { mutableStateOf(false) }

    var history by remember {
        mutableStateOf(
            try {
                ClipboardHistoryManager.getHistory(context)
            } catch (e: Exception) {
                emptyList()
            }
        )
    }

    LaunchedEffect(Unit) {
        try {
            ClipboardHistoryManager.syncSystemClipboard(context)
            history = ClipboardHistoryManager.getHistory(context)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        ClipboardHistoryManager.historyUpdatedFlow.collect {
            history = ClipboardHistoryManager.getHistory(context)
            if (selectedDetailItem != null) {
                val targetId = selectedDetailItem!!.id
                selectedDetailItem = history.find { it.id == targetId } ?: selectedDetailItem
            }
        }
    }

    val radialMenuState = LocalRadialMenuState.current
    val showRadialMenu = LocalRadialMenu.current

    val viewConfig = LocalViewConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    var selectedFilters by remember { mutableStateOf(setOf<NoteFilter>()) }
    var searchQuery by remember { mutableStateOf("") }
    var showViewAndSortDialog by remember { mutableStateOf(false) }

    var selectedItemIds by remember { mutableStateOf(setOf<String>()) }
    var expandedMenuId by remember { mutableStateOf<String?>(null) }

    val staggeredGridState = rememberLazyStaggeredGridState()

    var localSelectionMode by remember { mutableStateOf(isSelectionMode) }
    LaunchedEffect(isSelectionMode) {
        localSelectionMode = isSelectionMode
    }
    val updateSelectionMode: (Boolean) -> Unit = { active ->
        localSelectionMode = active
        onSelectionModeChange(active)
    }

    LaunchedEffect(localSelectionMode) {
        if (!localSelectionMode) {
            selectedItemIds = emptySet()
        }
    }

    LaunchedEffect(selectedItemIds.size) {
        onSelectedCountChanged(selectedItemIds.size)
    }

    val yellowColor = Color(0xFFD700)
    val grayBorder = Color(0xFF333333)

    val displayItems = remember(history, keyMap.notesSortOption, keyMap.notesSortAscending) {
        val comparator: Comparator<ClipboardItem> = when (keyMap.notesSortOption) {
            ListSortOption.CREATION_DATE -> compareBy { it.timestamp }
            ListSortOption.ALPHABETICAL -> compareBy { stripHtmlAndStructures(it.content).lowercase() }
            ListSortOption.RANKING -> compareBy { it.timestamp }
        }
        val finalComp = if (keyMap.notesSortAscending) comparator else comparator.reversed()
        history.sortedWith(finalComp)
    }

    val filteredItems = remember(displayItems, selectedFilters, searchQuery) {
        var items = displayItems

        if (selectedFilters.isNotEmpty()) {
            val additiveFilters = selectedFilters.filter { filter ->
                noteOppositePairs.none { it.first == filter || it.second == filter } && filter != NoteFilter.ALL
            }
            val activeOppositePairs = noteOppositePairs.filter { pair ->
                selectedFilters.contains(pair.first) || selectedFilters.contains(pair.second)
            }

            items = items.filter { item ->
                val matchesAdditive = additiveFilters.isEmpty() || additiveFilters.any { filter ->
                    when (filter) {
                        NoteFilter.CLIPBOARD -> !item.isNote
                        NoteFilter.NOTES -> item.isNote
                        NoteFilter.LINKS -> hasLink(item.content)
                        NoteFilter.FORMATTED -> hasFormatting(item.content)
                        NoteFilter.PLAIN_TEXT -> !hasFormatting(item.content)
                        else -> false
                    }
                }

                val matchesOpposite = activeOppositePairs.all { pair ->
                    val (a, b) = pair
                    if (selectedFilters.contains(a)) {
                        when (a) {
                            NoteFilter.PINNED -> item.isFixed
                            NoteFilter.FAVORITES -> item.isPinned
                            NoteFilter.WITH_PHOTO -> extractCardImageInfo(item).isImage
                            NoteFilter.SHORT -> stripHtmlAndStructures(item.content).lines().filter { l -> l.isNotBlank() }.size <= 5
                            else -> true
                        }
                    } else if (selectedFilters.contains(b)) {
                        when (b) {
                            NoteFilter.UNPINNED -> !item.isFixed
                            NoteFilter.NOT_FAVORITES -> !item.isPinned
                            NoteFilter.WITHOUT_PHOTO -> !extractCardImageInfo(item).isImage
                            NoteFilter.LONG -> stripHtmlAndStructures(item.content).lines().filter { l -> l.isNotBlank() }.size > 5
                            else -> true
                        }
                    } else {
                        true
                    }
                }

                if (additiveFilters.isNotEmpty()) {
                    matchesAdditive && matchesOpposite
                } else {
                    matchesOpposite
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            items = items.filter {
                it.content.contains(searchQuery, ignoreCase = true) ||
                extractCardImageInfo(it).title.contains(searchQuery, ignoreCase = true)
            }
        }

        items
    }

    val pinnedNotes = remember(filteredItems) {
        filteredItems.filter { it.isFixed }
    }

    val handleSelectAll = {
        val isAllSelected = filteredItems.isNotEmpty() && filteredItems.all { selectedItemIds.contains(it.id) }
        selectedItemIds = if (isAllSelected) emptySet() else filteredItems.map { it.id }.toSet()
    }

    LaunchedEffect(filteredItems, selectedItemIds) {
        onSelectAllActionChanged(handleSelectAll)
    }

    val editorPredictiveAnim = remember { Animatable(0f) }
    val editorFlyDownAnim = remember { Animatable(0f) }

    val isEditorActive = isCreatingNewItem || selectedDetailItem != null

    PredictiveBackHandler(enabled = isEditorActive) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                editorPredictiveAnim.snapTo(backEvent.progress)
            }
            editorFlyDownAnim.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            selectedDetailItem = null
            isCreatingNewItem = false
        } catch (_: CancellationException) {
            editorPredictiveAnim.animateTo(0f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        } finally {
            editorPredictiveAnim.snapTo(0f)
            editorFlyDownAnim.snapTo(0f)
        }
    }

    LaunchedEffect(isEditorActive) {
        onEditorToggle?.invoke(isEditorActive)
    }

    DisposableEffect(Unit) {
        onDispose {
            onEditorToggle?.invoke(false)
        }
    }

    BackHandler(enabled = localSelectionMode) {
        updateSelectionMode(false)
        selectedItemIds = emptySet()
    }

    BackHandler(enabled = isSearchActive && !localSelectionMode) {
        onSearchActiveChange(false)
        searchQuery = ""
    }

    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val topBarBg = if (useDark) Color.Black else Color.White
    val textColor = if (useDark) Color.White else Color.Black
    val mutedColor = if (useDark) Color.Gray else Color.DarkGray
    val cardBg = if (useDark) Color(0xFF2B2B2B) else Color(0xFFE5E5E5)
    val innerCardBg = if (useDark) Color(0xFF1A1A1A) else Color(0xFFF2F2F2)
    val borderColor = if (useDark) Color.Gray.copy(alpha = 0.3f) else Color.LightGray

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val filtersRowContent: @Composable () -> Unit = {
        val restItems = remember { noteFilterItems.filter { it !is NoteFilterItem.Single || it.filter != NoteFilter.ALL } }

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
                items(restItems, key = { 
                    when(it) {
                        is NoteFilterItem.Single -> it.filter.name
                        is NoteFilterItem.PairItem -> "${it.first.name}_${it.second.name}"
                    }
                }) { item ->
                    val toggleFilter: (NoteFilter) -> Unit = { filter ->
                        val oppositePair = noteOppositePairs.find { it.first == filter || it.second == filter }
                        if (oppositePair != null) {
                            val (a, b) = oppositePair
                            selectedFilters = if (selectedFilters.contains(filter)) {
                                selectedFilters - filter
                            } else {
                                selectedFilters - a - b + filter
                            }
                        } else {
                            selectedFilters = if (selectedFilters.contains(filter)) {
                                selectedFilters - filter
                            } else {
                                selectedFilters + filter
                            }
                        }
                    }

                    when (item) {
                        is NoteFilterItem.Single -> {
                            val filter = item.filter
                            val isSelected = selectedFilters.contains(filter)

                            Surface(
                                onClick = { toggleFilter(filter) },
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
                                        text = filter.title,
                                        color = if (isSelected) cardBg else textColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        is NoteFilterItem.PairItem -> {
                            val (a, b) = item
                            val isASelected = selectedFilters.contains(a)
                            val isBSelected = selectedFilters.contains(b)

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = innerCardBg,
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxHeight(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .clickable { toggleFilter(a) }
                                            .background(if (isASelected) textColor else Color.Transparent)
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = a.title,
                                            color = if (isASelected) cardBg else textColor,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isASelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight(0.6f)
                                            .background(borderColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .clickable { toggleFilter(b) }
                                            .background(if (isBSelected) textColor else Color.Transparent)
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = b.title,
                                            color = if (isBSelected) cardBg else textColor,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isBSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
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
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Reset filters",
                                tint = mutedColor,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = NoteFilter.ALL.title,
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

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = topBarBg,
            topBar = {
            if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                TopAppBar(
                    title = {
                        if (localSelectionMode) {
                            Text(stringResource(R.string.selected_count, selectedItemIds.size), color = textColor, fontWeight = FontWeight.Bold)
                        } else {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                AnimatedVisibility(
                                    visible = !isSearchActive,
                                    enter = fadeIn(animationSpec = tween(150)),
                                    exit = fadeOut(animationSpec = tween(150))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TypewriterTitle(targetText = "Заметки", animate = false)
                                        Text(" (бета)", color = Color.Gray, fontWeight = FontWeight.Light, fontSize = 20.sp)
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isSearchActive,
                                    enter = EnterTransition.None,
                                    exit = slideOutHorizontally(
                                        targetOffsetX = { -it },
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                    ) + fadeOut()
                                ) {
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .focusRequester(focusRequester),
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                                        cursorBrush = SolidColor(yellowColor),
                                        decorationBox = { innerTextField ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(innerCardBg, RoundedCornerShape(22.dp))
                                                    .border(1.dp, grayBorder, RoundedCornerShape(22.dp))
                                                    .padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (searchQuery.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.notes_search_hint),
                                                        color = mutedColor,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    },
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
                            IconButton(onClick = { updateSelectionMode(false); selectedItemIds = emptySet() }) {
                                Icon(Icons.Default.Close, null, tint = textColor)
                            }
                        } else if (isSearchActive) {
                            IconButton(onClick = { onSearchActiveChange(false); searchQuery = "" }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                            }
                        } else if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                            }
                        }
                    },
                    actions = {
                        if (localSelectionMode) {
                            val isAllSelected = filteredItems.isNotEmpty() && filteredItems.all { selectedItemIds.contains(it.id) }
                            IconButton(onClick = {
                                selectedItemIds = if (isAllSelected) emptySet() else filteredItems.map { it.id }.toSet()
                            }) {
                                Icon(if (isAllSelected) Icons.Default.Deselect else Icons.Default.SelectAll, null, tint = textColor)
                            }
                        } else {
                            if (!isSearchActive) {
                                IconButton(onClick = { updateSelectionMode(true) }) {
                                    Icon(Icons.Default.Checklist, null, tint = textColor)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .combinedClickable(
                                            onClick = {
                                                val nextMode = if (keyMap.notesViewMode == EventsViewMode.STRIPES) EventsViewMode.RECTANGLES else EventsViewMode.STRIPES
                                                scope.launch { Config.setNotesViewMode(context, nextMode) }
                                            },
                                            onLongClick = {
                                                showViewAndSortDialog = true
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (keyMap.notesViewMode == EventsViewMode.STRIPES) Icons.Default.ViewStream else Icons.Default.GridView,
                                        contentDescription = "View Mode",
                                        tint = textColor
                                    )
                                }
                                IconButton(onClick = { onSearchActiveChange(true) }) {
                                    Icon(Icons.Default.Search, contentDescription = "Search", tint = textColor)
                                }
                                IconButton(onClick = onOpenSettings) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = textColor)
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        actionIconContentColor = textColor,
                        navigationIconContentColor = textColor,
                        titleContentColor = textColor
                    )
                )
            }
        },
        floatingActionButtonPosition = if (isLandscape && rotation == ViewSurface.ROTATION_270) FabPosition.Start else FabPosition.End,
        floatingActionButton = {
            if (!localSelectionMode && !isSearchActive) {
                FloatingActionButton(
                    onClick = {
                        isCreatingNewItem = true
                    },
                    containerColor = if (useDark) Color.Gray else Color.DarkGray,
                    contentColor = Color.White,
                    modifier = Modifier
                        .padding(
                            bottom = getScreenBottomPadding(onBack),
                            start = if (isLandscape && rotation == ViewSurface.ROTATION_270) 135.dp else 0.dp,
                            end = if (isLandscape && rotation == ViewSurface.ROTATION_90) 135.dp else 0.dp
                        )
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_event))
                }
            }
        }
    ) { paddingValues ->
        val topPadding = if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
            paddingValues.calculateTopPadding()
        } else {
            0.dp
        }

        val startPadding = if (isLandscape) {
            if (rotation == ViewSurface.ROTATION_270) 130.dp else 80.dp
        } else 0.dp

        val endPadding = if (isLandscape) {
            if (rotation == ViewSurface.ROTATION_90) 130.dp else 80.dp
        } else 0.dp

        val bottomPadding = paddingValues.calculateBottomPadding()

        val copyLabel = stringResource(R.string.menu_copy)
        val deleteLabel = stringResource(R.string.menu_delete)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .nothingBlur(enabled = radialMenuState != null)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = isSearchActive && isLandscape,
                    enter = EnterTransition.None,
                    exit = slideOutHorizontally(
                        targetOffsetX = { -it },
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                    ) + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp + startPadding, vertical = 8.dp)
                            .height(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .focusRequester(focusRequester),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            cursorBrush = SolidColor(yellowColor),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF252525), RoundedCornerShape(22.dp))
                                        .border(1.dp, Color(0xFF444444), RoundedCornerShape(22.dp))
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.notes_search_hint),
                                            color = Color.Gray,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            innerTextField()
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { searchQuery = "" },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Close, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                if (keyMap.notesViewMode == EventsViewMode.STRIPES) {
                    LazyVerticalStaggeredGrid(
                        state = staggeredGridState,
                        columns = StaggeredGridCells.Fixed(if (isLandscape) 2 else 1),
                        modifier = Modifier
                            .fillMaxSize()
                            .dragSelect(
                                enabled = localSelectionMode,
                                staggeredGridState = staggeredGridState,
                                ids = filteredItems.map { it.id },
                                selected = selectedItemIds,
                                onSelectionChange = { selectedItemIds = it }
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp,
                        contentPadding = PaddingValues(
                            top = topPadding + 8.dp,
                            bottom = bottomPadding + 16.dp + (if (isLandscape) 0.dp else getScreenBottomPadding(onBack)),
                            start = 16.dp + startPadding,
                            end = 16.dp + endPadding
                        )
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "filters_row") {
                            filtersRowContent()
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        if (filteredItems.isEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "empty_state") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.clipboard_empty),
                                        color = Color.Gray,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        } else {
                            if (pinnedNotes.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine, key = "pinned_header") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PushPin,
                                            contentDescription = "Pinned",
                                            tint = yellowColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Закрепленное",
                                            color = textColor,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                itemsIndexed(pinnedNotes, key = { _, item -> "pinned_${item.id}" }) { _, item ->
                                    NoteItemCard(
                                        item = item,
                                        isPinnedSection = true,
                                        isCardLayout = false,
                                        maxLines = 5,
                                        selectedFilters = selectedFilters,
                                        localSelectionMode = localSelectionMode,
                                        isSelected = selectedItemIds.contains(item.id),
                                        onSelectToggle = {
                                            selectedItemIds = if (selectedItemIds.contains(item.id)) selectedItemIds - item.id else selectedItemIds + item.id
                                        },
                                        copyLabel = copyLabel,
                                        deleteLabel = deleteLabel,
                                        textColor = textColor,
                                        yellowColor = yellowColor,
                                        context = context,
                                        density = density,
                                        screenWidthPx = screenWidthPx,
                                        screenHeightPx = screenHeightPx,
                                        viewConfig = viewConfig,
                                        scope = scope,
                                        radialMenuState = radialMenuState,
                                        showRadialMenu = showRadialMenu,
                                        onDetailSelect = { selectedDetailItem = it },
                                        onHistoryUpdated = { history = ClipboardHistoryManager.getHistory(context) }
                                    )
                                }

                                item(span = StaggeredGridItemSpan.FullLine, key = "pinned_divider") {
                                    HorizontalDivider(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        color = Color.Gray.copy(alpha = 0.35f),
                                        thickness = 1.dp
                                    )
                                }
                            }

                            itemsIndexed(filteredItems, key = { _, item -> item.id }) { _, item ->
                                NoteItemCard(
                                    item = item,
                                    isPinnedSection = false,
                                    isCardLayout = false,
                                    maxLines = 5,
                                    selectedFilters = selectedFilters,
                                    localSelectionMode = localSelectionMode,
                                    isSelected = selectedItemIds.contains(item.id),
                                    onSelectToggle = {
                                        selectedItemIds = if (selectedItemIds.contains(item.id)) selectedItemIds - item.id else selectedItemIds + item.id
                                    },
                                    copyLabel = copyLabel,
                                    deleteLabel = deleteLabel,
                                    textColor = textColor,
                                    yellowColor = yellowColor,
                                    context = context,
                                    density = density,
                                    screenWidthPx = screenWidthPx,
                                    screenHeightPx = screenHeightPx,
                                    viewConfig = viewConfig,
                                    scope = scope,
                                    radialMenuState = radialMenuState,
                                    showRadialMenu = showRadialMenu,
                                    onDetailSelect = { selectedDetailItem = it },
                                    onHistoryUpdated = { history = ClipboardHistoryManager.getHistory(context) }
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        state = staggeredGridState,
                        columns = StaggeredGridCells.Fixed(if (isLandscape) 4 else 2),
                        modifier = Modifier
                            .fillMaxSize()
                            .dragSelect(
                                enabled = localSelectionMode,
                                staggeredGridState = staggeredGridState,
                                ids = filteredItems.map { it.id },
                                selected = selectedItemIds,
                                onSelectionChange = { selectedItemIds = it }
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp,
                        contentPadding = PaddingValues(
                            top = topPadding + 8.dp,
                            bottom = bottomPadding + 16.dp + (if (isLandscape) 0.dp else getScreenBottomPadding(onBack)),
                            start = 16.dp + startPadding,
                            end = 16.dp + endPadding
                        )
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine, key = "filters_row_grid") {
                            filtersRowContent()
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        if (filteredItems.isEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "empty_state_grid") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.clipboard_empty),
                                        color = Color.Gray,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        } else {
                            if (pinnedNotes.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine, key = "pinned_header_grid") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PushPin,
                                            contentDescription = "Pinned",
                                            tint = yellowColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Закрепленное",
                                            color = textColor,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                itemsIndexed(pinnedNotes, key = { _, item -> "pinned_${item.id}" }) { _, item ->
                                    NoteItemCard(
                                        item = item,
                                        isPinnedSection = true,
                                        isCardLayout = true,
                                        maxLines = 7,
                                        selectedFilters = selectedFilters,
                                        localSelectionMode = localSelectionMode,
                                        isSelected = selectedItemIds.contains(item.id),
                                        onSelectToggle = {
                                            selectedItemIds = if (selectedItemIds.contains(item.id)) selectedItemIds - item.id else selectedItemIds + item.id
                                        },
                                        copyLabel = copyLabel,
                                        deleteLabel = deleteLabel,
                                        textColor = textColor,
                                        yellowColor = yellowColor,
                                        context = context,
                                        density = density,
                                        screenWidthPx = screenWidthPx,
                                        screenHeightPx = screenHeightPx,
                                        viewConfig = viewConfig,
                                        scope = scope,
                                        radialMenuState = radialMenuState,
                                        showRadialMenu = showRadialMenu,
                                        onDetailSelect = { selectedDetailItem = it },
                                        onHistoryUpdated = { history = ClipboardHistoryManager.getHistory(context) }
                                    )
                                }

                                item(span = StaggeredGridItemSpan.FullLine, key = "pinned_divider_grid") {
                                    HorizontalDivider(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        color = Color.Gray.copy(alpha = 0.35f),
                                        thickness = 1.dp
                                    )
                                }
                            }

                            itemsIndexed(filteredItems, key = { _, item -> item.id }) { _, item ->
                                NoteItemCard(
                                    item = item,
                                    isPinnedSection = false,
                                    isCardLayout = true,
                                    maxLines = 7,
                                    selectedFilters = selectedFilters,
                                    localSelectionMode = localSelectionMode,
                                    isSelected = selectedItemIds.contains(item.id),
                                    onSelectToggle = {
                                        selectedItemIds = if (selectedItemIds.contains(item.id)) selectedItemIds - item.id else selectedItemIds + item.id
                                    },
                                    copyLabel = copyLabel,
                                    deleteLabel = deleteLabel,
                                    textColor = textColor,
                                    yellowColor = yellowColor,
                                    context = context,
                                    density = density,
                                    screenWidthPx = screenWidthPx,
                                    screenHeightPx = screenHeightPx,
                                    viewConfig = viewConfig,
                                    scope = scope,
                                    radialMenuState = radialMenuState,
                                    showRadialMenu = showRadialMenu,
                                    onDetailSelect = { selectedDetailItem = it },
                                    onHistoryUpdated = { history = ClipboardHistoryManager.getHistory(context) }
                                )
                            }
                        }
                    }
                }
            }

            // Нижняя панель массового выбора (Batch operations)
            if (localSelectionMode) {
                NotesSelectionBottomPanel(
                    selectedCount = selectedItemIds.size,
                    onPinToggle = {
                        selectedItemIds.forEach { id ->
                            ClipboardHistoryManager.togglePin(context, id)
                        }
                        history = ClipboardHistoryManager.getHistory(context)
                        updateSelectionMode(false)
                        selectedItemIds = emptySet()
                    },
                    onFixToggle = {
                        selectedItemIds.forEach { id ->
                            ClipboardHistoryManager.toggleFixed(context, id)
                        }
                        history = ClipboardHistoryManager.getHistory(context)
                        updateSelectionMode(false)
                        selectedItemIds = emptySet()
                    },
                    onDelete = {
                        selectedItemIds.forEach { id ->
                            ClipboardHistoryManager.removeItem(context, id)
                        }
                        history = ClipboardHistoryManager.getHistory(context)
                        updateSelectionMode(false)
                        selectedItemIds = emptySet()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bottomPadding + 24.dp)
                )
            }
        }
    }

        if (isCreatingNewItem || selectedDetailItem != null) {
            val editorDragProg = editorPredictiveAnim.value
            val editorFlyProg = editorFlyDownAnim.value

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - editorDragProg * 1.20f
                        scaleX = scale
                        scaleY = scale
                        translationY = editorFlyProg * size.height
                        alpha = 1f
                        clip = editorDragProg > 0.001f || editorFlyProg > 0.001f
                        shape = RoundedCornerShape(28.dp)
                    },
                color = MaterialTheme.colorScheme.background
            ) {
                NotesEditor(
                    noteItem = selectedDetailItem,
                    isCreatingNew = isCreatingNewItem,
                    onBack = {
                        history = ClipboardHistoryManager.getHistory(context)
                        selectedDetailItem = null
                        isCreatingNewItem = false
                    },
                    onNoteSaved = {
                        history = ClipboardHistoryManager.getHistory(context)
                        if (selectedDetailItem != null) {
                            val targetId = selectedDetailItem!!.id
                            selectedDetailItem = history.find { it.id == targetId } ?: history.firstOrNull()
                        }
                    },
                    onNoteSavedWithId = { newId ->
                        history = ClipboardHistoryManager.getHistory(context)
                        val createdItem = history.find { it.id == newId }
                        selectedDetailItem = createdItem
                        isCreatingNewItem = false
                    }
                )
            }
        }
    }

    if (showViewAndSortDialog) {
        ViewAndSortDialog(
            viewMode = keyMap.notesViewMode,
            onViewModeChange = { mode -> scope.launch { Config.setNotesViewMode(context, mode) } },
            sortOption = keyMap.notesSortOption,
            onSortOptionChange = { option -> scope.launch { Config.setNotesSortOption(context, option) } },
            sortAscending = keyMap.notesSortAscending,
            onSortAscendingToggle = { scope.launch { Config.setNotesSortAscending(context, !keyMap.notesSortAscending) } },
            showRankingOption = false,
            onDismiss = { showViewAndSortDialog = false }
        )
    }
}

@Composable
fun NotesSelectionBottomPanel(
    selectedCount: Int,
    onPinToggle: () -> Unit,
    onFixToggle: () -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val innerCardBg = if (useDark) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
    val borderColor = if (useDark) Color.Gray.copy(alpha = 0.3f) else Color.LightGray

    Surface(
        color = innerCardBg,
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .width(280.dp)
            .height(64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onPinToggle) {
                Icon(Icons.Default.Star, contentDescription = "Favorite", tint = Color.White)
            }
            IconButton(onClick = onFixToggle) {
                Icon(Icons.Default.PushPin, contentDescription = "Pin to top", tint = Color.White)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5555))
            }
        }
    }
}

@Composable
private fun NoteItemCard(
    item: ClipboardItem,
    isPinnedSection: Boolean = false,
    isCardLayout: Boolean = false,
    maxLines: Int = 5,
    selectedFilters: Set<NoteFilter>,
    localSelectionMode: Boolean,
    isSelected: Boolean,
    onSelectToggle: () -> Unit,
    copyLabel: String,
    deleteLabel: String,
    textColor: Color,
    yellowColor: Color,
    context: Context,
    density: androidx.compose.ui.unit.Density,
    screenWidthPx: Float,
    screenHeightPx: Float,
    viewConfig: androidx.compose.ui.platform.ViewConfiguration,
    scope: kotlinx.coroutines.CoroutineScope,
    radialMenuState: RadialMenuState?,
    showRadialMenu: (RadialMenuState?) -> Unit,
    onDetailSelect: (ClipboardItem) -> Unit,
    onHistoryUpdated: () -> Unit
) {
    val renderId = if (isPinnedSection) "pinned_${item.id}" else item.id
    val isActive = radialMenuState != null && radialMenuState.sourceId == renderId
    var itemOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var itemSize by remember { mutableStateOf(IntSize.Zero) }

    val currentItem by rememberUpdatedState(item)
    val currentOnDetailSelect by rememberUpdatedState(onDetailSelect)
    val currentSelectedFilters by rememberUpdatedState(selectedFilters)
    val currentCopyLabel by rememberUpdatedState(copyLabel)
    val currentDeleteLabel by rememberUpdatedState(deleteLabel)
    val currentIsCardLayout by rememberUpdatedState(isCardLayout)
    val currentMaxLines by rememberUpdatedState(maxLines)
    val currentOnHistoryUpdated by rememberUpdatedState(onHistoryUpdated)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                itemOffsetInRoot = coords.positionInRoot()
                itemSize = coords.size
            }
            .graphicsLayer {
                alpha = if (isActive) 0f else 1f
            }
            .then(
                if (localSelectionMode) {
                    Modifier.clickable { onSelectToggle() }
                } else {
                    Modifier.pointerInput(renderId, item, selectedFilters, copyLabel, deleteLabel, isCardLayout, maxLines, onHistoryUpdated) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val menuCenter = down.position + itemOffsetInRoot
                            val actions = listOf(
                                RadialAction(
                                    icon = Icons.Default.ContentCopy,
                                    label = currentCopyLabel
                                ) {
                                    ClipboardHistoryManager.copyToClipboard(context, currentItem)
                                    Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                                },
                                RadialAction(
                                    icon = if (currentItem.isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                                    label = "Favorite"
                                ) {
                                    ClipboardHistoryManager.togglePin(context, currentItem.id)
                                    currentOnHistoryUpdated()
                                },
                                RadialAction(
                                    icon = if (currentItem.isFixed) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    label = if (currentItem.isFixed) "Открепить" else "Закрепить"
                                ) {
                                    ClipboardHistoryManager.toggleFixed(context, currentItem.id)
                                    currentOnHistoryUpdated()
                                },
                                RadialAction(
                                    icon = Icons.Default.Delete,
                                    label = currentDeleteLabel
                                ) {
                                    ClipboardHistoryManager.removeItem(context, currentItem.id)
                                    currentOnHistoryUpdated()
                                }
                            )

                            var menuTriggered = false
                            var currentHoveredIndex = -1
                            var dismissOnExit = true
                            var hasMovedPastSlop = false

                            val itemRect = androidx.compose.ui.geometry.Rect(itemOffsetInRoot, itemSize.toSize())

                            val lpJob = scope.launch {
                                delay(viewConfig.longPressTimeoutMillis)
                                menuTriggered = true
                                showRadialMenu(
                                    RadialMenuState(
                                        center = menuCenter,
                                        actions = actions,
                                        sourceId = renderId,
                                        sourceBounds = itemRect,
                                        sourceContent = {
                                            ClipboardCard(
                                                item = currentItem,
                                                showStarIcon = !currentSelectedFilters.contains(NoteFilter.FAVORITES),
                                                showPinIcon = !currentSelectedFilters.contains(NoteFilter.PINNED),
                                                clickable = false,
                                                isMenuExpanded = false,
                                                isNoteStyle = true,
                                                isCardLayout = currentIsCardLayout,
                                                maxLines = currentMaxLines,
                                                isSelectionMode = false,
                                                isSelected = false,
                                                onToggleMenu = {},
                                                onTap = {},
                                                onCopy = {},
                                                onPaste = {},
                                                onDelete = {},
                                                onPin = {}
                                            )
                                        }
                                    )
                                )
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val isReleased = event.type == PointerEventType.Release || event.changes.all { !it.pressed }
                                    val change = event.changes.find { it.id == down.id }

                                    if (menuTriggered) {
                                        change?.consume()
                                        if (change != null) {
                                            val bestIndex = calculateRadialHover(
                                                change.position + itemOffsetInRoot,
                                                menuCenter,
                                                actions,
                                                density,
                                                screenWidthPx,
                                                screenHeightPx
                                            )
                                            if (bestIndex != currentHoveredIndex) {
                                                currentHoveredIndex = bestIndex
                                                showRadialMenu(
                                                    RadialMenuState(
                                                        center = menuCenter,
                                                        actions = actions,
                                                        hoveredIndex = bestIndex,
                                                        sourceId = renderId,
                                                        sourceBounds = itemRect,
                                                        sourceContent = {
                                                            ClipboardCard(
                                                                item = currentItem,
                                                                showStarIcon = !currentSelectedFilters.contains(NoteFilter.FAVORITES),
                                                                showPinIcon = !currentSelectedFilters.contains(NoteFilter.PINNED),
                                                                clickable = false,
                                                                isMenuExpanded = false,
                                                                isNoteStyle = true,
                                                                isCardLayout = currentIsCardLayout,
                                                                maxLines = currentMaxLines,
                                                                isSelectionMode = false,
                                                                isSelected = false,
                                                                onToggleMenu = {},
                                                                onTap = {},
                                                                onCopy = {},
                                                                onPaste = {},
                                                                onDelete = {},
                                                                onPin = {}
                                                            )
                                                        }
                                                    )
                                                )
                                            }
                                        }
                                        if (isReleased) {
                                            if (currentHoveredIndex != -1) {
                                                showRadialMenu(null)
                                                dismissOnExit = false
                                                scope.launch {
                                                    delay(50)
                                                    actions[currentHoveredIndex].onClick()
                                                }
                                            } else {
                                                dismissOnExit = false
                                            }
                                            break
                                        }
                                    } else {
                                        val slop = viewConfig.touchSlop
                                        if (change != null && (change.position - down.position).getDistance() > slop) {
                                            hasMovedPastSlop = true
                                            lpJob.cancel()
                                        }
                                        if (isReleased) {
                                            lpJob.cancel()
                                            if (!hasMovedPastSlop) {
                                                currentOnDetailSelect(currentItem)
                                            }
                                            break
                                        }
                                    }
                                }
                            } finally {
                                lpJob.cancel()
                                if (dismissOnExit && menuTriggered) {
                                    showRadialMenu(null)
                                }
                            }
                        }
                    }
                }
            )
    ) {
        ClipboardCard(
            item = item,
            showStarIcon = !selectedFilters.contains(NoteFilter.FAVORITES),
            showPinIcon = !selectedFilters.contains(NoteFilter.PINNED),
            clickable = false,
            isMenuExpanded = false,
            isNoteStyle = true,
            isCardLayout = isCardLayout,
            maxLines = maxLines,
            isSelectionMode = localSelectionMode,
            isSelected = isSelected,
            onSelectToggle = {},
            onToggleMenu = {},
            onTap = {},
            onCopy = {},
            onPaste = {},
            onDelete = {},
            onPin = {},
            onFixNote = {
                ClipboardHistoryManager.toggleFixed(context, item.id)
                onHistoryUpdated()
            }
        )
    }
}
