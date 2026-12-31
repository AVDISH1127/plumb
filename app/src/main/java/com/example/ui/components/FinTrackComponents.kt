package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EntryType
import com.example.data.Transaction
import com.example.data.entryType
import com.example.data.resolvedTaxTag
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbGlassSurfaceBox
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbCategoryColor
import com.example.ui.theme.plumbGlassSurface
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.FinTrackViewModel
import kotlin.math.abs

enum class PlumbTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW(R.string.nav_overview, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    ACTIVITY(R.string.nav_activity, Icons.AutoMirrored.Filled.Subject, Icons.AutoMirrored.Outlined.Subject),
    BUDGETS(R.string.nav_budgets, Icons.Filled.PieChart, Icons.Outlined.PieChart),
    SETTINGS(R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune)
}

@Composable
fun PlumbLogoMark(
    modifier: Modifier = Modifier.size(32.dp)
) {
    val bgBrush = remember {
        Brush.verticalGradient(colors = listOf(Color(0xFF0E7C73), Color(0xFF073E3A)))
    }
    val rightBob = remember { Path() }
    val leftBob = remember { Path() }

    Canvas(modifier = modifier.clip(RoundedCornerShape(9.dp))) {
        val w = size.width
        val h = size.height
        val sx = w / 512f
        val sy = h / 512f

        // Deep pine vertical gradient (#0E7C73 -> #073E3A)
        drawRoundRect(
            brush = bgBrush,
            cornerRadius = CornerRadius(112f * sx, 112f * sy)
        )

        // Plumb string
        drawLine(
            color = Color.White,
            start = Offset(256f * sx, 96f * sy),
            end = Offset(256f * sx, 196f * sy),
            strokeWidth = 14f * sx,
            cap = StrokeCap.Round
        )

        // Top eyelet ring
        drawCircle(
            color = Color.White,
            radius = 18f * sx,
            center = Offset(256f * sx, 84f * sy)
        )
        drawCircle(
            color = Color(0xFF0B5C57),
            radius = 7f * sx,
            center = Offset(256f * sx, 84f * sy)
        )

        // Plumb cap
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(210f * sx, 190f * sy),
            size = Size(92f * sx, 40f * sy),
            cornerRadius = CornerRadius(12f * sx, 12f * sy)
        )

        // Right bright bob half
        rightBob.reset()
        rightBob.moveTo(256f * sx, 222f * sy)
        rightBob.lineTo(302f * sx, 222f * sy)
        rightBob.cubicTo(304f * sx, 286f * sy, 284f * sx, 338f * sy, 256f * sx, 388f * sy)
        rightBob.close()
        drawPath(path = rightBob, color = Color.White)

        // Left mint-shaded bob half
        leftBob.reset()
        leftBob.moveTo(256f * sx, 222f * sy)
        leftBob.lineTo(210f * sx, 222f * sy)
        leftBob.cubicTo(208f * sx, 286f * sy, 228f * sx, 338f * sy, 256f * sx, 388f * sy)
        leftBob.close()
        drawPath(path = leftBob, color = Color(0xFFBFE9E3))

        // Spirit level bar
        drawRoundRect(
            color = Color.White.copy(alpha = 0.31f),
            topLeft = Offset(136f * sx, 424f * sy),
            size = Size(240f * sx, 26f * sy),
            cornerRadius = CornerRadius(13f * sx, 13f * sy)
        )
        drawRoundRect(
            color = Color(0xFFBFE9E3),
            topLeft = Offset(136f * sx, 424f * sy),
            size = Size(120f * sx, 26f * sy),
            cornerRadius = CornerRadius(13f * sx, 13f * sy)
        )
        drawCircle(
            color = Color(0xFF0B5C57),
            radius = 8f * sx,
            center = Offset(256f * sx, 437f * sy)
        )
    }
}

@Composable
fun PlumbTopHeader(
    monthLabel: String,
    userName: String,
    avatarUrl: String?,
    privacyBlurEnabled: Boolean,
    isDarkTheme: Boolean,
    showSpotlight: Boolean = true,
    showThemeStudio: Boolean = true,
    onOpenSpotlight: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleTheme: () -> Unit,
    onProfileClick: () -> Unit,
    onPrevMonth: () -> Unit,
    onMonthClick: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val firstName = remember(userName) {
        userName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Account" }
    }
    val initial = firstName.first().uppercaseChar().toString()

    PlumbGlassSurfaceBox(
        modifier = modifier.fillMaxWidth(),
        shape = RectangleShape,
        cornerRadius = 0.dp,
        surfaceColor = if (c.isGlassSurface) c.glassChrome else c.surface,
        useScreenBackdrop = true,
        drawShadow = c.isGlassSurface,
        drawTopHighlight = false,
        drawBorder = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = PlumbSpace.Md)
                    .padding(top = PlumbSpace.Sm, bottom = PlumbSpace.Xxs)
            ) {
        // Row 1: Brand wordmark + quick controls + user pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = PlumbDimens.MaxContentWidth)
                .align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                PlumbLogoMark(modifier = Modifier.size(30.dp))
                Text(
                    text = stringResource(R.string.brand_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.ink
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
            ) {
                if (showSpotlight) {
                    IconButton(
                        onClick = onOpenSpotlight,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("spotlight_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.cd_spotlight),
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePrivacy,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("privacy_blur_button")
                ) {
                    Icon(
                        imageVector = if (privacyBlurEnabled) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(R.string.cd_privacy_blur),
                        tint = if (privacyBlurEnabled) c.brand else c.inkSecondary,
                        modifier = Modifier.size(PlumbIcon.Md)
                    )
                }

                if (showThemeStudio) {
                    IconButton(
                        onClick = onOpenThemeStudio,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("theme_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = stringResource(R.string.cd_theme_studio),
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_theme_toggle),
                        tint = c.inkSecondary,
                        modifier = Modifier.size(PlumbIcon.Md)
                    )
                }

                val profileInteraction = rememberPressInteractionSource()
                Row(
                    modifier = Modifier
                        .plumbPressScale(profileInteraction, pressedScale = 0.96f)
                        .plumbGlassSurface(
                            shape = PlumbRadius.PillShape,
                            cornerRadius = 999.dp,
                            surfaceColor = if (c.isGlassSurface) c.glassSurface else c.surface,
                            borderColor = if (c.isGlassSurface) null else c.lineStrong.copy(alpha = 0.65f)
                        )
                        .clickable(
                            interactionSource = profileInteraction,
                            indication = LocalIndication.current,
                            onClick = onProfileClick
                        )
                        .padding(start = PlumbSpace.Xxs, end = PlumbSpace.Sm, top = PlumbSpace.Xxs, bottom = PlumbSpace.Xxs)
                        .testTag("profile_pill_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(PlumbRadius.PillShape)
                            .background(c.brand),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = stringResource(R.string.cd_profile),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelLarge,
                                color = c.brandInk
                            )
                        }
                    }
                    Text(
                        text = firstName,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 88.dp)
                    )
                }
            }
        }

        // Row 2: Centered Month Navigator (< Month Year >)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = PlumbSpace.Xxs),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevMonth,
                modifier = Modifier
                    .size(PlumbDimens.TouchTarget)
                    .testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = stringResource(R.string.cd_prev_month),
                    tint = c.ink,
                    modifier = Modifier.size(PlumbIcon.Md)
                )
            }

            val monthInteraction = rememberPressInteractionSource()
            Box(
                modifier = Modifier
                    .plumbPressScale(monthInteraction, pressedScale = 0.96f)
                    .clip(PlumbRadius.SmallShape)
                    .clickable(
                        interactionSource = monthInteraction,
                        indication = LocalIndication.current,
                        onClick = onMonthClick
                    )
                    .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                    .testTag("month_label_button"),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = monthLabel,
                    transitionSpec = {
                        fadeIn(PlumbMotion.fastSpec()) togetherWith fadeOut(PlumbMotion.microSpec())
                    },
                    label = "header_month_label"
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.ink
                    )
                }
            }

            IconButton(
                onClick = onNextMonth,
                modifier = Modifier
                    .size(PlumbDimens.TouchTarget)
                    .testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = stringResource(R.string.cd_next_month),
                    tint = c.ink,
                    modifier = Modifier.size(PlumbIcon.Md)
                )
            }
        }
            }
            HorizontalDivider(
                thickness = PlumbDimens.Border,
                color = if (c.isGlassSurface) c.glassBottomEdge else c.line
            )
        }
    }
}

@Composable
fun PlumbBottomDock(
    selectedTab: PlumbTab,
    onSelectTab: (PlumbTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        PlumbGlassSurfaceBox(
            modifier = Modifier.matchParentSize(),
            shape = RectangleShape,
            cornerRadius = 0.dp,
            surfaceColor = if (c.isGlassSurface) c.glassChrome else c.surface,
            useScreenBackdrop = true,
            drawShadow = false,
            drawTopHighlight = false,
            drawBorder = false
        ) {}
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(
                thickness = PlumbDimens.Border,
                color = if (c.isGlassSurface) c.glassTopHighlight else c.line
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTabItem(
                    tab = PlumbTab.OVERVIEW,
                    selected = selectedTab == PlumbTab.OVERVIEW,
                    onClick = { onSelectTab(PlumbTab.OVERVIEW) },
                    modifier = Modifier.weight(1f)
                )
                DockTabItem(
                    tab = PlumbTab.ACTIVITY,
                    selected = selectedTab == PlumbTab.ACTIVITY,
                    onClick = { onSelectTab(PlumbTab.ACTIVITY) },
                    modifier = Modifier.weight(1f)
                )

                // Raised center circular '+' FAB matching Plumb .dock .add
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val addInteraction = rememberPressInteractionSource()
                    Box(
                        modifier = Modifier
                            .offset(y = (-16).dp)
                            .plumbPressScale(addInteraction, pressedScale = 0.93f)
                            .size(56.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.22f),
                                spotColor = Color.Black.copy(alpha = 0.22f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(lerp(c.brand, c.brandInk, 0.09f), c.brand)
                                )
                            )
                            .border(1.dp, c.brandInk.copy(alpha = 0.20f), CircleShape)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = LocalIndication.current,
                                onClick = onAddClick
                            )
                            .testTag("dock_add_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_transaction),
                            tint = c.brandInk,
                            modifier = Modifier.size(PlumbIcon.Lg)
                        )
                    }
                }

                DockTabItem(
                    tab = PlumbTab.BUDGETS,
                    selected = selectedTab == PlumbTab.BUDGETS,
                    onClick = { onSelectTab(PlumbTab.BUDGETS) },
                    modifier = Modifier.weight(1f)
                )
                DockTabItem(
                    tab = PlumbTab.SETTINGS,
                    selected = selectedTab == PlumbTab.SETTINGS,
                    onClick = { onSelectTab(PlumbTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: PlumbTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val interactionSource = rememberPressInteractionSource()
    val tint by animateColorAsState(
        targetValue = if (selected) c.brand else c.inkSecondary,
        animationSpec = PlumbMotion.microSpec(),
        label = "dock_tab_tint"
    )

    val highlight by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = PlumbMotion.standardSpec(),
        label = "dock_highlight"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = PlumbMotion.standardSpec(),
        label = "dock_icon_scale"
    )

    Column(
        modifier = modifier
            .plumbPressScale(interactionSource, pressedScale = 0.95f)
            .clip(PlumbRadius.ControlShape)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = PlumbSpace.Xs)
            .testTag("dock_tab_${tab.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        Box(
            modifier = Modifier.size(width = 44.dp, height = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        alpha = highlight
                        scaleX = 0.72f + 0.28f * highlight
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.brand.copy(alpha = 0.14f))
            )
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = stringResource(tab.labelRes),
                tint = tint,
                modifier = Modifier.size(PlumbIcon.Md)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Text(
            text = stringResource(tab.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun PlumbCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = PlumbRadius.Card,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = PlumbTheme.colors
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val interactionSource = rememberPressInteractionSource()
    val effectiveSurface = when {
        backgroundColor == null -> if (c.isGlassSurface) c.glassSurface else c.surface
        c.isGlassSurface && (backgroundColor == c.surface || backgroundColor == c.bg) -> c.glassSurface
        c.isGlassSurface && backgroundColor == c.field -> c.glassField
        c.isGlassSurface && backgroundColor == c.noteBg -> c.glassNoteBg
        else -> backgroundColor
    }
    val cardModifier = if (onClick != null) {
        modifier.plumbPressScale(interactionSource, pressedScale = 0.985f)
    } else {
        modifier
    }
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = onClick
        )
    } else {
        Modifier
    }
    PlumbGlassSurfaceBox(
        modifier = cardModifier,
        shape = shape,
        cornerRadius = cornerRadius,
        surfaceColor = effectiveSurface,
        borderColor = borderColor,
        useScreenBackdrop = false,
        drawShadow = true,
        drawTopHighlight = true,
        drawBorder = true,
        clickableModifier = clickMod
    ) {
        Column(content = content)
    }
}

@Composable
fun PlumbBanner(
    isWarn: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable RowScopeContent.() -> Unit
) {
    val c = PlumbTheme.colors
    val bg = when {
        isWarn -> if (c.isGlassSurface) c.warnBg.copy(alpha = 0.84f) else c.warnBg
        else -> if (c.isGlassSurface) c.glassNoteBg else c.noteBg
    }
    val border = if (isWarn) c.warnLine else c.noteLine

    PlumbGlassSurfaceBox(
        modifier = modifier.fillMaxWidth(),
        shape = PlumbRadius.CardShape,
        cornerRadius = PlumbRadius.Card,
        surfaceColor = bg,
        borderColor = border,
        useScreenBackdrop = false,
        drawShadow = c.isGlassSurface,
        drawTopHighlight = true,
        drawBorder = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PlumbSpace.Md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RowScopeContent(this).content()
        }
    }
}

class RowScopeContent(val rowScope: androidx.compose.foundation.layout.RowScope)

@Composable
fun CategoryDot(
    category: String,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(plumbCategoryColor(category))
    )
}

fun formatMoneyDisplay(
    amount: Double,
    currencySymbol: String = "₹",
    privacyBlur: Boolean = false,
    signedPrefix: String = ""
): String {
    val effectivePrefix = when {
        signedPrefix.isNotEmpty() -> signedPrefix
        amount < 0.0 -> "−"
        else -> ""
    }
    if (privacyBlur) return "$effectivePrefix$currencySymbol••••"
    val useIndian = currencySymbol == "₹" || currencySymbol.equals("INR", ignoreCase = true)
    return "$effectivePrefix$currencySymbol${FinTrackViewModel.formatAmount(abs(amount), useIndianGrouping = useIndian)}"
}

@Composable
fun PrivacyAmountText(
    amount: Double,
    privacyBlur: Boolean,
    style: TextStyle,
    color: Color,
    currencySymbol: String = "₹",
    signedPrefix: String = "",
    modifier: Modifier = Modifier
) {
    val formatted = remember(amount, currencySymbol, privacyBlur, signedPrefix) {
        formatMoneyDisplay(
            amount = amount,
            currencySymbol = currencySymbol,
            privacyBlur = privacyBlur,
            signedPrefix = signedPrefix
        )
    }
    Text(
        text = formatted,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** Category iconography gives the ledger a scannable, non-color-only visual signal. */
@Composable
private fun PlumbTransactionBadge(category: String, type: EntryType) {
    val c = PlumbTheme.colors
    val tint = plumbCategoryColor(category)
    val icon = remember(category, type) {
        when {
            type == EntryType.TRANSFER -> Icons.Outlined.SwapHoriz
            category.equals("housing", true) -> Icons.Outlined.Home
            category.equals("groceries", true) || category.equals("grocery", true) -> Icons.Outlined.ShoppingCart
            category.equals("food out", true) -> Icons.Outlined.Restaurant
            category.equals("transport", true) -> Icons.Outlined.DirectionsCar
            category.equals("bills", true) -> Icons.Outlined.Receipt
            category.equals("health", true) -> Icons.Outlined.FavoriteBorder
            category.equals("shopping", true) -> Icons.Outlined.ShoppingBag
            category.equals("fun", true) -> Icons.Outlined.SportsEsports
            category.equals("education", true) -> Icons.Outlined.School
            category.equals("salary", true) || category.equals("freelance", true) -> Icons.Outlined.WorkOutline
            category.equals("gift", true) -> Icons.Outlined.CardGiftcard
            type == EntryType.INCOME -> Icons.Outlined.Payments
            else -> Icons.Outlined.AccountBalanceWallet
        }
    }
    Box(
        modifier = Modifier.size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.15f))
            .border(1.dp, tint.copy(alpha = 0.20f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(19.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlumbTransactionRow(
    transaction: Transaction,
    privacyBlur: Boolean,
    onEdit: () -> Unit,
    onToggleTaxDeductible: () -> Unit,
    onRequestDelete: () -> Unit,
    currencySymbol: String = "₹",
    showDateInSubtitle: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onMarkClaimed: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val type = transaction.entryType()
    val resolvedTax = transaction.resolvedTaxTag()
    val reimb = transaction.reimbStatus.orEmpty()
    var menuExpanded by remember { mutableStateOf(false) }

    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEdit()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onRequestDelete()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.30f }
    )

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("txn_swipe_${transaction.id}"),
        backgroundContent = {
            val direction = swipeState.dismissDirection
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> c.noteBg
                SwipeToDismissBoxValue.EndToStart -> c.bad.copy(alpha = 0.14f)
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val alignment = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit_transaction),
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.brand
                        )
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.bad
                        )
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_transaction),
                            tint = c.bad,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                    }
                }
            }
        }
    ) {
        val rowBg = if (swipeState.dismissDirection == SwipeToDismissBoxValue.Settled) {
            Color.Transparent
        } else {
            c.surface
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBg)
        ) {
            val rowInteraction = rememberPressInteractionSource()
            val sub = remember(
                transaction.category,
                transaction.paymentMethod,
                transaction.dateLabel,
                transaction.timeLabel,
                showDateInSubtitle
            ) {
                buildString {
                    append(transaction.category)
                    append(" · ")
                    append(transaction.paymentMethod)
                    append(" · ")
                    append(if (showDateInSubtitle) transaction.dateLabel else transaction.timeLabel)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .plumbPressScale(rowInteraction, pressedScale = 0.985f)
                    .clickable(
                        interactionSource = rowInteraction,
                        indication = LocalIndication.current,
                        onClick = {
                            if (selectionMode && onToggleSelect != null) onToggleSelect() else onEdit()
                        }
                    )
                    .padding(vertical = PlumbSpace.Sm)
                    .testTag("txn_row_${transaction.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode && onToggleSelect != null) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(checkedColor = c.brand),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                } else {
                    PlumbTransactionBadge(category = transaction.category, type = type)
                    Spacer(modifier = Modifier.width(PlumbSpace.Sm))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.merchant,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (resolvedTax != null || reimb.isNotBlank() || transaction.recurring || type == EntryType.TRANSFER) {
                        Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
                        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                            if (resolvedTax != null) {
                                PlumbTinyBadge(
                                    text = resolvedTax,
                                    bg = c.noteBg,
                                    border = c.noteLine,
                                    fg = c.brand
                                )
                            }
                            if (reimb.equals("pending", true)) {
                                PlumbTinyBadge(
                                    text = "Claim pending",
                                    bg = c.warnBg,
                                    border = c.warnLine,
                                    fg = c.warn
                                )
                            } else if (reimb.equals("claimed", true)) {
                                PlumbTinyBadge(
                                    text = "Claimed",
                                    bg = c.noteBg,
                                    border = c.noteLine,
                                    fg = c.good
                                )
                            }
                            if (transaction.recurring) {
                                PlumbTinyBadge(
                                    text = "Recurring",
                                    bg = c.surface,
                                    border = c.line,
                                    fg = c.inkSecondary
                                )
                            }
                            if (type == EntryType.TRANSFER) {
                                PlumbTinyBadge(
                                    text = "Transfer",
                                    bg = c.surface,
                                    border = c.lineStrong.copy(alpha = 0.45f),
                                    fg = c.inkSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(PlumbSpace.Xs))

                val prefix = when (type) {
                    EntryType.INCOME -> "+"
                    EntryType.EXPENSE -> "−"
                    EntryType.TRANSFER -> ""
                }
                val amountColor = when (type) {
                    EntryType.INCOME -> c.good
                    EntryType.TRANSFER -> c.inkSecondary
                    EntryType.EXPENSE -> c.ink
                }

                PrivacyAmountText(
                    amount = transaction.amount,
                    currencySymbol = currencySymbol,
                    privacyBlur = privacyBlur,
                    signedPrefix = prefix,
                    style = MaterialTheme.typography.titleSmall,
                    color = amountColor
                )

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("txn_menu_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_transaction_actions),
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = if (c.isGlassSurface) c.glassSheet else c.surface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_edit_transaction),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.ink
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = c.brand,
                                    modifier = Modifier.size(PlumbIcon.Sm)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (transaction.taxDeductible) {
                                        stringResource(R.string.action_remove_tax_tag)
                                    } else {
                                        stringResource(R.string.action_mark_tax_deductible)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.ink
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = c.brand,
                                    modifier = Modifier.size(PlumbIcon.Sm)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleTaxDeductible()
                            }
                        )
                        if (reimb.equals("pending", true) && onMarkClaimed != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Mark claim as claimed",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.good
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMarkClaimed()
                                }
                            )
                        }
                        HorizontalDivider(color = c.line)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_delete_transaction),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.bad
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = c.bad,
                                    modifier = Modifier.size(PlumbIcon.Sm)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }
            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
        }
    }
}

@Composable
fun PlumbTinyBadge(
    text: String,
    bg: Color,
    border: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .clip(PlumbRadius.PillShape)
            .background(bg)
            .border(BorderStroke(PlumbDimens.Border, border), PlumbRadius.PillShape)
            .padding(horizontal = PlumbSpace.Xs, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = fg
        )
    }
}
