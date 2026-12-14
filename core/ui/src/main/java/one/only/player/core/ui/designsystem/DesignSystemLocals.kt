package one.only.player.core.ui.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.model.Material3TopBarStyle

val LocalDesignSystem = staticCompositionLocalOf { DesignSystem.MIUIX }

val LocalCouiMaterialStyle = staticCompositionLocalOf { CouiMaterialStyle.BLUR }

val LocalMaterial3TopBarStyle = staticCompositionLocalOf { Material3TopBarStyle.SMALL }

val LocalMaterial3NavigationBarStyle = staticCompositionLocalOf { Material3NavigationBarStyle.STANDARD }
