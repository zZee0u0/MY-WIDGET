package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BackgroundStyle
import com.example.model.BackgroundType
import com.example.model.BorderConfig
import com.example.model.CalendarLayout
import com.example.model.ClockType
import com.example.model.DigitalClockLayout
import com.example.model.GradientStop
import com.example.model.MusicLayout
import com.example.model.PhotoLayout
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetFontStyle
import com.example.model.WidgetShape
import com.example.model.WidgetSizePreset
import com.example.ui.components.WidgetThumbnailBitmap
import java.util.UUID

@Composable
fun HomeScreen(
    savedWidgets: List<WidgetConfig>,
    installedCount: Int,
    onCreateCategory: (WidgetCategory, WidgetConfig?) -> Unit,
    onOpenSavedWidget: (WidgetConfig) -> Unit,
    onNavigateToStudio: () -> Unit,
    onNavigateToCollection: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Brand Header & Welcoming Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "MY WIDGET",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Design personal photo, clock, calendar, and music widgets—tailored to your home screen.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Creation Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                )
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Widget Studio",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${savedWidgets.size} saved · $installedCount active on home screen",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onNavigateToStudio,
                            modifier = Modifier.testTag("home_open_studio_btn")
                        ) {
                            Text("Explore")
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onCreateCategory(WidgetCategory.PHOTO, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_new_photo_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Photo")
                        }
                        FilledTonalButton(
                            onClick = { onCreateCategory(WidgetCategory.CLOCK, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_new_clock_btn")
                        ) {
                            Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Clock")
                        }
                    }
                }
            }
        }

        // Four Main Category Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryShortcutCard(
                            category = WidgetCategory.PHOTO,
                            icon = Icons.Filled.PhotoLibrary,
                            tint = Color(0xFF5D7B6F),
                            onClick = { onCreateCategory(WidgetCategory.PHOTO, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_photo")
                        )
                        CategoryShortcutCard(
                            category = WidgetCategory.CLOCK,
                            icon = Icons.Filled.AccessTime,
                            tint = Color(0xFF567496),
                            onClick = { onCreateCategory(WidgetCategory.CLOCK, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_clock")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryShortcutCard(
                            category = WidgetCategory.CALENDAR,
                            icon = Icons.Filled.CalendarMonth,
                            tint = Color(0xFF836A9E),
                            onClick = { onCreateCategory(WidgetCategory.CALENDAR, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_calendar")
                        )
                        CategoryShortcutCard(
                            category = WidgetCategory.MUSIC,
                            icon = Icons.Filled.MusicNote,
                            tint = Color(0xFFA06B58),
                            onClick = { onCreateCategory(WidgetCategory.MUSIC, null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shortcut_music")
                        )
                    }
                }
            }
        }

        // Recently Created / Saved Previews
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (savedWidgets.isEmpty()) "Starter Ideas" else "Recently Created",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (savedWidgets.isNotEmpty()) {
                        TextButton(onClick = onNavigateToCollection) {
                            Text("See All")
                        }
                    }
                }

                val showcaseList = if (savedWidgets.isNotEmpty()) {
                    savedWidgets.take(6)
                } else {
                    rememberStarterTemplates()
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(showcaseList, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .width(172.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable {
                                    if (savedWidgets.isNotEmpty()) {
                                        onOpenSavedWidget(item)
                                    } else {
                                        onCreateCategory(item.category, item.copy(id = UUID.randomUUID().toString()))
                                    }
                                },
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(126.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WidgetThumbnailBitmap(
                                        config = item,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.category.displayName} · ${item.shape.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryShortcutCard(
    category: WidgetCategory,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(category.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    category.shortDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StudioScreen(
    onStartCategory: (WidgetCategory, WidgetConfig?) -> Unit
) {
    val startersByCategory = remember {
        val list = buildStudioTemplates()
        WidgetCategory.entries.associateWith { cat -> list.filter { it.category == cat } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Widget Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Choose one of the four widget categories and start customizing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(WidgetCategory.entries) { category ->
            val templates = startersByCategory[category].orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(category.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(category.shortDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(
                        onClick = { onStartCategory(category, null) },
                        modifier = Modifier.testTag("studio_blank_${category.name.lowercase()}")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        Surface(
                            modifier = Modifier
                                .width(164.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    onStartCategory(
                                        category,
                                        tpl.copy(
                                            id = UUID.randomUUID().toString(),
                                            createdAt = System.currentTimeMillis(),
                                            updatedAt = System.currentTimeMillis()
                                        )
                                    )
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(112.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WidgetThumbnailBitmap(config = tpl, modifier = Modifier.fillMaxSize())
                                }
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tpl.shape.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberStarterTemplates(): List<WidgetConfig> = remember { buildStudioTemplates() }

private fun buildStudioTemplates(): List<WidgetConfig> {
    return listOf(
        // PHOTO STARTERS (diverse shapes & colors)
        WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Warm Polaroid").copy(
            id = "tpl_photo_polaroid",
            shape = WidgetShape.ROUNDED_SQUARE,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFF5E6CC)
        ),
        WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Sky Panorama").copy(
            id = "tpl_photo_wide",
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFA8D8EA)
        ),
        WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Petal Frame").copy(
            id = "tpl_photo_flower",
            shape = WidgetShape.SCALLOPED_FLOWER,
            sizePreset = WidgetSizePreset.SMALL_2X2,
            background = BackgroundStyle(
                type = BackgroundType.LINEAR_GRADIENT,
                gradientStops = listOf(GradientStop(0f, 0xFFF9DCE7), GradientStop(1f, 0xFFE9E3FA))
            )
        ),
        WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "4-Grid Collage").copy(
            id = "tpl_photo_grid",
            shape = WidgetShape.ROUNDED_SQUARE,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFE6ECE8)
        ).let { it.copy(photoConfig = it.photoConfig.copy(layout = PhotoLayout.FOUR_GRID)) },

        // CLOCK STARTERS
        WidgetConfig.defaultForCategory(WidgetCategory.CLOCK, "Cream Digital").copy(
            id = "tpl_clock_cream",
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFF5E6CC),
            fontStyle = WidgetFontStyle.PLAYFAIR
        ).let { it.copy(clockConfig = it.clockConfig.copy(digitColor = 0xFF2D2620, dateColor = 0xFF7B6B5C)) },
        WidgetConfig.defaultForCategory(WidgetCategory.CLOCK, "Midnight Analog").copy(
            id = "tpl_clock_analog_dark",
            shape = WidgetShape.CIRCLE,
            sizePreset = WidgetSizePreset.SMALL_2X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFF1F2330),
            border = BorderConfig(enabled = true, color = 0xFFA8D8EA, thicknessDp = 3f)
        ).let {
            it.copy(
                clockConfig = it.clockConfig.copy(
                    clockType = ClockType.ANALOG,
                    clockFaceColor = 0xFF2A2F40,
                    markerColor = 0xFFD9ECF8,
                    hourHandColor = 0xFFFFFFFF,
                    minuteHandColor = 0xFFA8D8EA,
                    secondHandColor = 0xFFF0A790,
                    dateColor = 0xFFB8C2D4
                )
            )
        },
        WidgetConfig.defaultForCategory(WidgetCategory.CLOCK, "Lavender Pill").copy(
            id = "tpl_clock_pill",
            shape = WidgetShape.PILL,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(
                type = BackgroundType.LINEAR_GRADIENT,
                gradientStops = listOf(GradientStop(0f, 0xFFB39DDB), GradientStop(1f, 0xFFA8D8EA))
            ),
            fontStyle = WidgetFontStyle.OUTFIT
        ).let { it.copy(clockConfig = it.clockConfig.copy(digitalLayout = DigitalClockLayout.SPLIT_PILL, digitColor = 0xFF1E1E28)) },

        // CALENDAR STARTERS
        WidgetConfig.defaultForCategory(WidgetCategory.CALENDAR, "Sage Monthly").copy(
            id = "tpl_cal_sage",
            shape = WidgetShape.ROUNDED_SQUARE,
            sizePreset = WidgetSizePreset.LARGE_4X4
        ),
        WidgetConfig.defaultForCategory(WidgetCategory.CALENDAR, "Navy Date Hero").copy(
            id = "tpl_cal_hero",
            shape = WidgetShape.ROUNDED_SQUARE,
            sizePreset = WidgetSizePreset.SMALL_2X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFF1C273A),
            border = BorderConfig(enabled = false)
        ).let {
            it.copy(
                calendarConfig = it.calendarConfig.copy(
                    layout = CalendarLayout.DATE_FOCUSED,
                    monthTitleColor = 0xFFA8D8EA,
                    weekdayLabelColor = 0xFFD0D9E8,
                    todayHighlightBgColor = 0xFFF5E6CC
                )
            )
        },
        WidgetConfig.defaultForCategory(WidgetCategory.CALENDAR, "Peach Week Strip").copy(
            id = "tpl_cal_week",
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFFAE6DC),
            border = BorderConfig(enabled = false)
        ).let {
            it.copy(
                calendarConfig = it.calendarConfig.copy(
                    layout = CalendarLayout.WEEKLY_STRIP,
                    monthTitleColor = 0xFF5D3426,
                    weekdayLabelColor = 0xFF8A5949,
                    dateNumberColor = 0xFF42261D,
                    todayHighlightBgColor = 0xFFC86D51
                )
            )
        },

        // MUSIC STARTERS
        WidgetConfig.defaultForCategory(WidgetCategory.MUSIC, "Midnight Vinyl").copy(
            id = "tpl_music_vinyl",
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2
        ).let { it.copy(musicConfig = it.musicConfig.copy(layout = MusicLayout.VINYL_DISC)) },
        WidgetConfig.defaultForCategory(WidgetCategory.MUSIC, "Minimal Cream").copy(
            id = "tpl_music_cream",
            shape = WidgetShape.PILL,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFF5EFE6),
            border = BorderConfig(enabled = true, color = 0xFFD8CEBE, thicknessDp = 2f)
        ).let {
            it.copy(
                musicConfig = it.musicConfig.copy(
                    layout = MusicLayout.COMPACT_PILL,
                    titleColor = 0xFF202020,
                    artistColor = 0xFF6B655D,
                    artworkBgColor = 0xFFE3D8C8,
                    buttonBgColor = 0xFF202020,
                    buttonIconColor = 0xFFFFFFFF,
                    progressActiveColor = 0xFF4F7A65,
                    progressTrackColor = 0xFFDAD2C5
                )
            )
        }
    )
}
