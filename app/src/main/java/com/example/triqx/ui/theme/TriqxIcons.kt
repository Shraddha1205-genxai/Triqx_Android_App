package com.example.triqx.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.composables.icons.lucide.R as LucideR

/**
 * The app's icon set: Lucide (rounded strokes, soft corners) from the
 * `com.composables:icons-lucide-android` library. Use these everywhere instead of
 * material-icons so every screen has the same soft line style.
 *
 * Names follow the Material icon they replaced, so call sites read the same
 * (`TriqxIcons.Add`, `TriqxIcons.Delete`). Each getter is @Composable because the
 * vectors come from the library's drawable resources.
 */
object TriqxIcons {

    // Actions
    val Add: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_plus)
    val Edit: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_pencil)
    val Delete: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_trash_2)
    val DeleteOutline: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_trash_2)
    val DeleteSweep: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_brush_cleaning)
    val Close: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_x)
    val Clear: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_x)
    val Check: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_check)
    val Search: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_search)
    val Refresh: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_refresh_cw)
    val ContentCopy: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_copy)
    val Send: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_send)
    val SendHorizontal: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_send_horizontal)
    val Reply: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_reply)
    val Logout: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_log_out)
    val Backspace: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_delete)
    val OpenInNew: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_external_link)
    val Tune: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_sliders_horizontal)
    val Snooze: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_alarm_clock)
    val DoNotDisturbOn: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_circle_minus)

    // Navigation
    val ArrowBack: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_arrow_left)
    val ChevronRight: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_chevron_right)
    val KeyboardArrowUp: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_chevron_up)
    val KeyboardArrowDown: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_chevron_down)
    val ArrowDropDown: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_chevron_down)
    val Menu: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_equal)
    val MoreVert: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_ellipsis_vertical)

    // Status
    val CheckCircle: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_circle_check)
    val TaskAlt: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_circle_check)
    val Info: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_info)
    val Warning: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_triangle_alert)
    val ErrorOutline: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_circle_alert)
    val Lock: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_lock)
    val Star: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_star)
    val History: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_history)
    val Schedule: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_clock)
    val BatteryChargingFull: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_battery_charging)

    // Communication
    val Email: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_mail)
    val Phone: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_phone)
    val Call: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_phone)
    val Contacts: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_contact)
    val Person: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_user)
    val Forum: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_messages_square)
    val ChatBubbleOutline: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_message_circle)
    val Notifications: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_bell)
    val NotificationsActive: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_bell_ring)

    // Topics / categories
    val AutoAwesome: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_sparkles)
    val SmartToy: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_bot)
    val Apps: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_layout_grid)
    val Grid3x3: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_grid_3x3)
    val Category: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_shapes)
    val CheckBox: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_square_check)
    val Settings: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_settings)
    val BugReport: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_bug)
    val Work: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_briefcase)
    val Shield: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_shield)
    val Payments: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_banknote)
    val HealthAndSafety: ImageVector @Composable get() = lucide(LucideR.drawable.lucide_ic_heart_pulse)

    @Composable
    private fun lucide(id: Int): ImageVector = ImageVector.vectorResource(id)
}
