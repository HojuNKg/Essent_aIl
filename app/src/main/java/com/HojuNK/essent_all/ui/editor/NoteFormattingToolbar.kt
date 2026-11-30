package com.HojuNK.essent_all.ui.editor

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.HojuNK.essent_all.ui.components.FontManager
import com.HojuNK.essent_all.ui.components.StructureType

@Composable
fun NoteFormattingToolbar(
    state: NoteEditorState,
    modifier: Modifier = Modifier,
    onPickImage: () -> Unit = {}
) {
    var showColorPalette by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showStructureMenu by remember { mutableStateOf(false) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showDeletePageConfirm by remember { mutableStateOf(false) }
    var showAdvancedColorDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val monochromeAccent = Color.White

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF1E1E1E),
        border = BorderStroke(1.dp, Color(0xFF333333)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)) {
            // Expandable Panels ABOVE main row
            AnimatedVisibility(
                visible = showColorPalette,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    defaultColorPalette.forEach { item ->
                        val isSelected = state.activeColor == item.color
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (item.isClear) Color.DarkGray else item.color)
                                .border(
                                    2.dp,
                                    if (isSelected) monochromeAccent else Color.Transparent,
                                    CircleShape
                                )
                                .clickable {
                                    state.activeColor = item.color
                                    state.handleFormatAction(FormatType.COLOR, colorValue = item.color)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isClear) {
                                Text("✕", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    IconButton(
                        onClick = { showAdvancedColorDialog = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = "Палитра",
                            tint = monochromeAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showSizeMenu,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sizeOptions = listOf(
                        "Заголовок 1" to 8,
                        "Заголовок 2" to 4,
                        "Обычный" to 0,
                        "Мелкий" to -2
                    )
                    sizeOptions.forEach { (label, offset) ->
                        val isSel = state.currentSizeOffset == offset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) monochromeAccent else Color(0xFF2A2A2A),
                            border = BorderStroke(1.dp, if (isSel) monochromeAccent else Color(0xFF444444)),
                            modifier = Modifier.clickable {
                                state.currentSizeOffset = offset
                                state.handleFormatAction(FormatType.SIZE, sizeOffset = offset)
                            }
                        ) {
                            Text(
                                text = label,
                                color = if (isSel) Color.Black else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showFontMenu,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val fonts = FontManager.getAvailableFonts(context)
                    fonts.forEach { fontItem ->
                        val isSel = state.activeFontName == fontItem.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) monochromeAccent else Color(0xFF2A2A2A),
                            border = BorderStroke(1.dp, if (isSel) monochromeAccent else Color(0xFF444444)),
                            modifier = Modifier.clickable {
                                state.activeFontName = fontItem.id
                                val ff = fontItem.fontFamily
                                state.handleFormatAction(FormatType.FONT, fontFamilyValue = ff)
                            }
                        ) {
                            Text(
                                text = fontItem.displayName,
                                color = if (isSel) Color.Black else Color.White,
                                fontFamily = fontItem.fontFamily ?: FontFamily.Default,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showStructureMenu,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StructureOptionButton(
                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                        label = "Маркированный",
                        onClick = {
                            state.activeStructureType = StructureType.BULLET
                            state.handleStructureAction(StructureType.BULLET)
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.FormatListNumbered,
                        label = "Нумерованный",
                        onClick = {
                            state.activeStructureType = StructureType.NUMBER
                            state.handleStructureAction(StructureType.NUMBER)
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.CheckBox,
                        label = "Чекбокс",
                        onClick = {
                            state.activeStructureType = StructureType.CHECKBOX
                            state.handleStructureAction(StructureType.CHECKBOX)
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = showPageMenu,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StructureOptionButton(
                        icon = Icons.Default.Add,
                        label = "Добавить страницу",
                        onClick = {
                            state.addPageAtEnd()
                            showPageMenu = false
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.AutoMirrored.Filled.CallSplit,
                        label = "Разрыв страницы",
                        onClick = {
                            state.breakPageAtFocus()
                            showPageMenu = false
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.VerticalAlignTop,
                        label = "Слить с верхней",
                        onClick = {
                            showPageMenu = false
                            if (state.mergeWithPageAbove() != PageActionResult.DONE) {
                                Toast.makeText(context, "Нечего слить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.VerticalAlignBottom,
                        label = "Слить с нижней",
                        onClick = {
                            showPageMenu = false
                            if (state.mergeWithPageBelow() != PageActionResult.DONE) {
                                Toast.makeText(context, "Нечего слить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.ArrowUpward,
                        label = "Выше",
                        onClick = {
                            showPageMenu = false
                            if (state.movePageUp() != PageActionResult.DONE) {
                                Toast.makeText(context, "Некуда переместить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.ArrowDownward,
                        label = "Ниже",
                        onClick = {
                            showPageMenu = false
                            if (state.movePageDown() != PageActionResult.DONE) {
                                Toast.makeText(context, "Некуда переместить", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    StructureOptionButton(
                        icon = Icons.Default.Delete,
                        label = "Удалить страницу",
                        onClick = {
                            showPageMenu = false
                            showDeletePageConfirm = true
                        }
                    )
                }
            }

            // Main row with scroll (at bottom of column)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Undo
                IconButton(
                    onClick = { state.undo() },
                    enabled = state.canUndo,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Отменить",
                        tint = if (state.canUndo) Color.White else Color.Gray.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Redo
                IconButton(
                    onClick = { state.redo() },
                    enabled = state.canRedo,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Повторить",
                        tint = if (state.canRedo) Color.White else Color.Gray.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(Color(0xFF444444))
                )

                // Bold
                ToolbarIconButton(
                    icon = Icons.Default.FormatBold,
                    contentDescription = "Жирный",
                    onClick = { state.handleFormatAction(FormatType.BOLD) }
                )

                // Italic
                ToolbarIconButton(
                    icon = Icons.Default.FormatItalic,
                    contentDescription = "Курсив",
                    onClick = { state.handleFormatAction(FormatType.ITALIC) }
                )

                // Underline
                ToolbarIconButton(
                    icon = Icons.Default.FormatUnderlined,
                    contentDescription = "Подчеркнутый",
                    onClick = { state.handleFormatAction(FormatType.UNDERLINE) }
                )

                // Text Color
                ToolbarIconButton(
                    icon = Icons.Default.Palette,
                    contentDescription = "Цвет текста",
                    isSelected = showColorPalette,
                    tint = state.activeColor,
                    onClick = {
                        showColorPalette = !showColorPalette
                        showSizeMenu = false
                        showFontMenu = false
                        showStructureMenu = false
                        showPageMenu = false
                    }
                )

                // Text Size
                ToolbarIconButton(
                    icon = Icons.Default.FormatSize,
                    contentDescription = "Размер текста",
                    isSelected = showSizeMenu,
                    onClick = {
                        showSizeMenu = !showSizeMenu
                        showColorPalette = false
                        showFontMenu = false
                        showStructureMenu = false
                        showPageMenu = false
                    }
                )

                // Font Family
                ToolbarIconButton(
                    icon = Icons.Default.TextFields,
                    contentDescription = "Шрифт",
                    isSelected = showFontMenu,
                    onClick = {
                        showFontMenu = !showFontMenu
                        showColorPalette = false
                        showSizeMenu = false
                        showStructureMenu = false
                        showPageMenu = false
                    }
                )

                // Structure / Lists
                ToolbarIconButton(
                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = "Структура списка",
                    isSelected = showStructureMenu,
                    onClick = {
                        showStructureMenu = !showStructureMenu
                        showColorPalette = false
                        showSizeMenu = false
                        showFontMenu = false
                        showPageMenu = false
                    }
                )

                // Pages
                ToolbarIconButton(
                    icon = Icons.Default.Article,
                    contentDescription = "Страницы",
                    isSelected = showPageMenu,
                    onClick = {
                        showPageMenu = !showPageMenu
                        showColorPalette = false
                        showSizeMenu = false
                        showFontMenu = false
                        showStructureMenu = false
                    }
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(Color(0xFF444444))
                )

                // Insert Image
                ToolbarIconButton(
                    icon = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Вставить изображение",
                    tint = monochromeAccent,
                    onClick = onPickImage
                )

                // Clear Formatting
                ToolbarIconButton(
                    icon = Icons.Default.FormatClear,
                    contentDescription = "Очистить форматирование",
                    tint = Color(0xFFFF6B6B),
                    onClick = { state.handleFormatAction(FormatType.CLEAR) }
                )
            }
        }
    }

    if (showDeletePageConfirm) {
        AlertDialog(
            onDismissRequest = { showDeletePageConfirm = false },
            title = { Text("Удалить страницу?", color = Color.White) },
            text = { Text("Текст этой страницы будет удалён. Картинки останутся на месте.", color = Color.LightGray) },
            confirmButton = {
                TextButton(onClick = {
                    state.deletePageAtFocus()
                    showDeletePageConfirm = false
                }) { Text("Удалить", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePageConfirm = false }) { Text("Отмена", color = Color.White) }
            },
            containerColor = Color(0xFF222222)
        )
    }

    if (showAdvancedColorDialog) {
        AdvancedColorPickerDialog(
            onDismiss = { showAdvancedColorDialog = false },
            onSelectColor = { color ->
                state.activeColor = color
                state.handleFormatAction(FormatType.COLOR, colorValue = color)
                showAdvancedColorDialog = false
            }
        )
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean = false,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    val monochromeAccent = Color.White
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (isSelected) monochromeAccent.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                1.dp,
                if (isSelected) monochromeAccent else Color.Transparent,
                CircleShape
            )
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (isSelected) monochromeAccent else tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun StructureOptionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF2A2A2A),
        border = BorderStroke(1.dp, Color(0xFF444444)),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp
            )
        }
    }
}
