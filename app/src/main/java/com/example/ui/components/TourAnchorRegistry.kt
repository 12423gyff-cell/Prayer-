package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

object TourAnchorIds {
    const val HOME_WELCOME_BANNER = "tour_home_welcome_banner"
    const val HOME_NEXT_PRAYER = "tour_home_next_prayer"
    const val HOME_QUICK_TOOLS = "tour_home_quick_tools"
    const val HOME_TODAY_PRAYERS = "tour_home_today_prayers"
    const val NAV_MY_LIST = "tour_nav_my_list"
    const val MY_LIST_HEADER = "tour_my_list_header"
    const val NAV_LIBRARY = "tour_nav_library"
    const val LIBRARY_SEARCH = "tour_library_search"
    const val NAV_SETTINGS = "tour_nav_settings"
    const val SETTINGS_ADHAN = "tour_settings_adhan"
    const val SETTINGS_VOICE_REMINDERS = "tour_settings_voice_reminders"
    const val SETTINGS_HEALTH = "tour_settings_health"
}

@Stable
class TourAnchorRegistry {
    private val _bounds = mutableStateMapOf<String, Rect>()

    fun updateBounds(id: String, rect: Rect) {
        if (rect.width > 1f && rect.height > 1f) {
            _bounds[id] = rect
        }
    }

    fun getBounds(id: String): Rect? = _bounds[id]

    fun clear() {
        _bounds.clear()
    }
}

val LocalTourAnchorRegistry = staticCompositionLocalOf<TourAnchorRegistry?> { null }

@Composable
fun Modifier.tourAnchor(anchorId: String): Modifier {
    val registry = LocalTourAnchorRegistry.current ?: return this
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            registry.updateBounds(anchorId, coords.boundsInRoot())
        }
    }
}
