package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.IndustryProfile
import com.example.core.IndustryProfiles
import com.example.ui.state.AppScreen
import com.example.ui.theme.AppElevation
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.AppTouch
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

data class NavTabItem(
    val screen: AppScreen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val PrimaryNavTabs = listOf(
    NavTabItem(AppScreen.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTabItem(AppScreen.Pos, "POS", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale, "nav_pos"),
    NavTabItem(AppScreen.Products, "Products", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_products"),
    NavTabItem(AppScreen.Reports, "Reports", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_reports"),
    NavTabItem(AppScreen.More, "More", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_more")
)

@Composable
fun AtPosHeader(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = AppElevation.flat,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (onBack != null) {
                        Surface(
                            shape = RoundedCornerShape(AppRadii.button),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(AppTouch.minTarget)
                                    .testTag("header_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.width(AppSpacing.md))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!badgeText.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(AppRadii.pill),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    actions()
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Calm, floating translucent glass dock for phones with crisp hairline border,
 * restrained shadow, and mode-accented active tab pill.
 */
@Composable
fun FloatingGlassDock(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit,
    profile: IndustryProfile = IndustryProfiles.forType(null),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.0f))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm)
    ) {
        Surface(
            shape = RoundedCornerShape(AppRadii.dock),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = AppElevation.dock,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryNavTabs.forEach { tab ->
                    val selected = currentScreen == tab.screen
                    val label = when (tab.screen) {
                        AppScreen.Pos -> profile.navPosLabel
                        AppScreen.Products -> profile.navItemsLabel
                        else -> tab.label
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) profile.accentColor.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { onSelect(tab.screen) }
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = label,
                                tint = if (selected) profile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) profile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
fun AtPosBottomNavBar(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit,
    profile: IndustryProfile = IndustryProfiles.forType(null)
) {
    FloatingGlassDock(currentScreen = currentScreen, onSelect = onSelect, profile = profile)
}

@Composable
fun AtPosNavigationRail(
    currentScreen: AppScreen,
    onSelect: (AppScreen) -> Unit,
    profile: IndustryProfile = IndustryProfiles.forType(null)
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.statusBars
    ) {
        Spacer(Modifier.height(AppSpacing.md))
        Surface(
            shape = RoundedCornerShape(AppRadii.button),
            color = profile.accentColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.30f)),
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = profile.icon,
                    contentDescription = profile.modeBadge,
                    tint = profile.accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(AppSpacing.md))
        PrimaryNavTabs.forEach { tab ->
            val selected = currentScreen == tab.screen
            val label = when (tab.screen) {
                AppScreen.Pos -> profile.navPosLabel
                AppScreen.Products -> profile.navItemsLabel
                else -> tab.label
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab.screen) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label
                    )
                },
                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = profile.accentColor,
                    selectedTextColor = profile.accentColor,
                    indicatorColor = profile.accentColor.copy(alpha = 0.14f)
                ),
                modifier = Modifier.testTag("${tab.testTag}_rail")
            )
        }
    }
}

enum class BadgeTone { SUCCESS, WARNING, ERROR, NEUTRAL, INFO }

@Composable
fun StatusPill(
    text: String,
    tone: BadgeTone,
    icon: ImageVector? = null
) {
    val (bg, fg) = when (tone) {
        BadgeTone.SUCCESS -> SuccessGreen.copy(alpha = 0.14f) to SuccessGreen
        BadgeTone.WARNING -> WarningAmber.copy(alpha = 0.16f) to WarningAmber
        BadgeTone.ERROR -> ErrorRed.copy(alpha = 0.14f) to ErrorRed
        BadgeTone.INFO -> InfoIndigo.copy(alpha = 0.14f) to InfoIndigo
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(AppRadii.pill), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun FeedbackBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val accent = if (isError) ErrorRed else SuccessGreen
    val bg = accent.copy(alpha = 0.14f)
    val fg = accent
    val icon = if (isError) Icons.Filled.Error else Icons.Filled.CheckCircle
    Surface(
        shape = RoundedCornerShape(AppRadii.button),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        shadowElevation = AppElevation.card,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.lg, vertical = 6.dp)
            .clickable { onDismiss() }
            .testTag("feedback_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            Text(text = "OK", style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(AppRadii.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(AppRadii.button),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.height(AppTouch.minTarget)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ShimmerCardSkeleton(
    height: Dp = 76.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val highlight = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 120f)
    )
    Surface(
        shape = RoundedCornerShape(AppRadii.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(brush)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
            }
        }
    }
}

@Composable
fun ShimmerListPlaceholder(
    count: Int = 5,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(count) {
            ShimmerCardSkeleton()
        }
    }
}

@Composable
fun ReceiptBarcodeCanvas(code: String, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val hashSeed = code.ifBlank { "INV-0001" }.fold(17) { acc, c -> acc * 31 + c.code }
        val bars = 46
        val barWidth = size.width / (bars * 1.4f)
        var x = 4f
        for (i in 0 until bars) {
            val v = kotlin.math.abs((hashSeed + i * 97 + (i % 5) * 13)) % 3
            val drawWidth = if (v == 0) barWidth * 1.35f else barWidth * 0.72f
            if (i % 2 == 0 || v == 2) {
                drawRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(x, 0f),
                    size = Size(drawWidth.coerceAtMost(size.width - x), size.height)
                )
            }
            x += drawWidth + barWidth * 0.52f
            if (x >= size.width - 4f) break
        }
    }
}

fun stockTone(qty: Double, minStock: Double): Triple<String, BadgeTone, Color> {
    return when {
        qty <= 0.0 -> Triple("Out of Stock", BadgeTone.ERROR, ErrorRed)
        qty <= minStock -> Triple("Low Stock", BadgeTone.WARNING, WarningAmber)
        else -> Triple("In Stock", BadgeTone.SUCCESS, SuccessGreen)
    }
}
