package com.example.triqx.ui.navigation

import androidx.annotation.DrawableRes
import com.composables.icons.lucide.R as LucideR

/**
 * A bottom-bar tab. Every tab uses its Lucide icon (soft rounded strokes) in both states;
 * the bar marks the selected tab by colour.
 */
sealed class BottomNavItem(
    val route: String,
    val title: String,
    @param:DrawableRes val iconRes: Int
) {
    object Home : BottomNavItem(
        route = "home",
        title = "Home",
        iconRes = LucideR.drawable.lucide_ic_message_circle
    )

    object Priority : BottomNavItem(
        route = "priority",
        title = "Priority",
        iconRes = LucideR.drawable.lucide_ic_square_check
    )

    object Filters : BottomNavItem(
        route = "filters",
        title = "Filters",
        iconRes = LucideR.drawable.lucide_ic_shapes
    )

    object Contacts : BottomNavItem(
        route = "contacts",
        title = "Contacts",
        iconRes = LucideR.drawable.lucide_ic_contact
    )

    object Apps : BottomNavItem(
        route = "apps",
        title = "Apps",
        iconRes = LucideR.drawable.lucide_ic_layout_grid
    )

    object Debug : BottomNavItem(
        route = "debug",
        title = "Debug",
        iconRes = LucideR.drawable.lucide_ic_bug
    )

    object Settings : BottomNavItem(
        route = "settings",
        title = "Settings",
        iconRes = LucideR.drawable.lucide_ic_settings
    )

    companion object {
        fun getItems(showDebug: Boolean = false): List<BottomNavItem> {
            return if (showDebug) {
                listOf(Home, Priority, Filters, Debug, Settings)
            } else {
                listOf(Home, Priority, Filters, Settings)
            }
        }
    }
}
