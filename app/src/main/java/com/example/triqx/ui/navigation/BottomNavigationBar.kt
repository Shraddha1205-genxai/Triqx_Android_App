package com.example.triqx.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.triqx.ui.components.FilledLucideIcon
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState

/** Height of the bar itself, above the system navigation inset. Screens use it to float content above the bar. */
val TriqxBottomBarHeight = 56.dp
private val BarHeight = TriqxBottomBarHeight
private val ItemTouchSize = 48.dp
private val IconSize = 26.dp

/**
 * Compact, icon-only bottom bar: no labels and no pill indicator. Every tab shows its Lucide
 * icon: filled in the strongest text colour when selected, as a grey outline otherwise.
 * It has no top divider, so a docked search bar above it reads as part of the same panel. Each icon
 * still carries its title as the accessibility label.
 */
@Composable
fun TriqxBottomNavigationBar(
    navController: NavController,
    showDebug: Boolean = false,
    modifier: Modifier = Modifier
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentBaseRoute = currentRoute?.substringBefore('?')
    val startRoute = navController.graph.findStartDestination().route ?: "home"
    val items = remember(showDebug) { BottomNavItem.getItems(showDebug) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(BarHeight)
                .padding(horizontal = 24.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = currentBaseRoute == item.route
                NavIcon(
                    item = item,
                    selected = selected,
                    onClick = {
                        if (currentBaseRoute != item.route) {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = (item.route != startRoute)
                                }
                                launchSingleTop = true
                                restoreState = (item.route != startRoute)
                            }
                        } else if (item.route == startRoute) {
                            navController.popBackStack(startRoute, inclusive = false)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun NavIcon(item: BottomNavItem, selected: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        animationSpec = tween(durationMillis = 200),
        label = "navIconTint"
    )

    Box(
        modifier = Modifier
            .size(ItemTouchSize)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // Same Lucide icon in both states: filled when selected, outline otherwise.
        if (selected) {
            FilledLucideIcon(
                iconRes = item.iconRes,
                color = tint,
                contentDescription = item.title,
                modifier = Modifier.size(IconSize)
            )
        } else {
            Icon(
                imageVector = ImageVector.vectorResource(item.iconRes),
                contentDescription = item.title,
                tint = tint,
                modifier = Modifier.size(IconSize)
            )
        }
    }
}
