package one.only.player.core.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import one.only.player.core.model.DesignSystem
import one.only.player.core.ui.designsystem.LocalDesignSystem

// Nav3 宿主，条目内容由注册表提供；预测性返回按设计系统复刻上游行为
@Composable
fun AppNavHost(
    backStack: NavBackStack<NavKey>,
    modifier: Modifier = Modifier,
    entryContent: @Composable (NavKey) -> Unit,
) {
    val entryDecorators: List<NavEntryDecorator<NavKey>> = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
    )
    val entries = rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators = entryDecorators,
    ) { key ->
        NavEntry(key) { entryContent(key) }
    }
    val onBack = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
    when (LocalDesignSystem.current) {
        // COUI 上游 PredictiveBackNavDisplay 的 BackMotionScene 在软渲染下重组不收敛，
        // 改用其 CHATGPT 共享轴规格在 AndroidX 宿主上复刻（310ms 平移 + 210/100ms 淡入淡出）
        DesignSystem.COUI -> NavDisplay(
            entries = entries,
            modifier = modifier,
            onBack = onBack,
            popTransitionSpec = couiPopTransitionSpec,
            predictivePopTransitionSpec = couiPredictivePopTransitionSpec,
        )
        // MIUIX 上游为自有导航类型无法直连，预测规格按 HyperOS 缩放观感在 AndroidX 宿主上近似复刻
        DesignSystem.MIUIX -> NavDisplay(
            entries = entries,
            modifier = modifier,
            onBack = onBack,
            popTransitionSpec = miuixPopTransitionSpec,
            predictivePopTransitionSpec = miuixPredictivePopTransitionSpec,
        )
        DesignSystem.MATERIAL3 -> NavDisplay(
            entries = entries,
            modifier = modifier,
            onBack = onBack,
            popTransitionSpec = material3PopTransitionSpec,
            predictivePopTransitionSpec = material3PredictivePopTransitionSpec,
        )
    }
}

private val miuixPopTransitionSpec: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>) -> ContentTransform = {
    (scaleIn(initialScale = 0.92f, animationSpec = tween(300)) + fadeIn(animationSpec = tween(200))) togetherWith
        (scaleOut(targetScale = 0.92f, animationSpec = tween(300)) + fadeOut(animationSpec = tween(200)))
}

// 预测性回退规格与普通弹出同形：跟手进度由 NavDisplay 按回退事件驱动
private val miuixPredictivePopTransitionSpec: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>.(Int) -> ContentTransform = { _ ->
    (scaleIn(initialScale = 0.92f, animationSpec = tween(300)) + fadeIn(animationSpec = tween(200))) togetherWith
        (scaleOut(targetScale = 0.92f, animationSpec = tween(300)) + fadeOut(animationSpec = tween(200)))
}

// M3 默认预测缩放连续回退时会层层堆积在中央，改用平移淡入淡出的共享轴规格
private fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>.material3SlideFadeTransform(): ContentTransform = (slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(300)) + fadeIn(animationSpec = tween(210, delayMillis = 100))) togetherWith
    (slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(300)) + fadeOut(animationSpec = tween(100)))

private val material3PopTransitionSpec: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>) -> ContentTransform = { scope ->
    scope.material3SlideFadeTransform()
}

private val material3PredictivePopTransitionSpec: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>.(Int) -> ContentTransform = { _ ->
    material3SlideFadeTransform()
}

private val couiFastOutSlowIn = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1.0f)
private val couiLinearOutSlowIn = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, 0.2f, 1.0f)
private val couiFastOutLinearIn = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1.0f)

private fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>.couiSharedAxisTransform(): ContentTransform = (
    slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(310, easing = couiFastOutSlowIn)) +
        fadeIn(animationSpec = tween(210, delayMillis = 100, easing = couiLinearOutSlowIn))
    ) togetherWith
    (
        slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(310, easing = couiFastOutSlowIn)) +
            fadeOut(animationSpec = tween(100, easing = couiFastOutLinearIn))
        )

private val couiPopTransitionSpec: (androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>) -> ContentTransform = { scope ->
    scope.couiSharedAxisTransform()
}

private val couiPredictivePopTransitionSpec: androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation3.scene.Scene<NavKey>>.(Int) -> ContentTransform = { _ ->
    couiSharedAxisTransform()
}
