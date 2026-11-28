package com.HojuNK.essent_all.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.HojuNK.essent_all.R
import com.HojuNK.essent_all.AppInfo
import com.HojuNK.essent_all.EventRule
import com.HojuNK.essent_all.KeyMap
import com.HojuNK.essent_all.Macro
import com.HojuNK.essent_all.model.NavScreen
import com.HojuNK.essent_all.ui.components.TypewriterTitle
import com.HojuNK.essent_all.util.nothingBlur
import com.HojuNK.essent_all.model.LocalRadialMenuState
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    keyMap: KeyMap,
    apps: List<AppInfo>?,
    onOpenSettings: () -> Unit,
    onEditPattern: (Macro) -> Unit,
    onShowAccessibilityError: () -> Unit,
    isSelectionMode: Boolean = false,
    onSelectionModeChange: (Boolean) -> Unit = {},
    onSubScreenChanged: (Boolean) -> Unit = {},
    isEditingHotbar: Boolean = false,
    selectedEditSlot: Int = 1,
    onToggleEditHotbar: () -> Unit = {},
    hotbarMiddleScreens: List<NavScreen> = listOf(NavScreen.EVENTS, NavScreen.NOTES),
    onSwapScreen: (NavScreen) -> Unit = {},
    onEditEvent: (EventRule) -> Unit = {},
    onOpenPriority: () -> Unit = {},
    onEditMacro: (Macro) -> Unit = {},
    isEventsSelectionMode: Boolean = false,
    onEventsSelectionModeChange: (Boolean) -> Unit = {},
    isMacrosSelectionMode: Boolean = false,
    onMacrosSelectionModeChange: (Boolean) -> Unit = {},
    onNotesEditorToggle: (Boolean) -> Unit = {},
    isNotesSelectionMode: Boolean = false,
    onNotesSelectionModeChange: (Boolean) -> Unit = {},
    onNotesSelectedCountChanged: (Int) -> Unit = {},
    onNotesSelectAllActionChanged: (() -> Unit) -> Unit = {},
    isNotesSearchActive: Boolean = false,
    onNotesSearchActiveChange: (Boolean) -> Unit = {},
    isEditorVisible: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val radialMenuState = LocalRadialMenuState.current
    var activeSubScreen by remember { mutableStateOf<NavScreen?>(null) }

    val isAnySelectionActive = isSelectionMode || isEventsSelectionMode || isMacrosSelectionMode || isNotesSelectionMode
    BackHandler(enabled = isEditingHotbar || (activeSubScreen == null && (isAnySelectionActive || onBack != null))) {
        when {
            isEditingHotbar -> {
                onToggleEditHotbar()
            }
            isAnySelectionActive -> {
                if (isSelectionMode) onSelectionModeChange(false)
                if (isEventsSelectionMode) onEventsSelectionModeChange(false)
                if (isMacrosSelectionMode) onMacrosSelectionModeChange(false)
                if (isNotesSelectionMode) onNotesSelectionModeChange(false)
            }
            else -> {
                onBack?.invoke()
            }
        }
    }

    LaunchedEffect(activeSubScreen) {
        onSubScreenChanged(activeSubScreen != null)
    }

    val backAnim = remember { Animatable(0f) }
    val flyDownAnim = remember { Animatable(0f) }
    var isBackGestureActive by remember { mutableStateOf(false) }

    PredictiveBackHandler(enabled = activeSubScreen != null && !isEditorVisible) { progressFlow ->
        isBackGestureActive = true
        try {
            progressFlow.collect { backEvent ->
                backAnim.snapTo(backEvent.progress)
            }
            flyDownAnim.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            activeSubScreen = null
        } catch (_: CancellationException) {
            backAnim.animateTo(0f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        } finally {
            backAnim.snapTo(0f)
            flyDownAnim.snapTo(0f)
            isBackGestureActive = false
        }
    }

    val predictiveProgress = backAnim.value
    val flyDownProgress = flyDownAnim.value

    val subScreenModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            val scale = 1f - predictiveProgress * 1.20f
            scaleX = scale
            scaleY = scale
            translationY = flyDownProgress * size.height
            alpha = 1f
            clip = predictiveProgress > 0.001f || flyDownProgress > 0.001f
            shape = RoundedCornerShape(28.dp)
        }

    val configuration = LocalConfiguration.current
    val gridScreens = remember {
        NavScreen.entries.filter { it.isCustomizable }
    }

    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val topBarBg = if (useDark) Color.Black else Color.White
    val textColor = if (useDark) Color.White else Color.Black

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nothingBlur(enabled = radialMenuState != null),
            topBar = {
                if (configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
                    TopAppBar(
                        title = {
                            TypewriterTitle(
                                targetText = if (isEditingHotbar) "Редактирование хотбара" else stringResource(R.string.nav_more),
                                animate = false
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            actionIconContentColor = textColor,
                            navigationIconContentColor = textColor,
                            titleContentColor = textColor
                        ),
                        modifier = Modifier.drawBehind {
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
                        actions = {
                            IconButton(onClick = onToggleEditHotbar) {
                                Icon(
                                    imageVector = if (isEditingHotbar) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = if (isEditingHotbar) "Done" else "Edit Hotbar",
                                    tint = textColor
                                )
                            }
                            if (!isEditingHotbar) {
                                IconButton(onClick = onOpenSettings) {
                                    Icon(Icons.Default.Settings, null, tint = textColor)
                                }
                            }
                        }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(gridScreens.size) { index ->
                        val screen = gridScreens[index]
                        val slotNumber = when {
                            hotbarMiddleScreens.getOrNull(0) == screen -> 1
                            hotbarMiddleScreens.getOrNull(1) == screen -> 2
                            else -> null
                        }
                        val otherSlotNumber = if (selectedEditSlot == 1) 2 else 1
                        val isSwapTarget = isEditingHotbar && slotNumber == otherSlotNumber
                        MoreGridTile(
                            title = stringResource(screen.labelRes),
                            icon = screen.icon,
                            isEditing = isEditingHotbar,
                            slotNumber = slotNumber,
                            isSwapTarget = isSwapTarget,
                            onClick = {
                                if (isEditingHotbar) {
                                    onSwapScreen(screen)
                                } else {
                                    activeSubScreen = screen
                                }
                            }
                        )
                    }
                }
            }
        }

        if (activeSubScreen != null) {
            Surface(
                modifier = subScreenModifier,
                color = MaterialTheme.colorScheme.background
            ) {
                when (activeSubScreen) {
                    NavScreen.GLYPHS -> {
                        GlyphPatternsScreen(
                            keyMap = keyMap,
                            apps = apps,
                            onOpenSettings = onOpenSettings,
                            onEditPattern = onEditPattern,
                            onShowAccessibilityError = onShowAccessibilityError,
                            isSelectionMode = isSelectionMode,
                            onSelectionModeChange = onSelectionModeChange,
                            onBack = { activeSubScreen = null }
                        )
                    }
                    NavScreen.NOTES -> {
                        NotesScreen(
                            keyMap = keyMap,
                            apps = apps,
                            onOpenSettings = onOpenSettings,
                            onShowAccessibilityError = onShowAccessibilityError,
                            onBack = { activeSubScreen = null },
                            onEditorToggle = onNotesEditorToggle,
                            isSelectionMode = isNotesSelectionMode,
                            onSelectionModeChange = onNotesSelectionModeChange,
                            onSelectedCountChanged = onNotesSelectedCountChanged,
                            onSelectAllActionChanged = onNotesSelectAllActionChanged,
                            isSearchActive = isNotesSearchActive,
                            onSearchActiveChange = onNotesSearchActiveChange
                        )
                    }
                    NavScreen.EVENTS -> {
                        EventsScreen(
                            keyMap = keyMap,
                            apps = apps,
                            onOpenSettings = onOpenSettings,
                            onEditEvent = onEditEvent,
                            onOpenPriority = onOpenPriority,
                            isSelectionMode = isEventsSelectionMode,
                            onSelectionModeChange = onEventsSelectionModeChange,
                            onBack = { activeSubScreen = null }
                        )
                    }
                    NavScreen.MACROS -> {
                        MacrosScreen(
                            keyMap = keyMap,
                            apps = apps,
                            onOpenSettings = onOpenSettings,
                            onEditMacro = onEditMacro,
                            onShowAccessibilityError = onShowAccessibilityError,
                            isSelectionMode = isMacrosSelectionMode,
                            onSelectionModeChange = onMacrosSelectionModeChange,
                            onBack = { activeSubScreen = null }
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun MoreGridTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    slotNumber: Int? = null,
    isSwapTarget: Boolean = false
) {
    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val containerColor = if (useDark) Color(0xFF2B2B2B) else Color(0xFFE5E5E5)
    val tileIconColor = if (useDark) Color.White else Color.Black
    val tileTextColor = if (useDark) Color.White.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.9f)

    val border = if (isEditing) {
        if (slotNumber != null) {
            BorderStroke(2.dp, Color.White)
        } else {
            BorderStroke(1.dp, if (useDark) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.4f))
        }
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp)),
            color = containerColor,
            shape = RoundedCornerShape(12.dp),
            border = border
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tileIconColor,
                    modifier = Modifier.size(26.dp)
                )

                if (isEditing && slotNumber != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .size(18.dp)
                            .background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = slotNumber.toString(),
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (isEditing && isSwapTarget) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap",
                        tint = tileIconColor,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            color = tileTextColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
