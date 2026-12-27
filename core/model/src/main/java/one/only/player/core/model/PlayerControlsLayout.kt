package one.only.player.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlayerControlsLayout {
    CLASSIC,
    CENTERED_MINIMAL,
}

val PlayerControlsLayout.isCentered: Boolean
    get() = this != PlayerControlsLayout.CLASSIC

@Serializable
enum class CenteredBottomTimeStyle {
    STACKED,
    INLINE,
    SEEKBAR_SIDES,
}

@Serializable
enum class CenteredBufferingStyle {
    OUTER_RING,
    REPLACE_ICON,
}
