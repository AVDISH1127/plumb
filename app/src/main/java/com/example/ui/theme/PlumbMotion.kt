package com.example.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.provider.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import com.example.ui.components.PlumbTab
import kotlinx.coroutines.delay

/**
 * Single motion token system for Plumb: one curve pair and one duration ramp used
 * across every screen transition, list animation, chart reveal, and press response.
 */
object PlumbMotion {
    // Curves: Material 3 emphasized decelerate for enter/settle, crisp accelerate for exit
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val ExitEasing: Easing = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)

    // Unified duration tokens (ms)
    const val MicroMs: Int = 110
    const val FastMs: Int = 180
    const val MediumMs: Int = 260
    const val ChartMs: Int = 620
    const val StaggerStepMs: Int = 32
    const val MaxStaggerIndex: Int = 6

    // Reusable animation specs
    fun <T> standardSpec(durationMillis: Int = MediumMs): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = StandardEasing)

    fun <T> fastSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = FastMs, easing = StandardEasing)

    fun <T> microSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = MicroMs, easing = StandardEasing)

    val chartRevealSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = ChartMs, easing = StandardEasing)

    val listPlacementSpec: FiniteAnimationSpec<IntOffset> = spring(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioNoBouncy
    )

    val listFadeInSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = FastMs, easing = StandardEasing)

    val listFadeOutSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = MicroMs, easing = ExitEasing)

    /**
     * Standard fade-through transition for top-level tab switches and root state changes.
     */
    fun fadeThroughTransform(): ContentTransform =
        (fadeIn(tween(durationMillis = MediumMs, delayMillis = 40, easing = StandardEasing)) +
            scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(durationMillis = MediumMs, delayMillis = 40, easing = StandardEasing)
            )) togetherWith
            fadeOut(tween(durationMillis = FastMs, easing = ExitEasing))

    /**
     * Container-style enter/exit transition for full-screen overlays (e.g., From SMS).
     */
    fun subScreenEnter(): EnterTransition =
        fadeIn(tween(durationMillis = MediumMs, easing = StandardEasing)) +
            slideInVertically(
                initialOffsetY = { (it * 0.06f).toInt() },
                animationSpec = tween(durationMillis = MediumMs, easing = StandardEasing)
            ) +
            scaleIn(
                initialScale = 0.98f,
                animationSpec = tween(durationMillis = MediumMs, easing = StandardEasing)
            )

    fun subScreenExit(): ExitTransition =
        fadeOut(tween(durationMillis = FastMs, easing = ExitEasing)) +
            slideOutVertically(
                targetOffsetY = { (it * 0.04f).toInt() },
                animationSpec = tween(durationMillis = FastMs, easing = ExitEasing)
            ) +
            scaleOut(
                targetScale = 0.985f,
                animationSpec = tween(durationMillis = FastMs, easing = ExitEasing)
            )
}

/**
 * Immediate frame-1 tactile press scale using GPU graphicsLayer (zero layout thrash).
 * Pair with clickable(interactionSource = interactionSource) so touch-down reacts in 1 frame.
 */
fun Modifier.plumbPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.975f,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = PlumbMotion.microSpec(),
        label = "plumb_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Animates a chart, ring, or bar reveal from 0f -> 1f strictly ONCE on first appearance.
 * Survives recomposition and configuration changes without replaying.
 */
@Composable
fun rememberOnceChartProgress(key: Any = Unit): State<Float> {
    var hasAnimated by rememberSaveable(key) { mutableStateOf(false) }
    val anim = remember(key) { Animatable(if (hasAnimated) 1f else 0f) }

    LaunchedEffect(key) {
        if (!hasAnimated) {
            anim.animateTo(1f, animationSpec = PlumbMotion.chartRevealSpec)
            hasAnimated = true
        }
    }
    return anim.asState()
}

/**
 * Coordinates a one-time staggered fade-and-rise on initial screen load only.
 * Once the entrance wave completes (or after rotation), items appear immediately at rest.
 */
@Stable
class PlumbInitialRevealState(initiallyComplete: Boolean) {
    var completed by mutableStateOf(initiallyComplete)
}

@Composable
fun rememberInitialListReveal(key: Any): PlumbInitialRevealState {
    var alreadyDone by rememberSaveable(key) { mutableStateOf(false) }
    val state = remember(key) { PlumbInitialRevealState(initiallyComplete = alreadyDone) }

    LaunchedEffect(key) {
        if (!alreadyDone) {
            // Mark wave complete after the capped stagger window finishes so scrolling never replays
            delay((PlumbMotion.MaxStaggerIndex * PlumbMotion.StaggerStepMs + PlumbMotion.MediumMs).toLong())
            alreadyDone = true
            state.completed = true
        }
    }
    return state
}

/**
 * GPU-only staggered fade + subtle rise on first load (no layout padding/offset animation).
 */
fun Modifier.plumbStaggeredEnter(
    index: Int,
    revealState: PlumbInitialRevealState
): Modifier = composed {
    if (revealState.completed || index > PlumbMotion.MaxStaggerIndex) {
        return@composed this
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (index > 0) {
            delay((index * PlumbMotion.StaggerStepMs).toLong())
        }
        progress.animateTo(1f, animationSpec = PlumbMotion.standardSpec(PlumbMotion.MediumMs))
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 20f
    }
}

/**
 * Predictable, saveable bottom-tab navigation stack.
 * Guarantees system back steps exactly one level up to the tab the user came from,
 * while keeping OVERVIEW anchored as the root tab and preventing unbounded growth.
 */
@Stable
class PlumbTabBackStack(initialHistory: List<PlumbTab> = listOf(PlumbTab.OVERVIEW)) {
    private var _history by mutableStateOf(
        initialHistory.ifEmpty { listOf(PlumbTab.OVERVIEW) }
    )

    val history: List<PlumbTab> get() = _history
    val currentTab: PlumbTab get() = _history.last()
    val canPopBack: Boolean get() = _history.size > 1

    fun navigateTo(tab: PlumbTab) {
        if (tab == currentTab) return
        if (tab == PlumbTab.OVERVIEW) {
            // Returning to root Overview resets to root so back from Overview exits cleanly
            _history = listOf(PlumbTab.OVERVIEW)
            return
        }
        val deduplicated = _history.filterNot { it == tab }
        _history = (deduplicated + tab).takeLast(PlumbTab.entries.size)
    }

    /**
     * Pops one level up. Returns true if a tab was popped, false if already at root.
     */
    fun popBack(): Boolean {
        if (_history.size <= 1) return false
        _history = _history.dropLast(1)
        return true
    }

    companion object {
        val Saver: Saver<PlumbTabBackStack, List<String>> = Saver(
            save = { stack -> stack.history.map { it.name } },
            restore = { savedNames ->
                val tabs = savedNames.mapNotNull { name ->
                    PlumbTab.entries.firstOrNull { it.name == name }
                }.ifEmpty { listOf(PlumbTab.OVERVIEW) }
                PlumbTabBackStack(tabs)
            }
        )
    }
}

@Composable
fun rememberPlumbTabBackStack(): PlumbTabBackStack =
    rememberSaveable(saver = PlumbTabBackStack.Saver) {
        PlumbTabBackStack()
    }

@Composable
fun rememberPressInteractionSource(): MutableInteractionSource =
    remember { MutableInteractionSource() }

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalPlumbSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
private val LocalPlumbAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Provides shared-element transition scopes down to tab screens without leaking
 * ExperimentalSharedTransitionApi into individual screen signatures.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ProvidePlumbSharedTransitionScopes(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalPlumbSharedTransitionScope provides sharedTransitionScope,
        LocalPlumbAnimatedVisibilityScope provides animatedVisibilityScope,
        content = content
    )
}

/**
 * Attaches shared bounds using Plumb's unified motion curve when inside a SharedTransitionLayout,
 * and safely no-ops in standalone previews or unit tests.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.plumbSharedBounds(
    key: String,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    val sharedScope = LocalPlumbSharedTransitionScope.current
    val visScope = LocalPlumbAnimatedVisibilityScope.current
    if (sharedScope == null || visScope == null) {
        this
    } else {
        with(sharedScope) {
            this@composed.sharedBounds(
                sharedContentState = rememberSharedContentState(key = key),
                animatedVisibilityScope = visScope,
                boundsTransform = { _, _ -> PlumbMotion.standardSpec() }
            )
        }
    }
}

/**
 * Optional override for reduced-motion mode (used by tests and previews).
 * When null, [rememberPlumbReducedMotion] reads the system ANIMATOR_DURATION_SCALE setting.
 */
val LocalPlumbReducedMotion = compositionLocalOf<Boolean?> { null }

@Composable
fun ProvidePlumbReducedMotion(
    reduced: Boolean,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalPlumbReducedMotion provides reduced, content = content)
}

/**
 * Returns true when the user has disabled system animations (animator duration scale == 0f)
 * or when overridden via [ProvidePlumbReducedMotion].
 */
@Composable
fun rememberPlumbReducedMotion(): Boolean {
    val override = LocalPlumbReducedMotion.current
    if (override != null) return override
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}
