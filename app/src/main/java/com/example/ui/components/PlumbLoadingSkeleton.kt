package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.rememberPlumbReducedMotion

/**
 * Shimmer skeleton matching the exact Plumb Overview geometry so no blank frames or
 * jumping spinners appear while the ledger loads.
 */
@Composable
fun PlumbDashboardSkeleton(
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val reducedMotion = rememberPlumbReducedMotion()
    val pulseAlpha = if (reducedMotion) {
        0.65f
    } else {
        val infinite = rememberInfiniteTransition(label = "plumb_skeleton_shimmer")
        val anim by infinite.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "plumb_skeleton_alpha"
        )
        anim
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = PlumbDimens.MaxContentWidth)
            .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Xs)
            .testTag("dashboard_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Md)
    ) {
        PlumbFinanceLoader(
            variant = PlumbLoaderVariant.RUPEE_COIN,
            size = PlumbLoaderSize.Compact,
            statusLabel = "Loading your ledger…",
            inlineHorizontal = true
        )

        // 1. Hero Net Balance skeleton card
        PlumbCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PlumbSpace.Md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    SkeletonBar(width = 88.dp, height = 14.dp, alpha = pulseAlpha)
                    SkeletonBar(width = 168.dp, height = 34.dp, alpha = pulseAlpha)
                    SkeletonBar(width = 112.dp, height = 12.dp, alpha = pulseAlpha)
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer { alpha = pulseAlpha }
                        .clip(CircleShape)
                        .background(c.track)
                )
            }
        }

        // 2. Two-cell Income & Spend skeleton card
        PlumbCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PlumbSpace.Md),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    SkeletonBar(width = 56.dp, height = 12.dp, alpha = pulseAlpha)
                    SkeletonBar(width = 96.dp, height = 20.dp, alpha = pulseAlpha)
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(36.dp)
                        .background(c.line)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    SkeletonBar(width = 52.dp, height = 12.dp, alpha = pulseAlpha)
                    SkeletonBar(width = 96.dp, height = 20.dp, alpha = pulseAlpha)
                }
            }
        }

        // 3. Secondary 3-tile stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            repeat(3) {
                PlumbCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(PlumbSpace.Sm),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        SkeletonBar(width = 58.dp, height = 10.dp, alpha = pulseAlpha)
                        SkeletonBar(width = 48.dp, height = 16.dp, alpha = pulseAlpha)
                    }
                }
            }
        }

        // 4. Recent entries list skeleton
        Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
        SkeletonBar(width = 124.dp, height = 18.dp, alpha = pulseAlpha)
        PlumbCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PlumbSpace.Md),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Md)
            ) {
                repeat(4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .clip(CircleShape)
                                    .background(c.track)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SkeletonBar(width = 128.dp, height = 14.dp, alpha = pulseAlpha)
                                SkeletonBar(width = 92.dp, height = 11.dp, alpha = pulseAlpha)
                            }
                        }
                        SkeletonBar(width = 64.dp, height = 15.dp, alpha = pulseAlpha)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonBar(
    width: Dp,
    height: Dp,
    alpha: Float
) {
    val c = PlumbTheme.colors
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer { this.alpha = alpha }
            .clip(PlumbRadius.SmallShape)
            .background(c.track)
    )
}
