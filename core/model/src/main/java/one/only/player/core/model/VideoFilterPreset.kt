package one.only.player.core.model

import kotlinx.serialization.Serializable

// 内置画面滤镜预设只提供参数，名称留给 UI 层本地化
enum class VideoFilterBuiltInPreset(
    val brightness: Float = PlayerPreferences.DEFAULT_VIDEO_BRIGHTNESS,
    val contrast: Float = PlayerPreferences.DEFAULT_VIDEO_CONTRAST,
    val saturation: Float = PlayerPreferences.DEFAULT_VIDEO_SATURATION,
    val hue: Float = PlayerPreferences.DEFAULT_VIDEO_HUE,
    val gamma: Float = PlayerPreferences.DEFAULT_VIDEO_GAMMA,
    val sharpening: Float = PlayerPreferences.DEFAULT_VIDEO_SHARPENING,
) {
    ORIGINAL,
    CINEMA(
        brightness = -0.02f,
        contrast = 0.14f,
        saturation = 8f,
        gamma = 0.94f,
        sharpening = 0.10f,
    ),
    VIVID(
        brightness = 0.03f,
        contrast = 0.12f,
        saturation = 28f,
        gamma = 1.05f,
        sharpening = 0.15f,
    ),
    SOFT(
        brightness = 0.03f,
        contrast = -0.10f,
        saturation = -12f,
        gamma = 1.04f,
    ),
    NIGHT_VIEW(
        brightness = 0.06f,
        contrast = -0.04f,
        saturation = -6f,
        gamma = 1.25f,
        sharpening = 0.08f,
    ),
    CLEAR_SHARP(
        brightness = 0.02f,
        contrast = 0.08f,
        saturation = 4f,
        sharpening = 0.35f,
    ),
    BLACK_AND_WHITE(
        contrast = 0.18f,
        saturation = -100f,
        sharpening = 0.10f,
    ),
    VINTAGE(
        brightness = -0.02f,
        contrast = 0.08f,
        saturation = -24f,
        hue = -8f,
        gamma = 0.92f,
    ),
}

@Serializable
data class VideoFilterPreset(
    val id: Long = 0L,
    val name: String,
    val brightness: Float = PlayerPreferences.DEFAULT_VIDEO_BRIGHTNESS,
    val contrast: Float = PlayerPreferences.DEFAULT_VIDEO_CONTRAST,
    val saturation: Float = PlayerPreferences.DEFAULT_VIDEO_SATURATION,
    val hue: Float = PlayerPreferences.DEFAULT_VIDEO_HUE,
    val gamma: Float = PlayerPreferences.DEFAULT_VIDEO_GAMMA,
    val sharpening: Float = PlayerPreferences.DEFAULT_VIDEO_SHARPENING,
)

fun PlayerPreferences.withVideoFilterBuiltInPresetApplied(preset: VideoFilterBuiltInPreset): PlayerPreferences = withVideoFilterPresetApplied(
    VideoFilterPreset(
        name = preset.name,
        brightness = preset.brightness,
        contrast = preset.contrast,
        saturation = preset.saturation,
        hue = preset.hue,
        gamma = preset.gamma,
        sharpening = preset.sharpening,
    ),
)

fun PlayerPreferences.isVideoFilterPresetSelected(preset: VideoFilterBuiltInPreset): Boolean = shouldApplyVideoFilters &&
    videoBrightness == preset.brightness &&
    videoContrast == preset.contrast &&
    videoSaturation == preset.saturation &&
    videoHue == preset.hue &&
    videoGamma == preset.gamma &&
    videoSharpening == preset.sharpening

fun PlayerPreferences.isVideoFilterPresetSelected(preset: VideoFilterPreset): Boolean = shouldApplyVideoFilters &&
    videoBrightness == preset.brightness &&
    videoContrast == preset.contrast &&
    videoSaturation == preset.saturation &&
    videoHue == preset.hue &&
    videoGamma == preset.gamma &&
    videoSharpening == preset.sharpening
