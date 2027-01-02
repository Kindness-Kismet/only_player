package one.only.player.feature.player

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object PlayerDebugCommandBridge {
    const val ACTION_BACK = "back"
    const val ACTION_ROTATE = "rotate"
    const val ACTION_TOGGLE_AMBIENCE = "toggle_ambience"
    const val ACTION_TOGGLE_MIRROR = "toggle_mirror"
    const val ACTION_SHOW_CONTROLS = "show_controls"
    const val ACTION_HIDE_CONTROLS = "hide_controls"
    const val ACTION_BUFFERING_PREVIEW = "buffering_preview"
    const val ACTION_SHOW_PLAYLIST = "show_playlist"
    const val ACTION_SHOW_SPEED = "show_speed"
    const val ACTION_SHOW_AUDIO = "show_audio"
    const val ACTION_SHOW_SUBTITLE = "show_subtitle"
    const val ACTION_SHOW_SUBTITLE_STYLE = "show_subtitle_style"
    const val ACTION_SUBTITLE_SAVE = "subtitle.save"
    const val ACTION_LOCK = "lock"
    const val ACTION_UNLOCK = "unlock"
    const val ACTION_TOGGLE_LOCK = "toggle_lock"
    const val ACTION_CYCLE_SCALE = "cycle_scale"
    const val ACTION_SHOW_SCALE = "show_scale"
    const val ACTION_SHOW_DECODER = "show_decoder"
    const val ACTION_SHOW_VIDEO_FILTERS = "show_video_filters"
    const val ACTION_SHOW_AUDIO_EQUALIZER = "show_audio_equalizer"
    const val ACTION_PIP = "pip"
    const val ACTION_SCREENSHOT = "screenshot"
    const val ACTION_BACKGROUND = "background"
    const val ACTION_SHOW_SLEEP_TIMER = "show_sleep_timer"
    const val ACTION_SHOW_MARKS = "show_marks"
    const val ACTION_SHOW_CHAPTERS = "show_chapters"
    const val ACTION_CHAPTER_SWIPE_NEXT = "chapter.swipe_next"
    const val ACTION_CHAPTER_SWIPE_PREVIOUS = "chapter.swipe_previous"
    const val ACTION_MARK_ADD = "mark.add"
    const val ACTION_MARK_LIST = "mark.list"
    const val ACTION_MARK_SEEK = "mark.seek"
    const val ACTION_MARK_DELETE = "mark.delete"
    const val ACTION_SHOW_MENU = "show_menu"
    const val ACTION_MENU_BACK = "menu_back"
    const val ACTION_STRESS_PAN_ZOOM = "stress_pan_zoom"
    const val ACTION_PANEL_RESIZE = "panel_resize"
    const val ACTION_PANEL_MOVE = "panel_move"
    const val ACTION_PANEL_STATE = "panel_state"
    const val ACTION_SHOW_CAST = "show_cast"
    const val ACTION_CAST_CONNECT = "cast.connect"
    const val ACTION_CAST_DISCONNECT = "cast.disconnect"
    const val ACTION_CAST_STATE = "cast.state"
    const val ACTION_CAST_VOLUME = "cast.volume"
    const val ACTION_AB_LOOP_ENABLE = "ab_loop.enable"
    const val ACTION_AB_LOOP_DISABLE = "ab_loop.disable"
    const val ACTION_AB_LOOP_SET = "ab_loop.set"
    const val ACTION_AB_LOOP_STATE = "ab_loop.state"
    const val ACTION_AB_LOOP_COLLAPSE = "ab_loop.collapse"
    const val ACTION_SHOW_SMART_SKIP = "show_smart_skip"
    const val ACTION_SMART_SKIP_STATE = "smart_skip.state"
    const val ACTION_SMART_SKIP_SET_FOLDER = "smart_skip.set_folder"
    const val ACTION_SMART_SKIP_UNDO = "smart_skip.undo"
    const val ACTION_SMART_SKIP_SET_SESSION = "smart_skip.set_session"

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var registeredHandler: RegisteredHandler? = null

    fun setHandler(handler: (String, Bundle?) -> Boolean): String {
        val token = UUID.randomUUID().toString()
        registeredHandler = RegisteredHandler(token, handler)
        return token
    }

    fun clearHandler(token: String) {
        if (registeredHandler?.token == token) {
            registeredHandler = null
        }
    }

    fun dispatch(action: String, extras: Bundle? = null): Boolean {
        val currentHandler = registeredHandler?.handler ?: return false
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return currentHandler(action, extras)
        }

        val latch = CountDownLatch(1)
        val isExpired = AtomicBoolean(false)
        var result = false
        mainHandler.post {
            if (!isExpired.get()) {
                result = runCatching { currentHandler(action, extras) }.getOrDefault(false)
            }
            latch.countDown()
        }
        if (!latch.await(2, TimeUnit.SECONDS)) {
            isExpired.set(true)
        }
        return result
    }

    private data class RegisteredHandler(
        val token: String,
        val handler: (String, Bundle?) -> Boolean,
    )
}
