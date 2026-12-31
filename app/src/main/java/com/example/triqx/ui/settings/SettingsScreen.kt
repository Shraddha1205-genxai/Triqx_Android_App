package com.example.triqx.ui.settings

import com.example.triqx.ui.theme.TriqxIcons
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.app.NotificationManagerCompat
import com.example.triqx.service.TriqxNotificationListenerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.example.triqx.data.local.EmailAccountEntity
import com.example.triqx.data.local.ThemeMode
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.ui.components.M3ExpressivePillTabSwitcher
import com.example.triqx.ui.components.TriqxCard
import com.example.triqx.ui.profile.EditProfileDialog
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.PixelAvatarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToAboutYou: () -> Unit,
    onNavigateToActivity: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val userProfile by viewModel.userProfile.collectAsState()
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var managingAccount by remember { mutableStateOf<EmailAccountEntity?>(null) }

    val defaultReplyCount by viewModel.defaultReplyCount.collectAsState()
    val isTesting by viewModel.isTesting.collectAsState()
    val testResult by viewModel.testResult.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val showDebugMenu by viewModel.showDebugMenu.collectAsState()
    val gmailAccounts by viewModel.gmailAccounts.collectAsState()
    val outlookAccounts by viewModel.outlookAccounts.collectAsState()
    val authStatus by viewModel.authStatus.collectAsState()

    var isPreparingProvider by remember { mutableStateOf<EmailProvider?>(null) }

    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            if (data != null) {
                viewModel.handleGoogleAuthResult(data)
            }
        }
    }

    val outlookAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data != null) {
            viewModel.handleOutlookAuthResult(data)
        }
    }

    val systemStatus = rememberSystemStatus()
    val appVersion = remember { readAppVersion(context) }

    val connectGmail: () -> Unit = {
        isPreparingProvider = EmailProvider.GMAIL
        viewModel.prepareGoogleAuthIntent(
            onReady = { intent ->
                isPreparingProvider = null
                try {
                    googleAuthLauncher.launch(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            },
            onError = { isPreparingProvider = null }
        )
    }
    val connectOutlook: () -> Unit = {
        isPreparingProvider = EmailProvider.OUTLOOK
        viewModel.prepareOutlookAuthIntent(
            onReady = { intent ->
                isPreparingProvider = null
                try {
                    outlookAuthLauncher.launch(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            },
            onError = { isPreparingProvider = null }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .statusBarsPadding()
        ) {
            // Header: Pixel-identical alignment with HomeScreen and PriorityFiltersScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSmall),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.SpacingStandard)
                    .padding(top = Dimens.SpacingSmall)
                    .padding(bottom = Dimens.SpacingExtraLarge),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
            ) {
                // Warning banner when the core permission is missing
                if (!systemStatus.notificationAccess) {
                    StatusBanner(
                        icon = TriqxIcons.Warning,
                        text = "Triqx can't see your notifications, so nothing new will show up here.",
                        isError = true,
                        actionLabel = "Turn on",
                        onAction = { openNotificationAccessSettings(context) }
                    )
                }

                // Profile
                userProfile?.let { profile ->
                    val avatarColors = remember(profile.fullName) {
                        PixelAvatarColors.getColorsForName(profile.fullName.ifBlank { "User" })
                    }
                    TriqxCard(
                        onClick = { showEditProfileDialog = true },
                        contentPadding = PaddingValues(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingStandard)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(avatarColors.first)
                            ) {
                                Text(
                                    text = profile.initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = avatarColors.second
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.fullName.ifBlank { "Your profile" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val details = listOf(profile.professionalDetails, profile.primaryPhone)
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ·  ")
                                    .ifBlank { "Add your details so replies sound like you" }
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = TriqxIcons.ChevronRight,
                                contentDescription = "Edit profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Permissions: what Triqx needs from Android to work reliably
                SettingsGroup(title = "Permissions") {
                    SettingsRow(
                        icon = TriqxIcons.Notifications,
                        title = "Notification access",
                        subtitle = if (systemStatus.notificationAccess) "On · Triqx can read and reply to messages"
                        else "Off · needed to read and reply to messages",
                        iconContainer = if (systemStatus.notificationAccess) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        iconTint = if (systemStatus.notificationAccess) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                        onClick = { openNotificationAccessSettings(context) },
                        trailing = {
                            if (systemStatus.notificationAccess) StatusPill("On")
                            else RowAction("Turn on") { openNotificationAccessSettings(context) }
                        }
                    )
                    RowDivider()
                    SettingsRow(
                        icon = TriqxIcons.BatteryChargingFull,
                        title = "Background activity",
                        subtitle = if (systemStatus.unrestrictedBattery) "Unrestricted · alerts and reminders arrive on time"
                        else "Restricted · Android may delay alerts. Set battery to Unrestricted",
                        onClick = { openAppDetailsSettings(context) },
                        trailing = {
                            if (systemStatus.unrestrictedBattery) StatusPill("On")
                            else RowAction("Fix") { openAppDetailsSettings(context) }
                        }
                    )
                }

                // AI replies
                SettingsGroup(title = "AI replies") {
                    SettingsRow(
                        icon = TriqxIcons.AutoAwesome,
                        title = "Smart replies",
                        subtitle = "$defaultReplyCount ${if (defaultReplyCount == 1) "suggestion" else "suggestions"} per message",
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { showAiConfigDialog = true },
                        trailing = { Chevron() }
                    )
                    RowDivider()
                    SettingsRow(
                        icon = TriqxIcons.Person,
                        title = "What Triqx knows about you",
                        subtitle = "Used to make replies sound like you",
                        onClick = onNavigateToAboutYou,
                        trailing = { Chevron() }
                    )
                }

                // Activity
                SettingsGroup(title = "Activity") {
                    SettingsRow(
                        icon = TriqxIcons.History,
                        title = "Recent activity",
                        subtitle = "Tasks and replies from the last 30 days",
                        onClick = onNavigateToActivity,
                        trailing = { Chevron() }
                    )
                }

                // Email accounts
                SettingsGroup(
                    title = "Email accounts",
                    description = "Connect an account to send email replies directly from Triqx."
                ) {
                    EmailProviderRows(
                        providerName = "Gmail",
                        accounts = gmailAccounts,
                        iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        isPreparing = isPreparingProvider == EmailProvider.GMAIL,
                        onConnect = connectGmail,
                        onManage = { managingAccount = it }
                    )
                    RowDivider()
                    EmailProviderRows(
                        providerName = "Outlook",
                        accounts = outlookAccounts,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        isPreparing = isPreparingProvider == EmailProvider.OUTLOOK,
                        onConnect = connectOutlook,
                        onManage = { managingAccount = it }
                    )
                }

                authStatus?.let { status ->
                    val isError = status.startsWith("Error")
                    StatusBanner(
                        icon = if (isError) TriqxIcons.ErrorOutline else TriqxIcons.CheckCircle,
                        text = status,
                        isError = isError,
                        onDismiss = { viewModel.clearAuthStatus() }
                    )
                }

                // Appearance
                SettingsGroup(title = "Appearance", description = "Automatic follows your phone.") {
                    M3ExpressivePillTabSwitcher(
                        tabs = ThemeMode.entries,
                        selectedTab = themeMode,
                        onTabSelected = { viewModel.setThemeMode(it) },
                        tabLabel = { it.name },
                        modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingSmall)
                    )
                }

                // Advanced
                SettingsGroup(title = "Advanced") {
                    SettingsRow(
                        icon = TriqxIcons.BugReport,
                        title = "Debug tab",
                        subtitle = "Show developer diagnostics and logs",
                        iconContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { viewModel.setShowDebugMenu(!showDebugMenu) },
                        trailing = {
                            Switch(
                                checked = showDebugMenu,
                                onCheckedChange = { viewModel.setShowDebugMenu(it) }
                            )
                        }
                    )
                }

                // Sign out
                TriqxCard(contentPadding = PaddingValues(vertical = Dimens.SpacingMicro)) {
                    SettingsRow(
                        icon = TriqxIcons.Logout,
                        title = "Sign out",
                        titleColor = MaterialTheme.colorScheme.error,
                        iconContainer = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                        onClick = { showLogoutConfirmDialog = true }
                    )
                }

                Text(
                    text = "Triqx ${appVersion.orEmpty()}".trim(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }

    // AI Configuration Dialog (Backend Service)
    if (showAiConfigDialog) {
        AiSmartReplyConfigDialog(
            defaultReplyCount = defaultReplyCount,
            isTesting = isTesting,
            testResult = testResult,
            onTestConnection = { viewModel.testBackendConnection() },
            onSaveReplyCount = { count ->
                viewModel.saveDefaultReplyCount(count)
                showAiConfigDialog = false
            },
            onDismiss = { showAiConfigDialog = false }
        )
    }

    // Manage Connected Email Account Dialog
    managingAccount?.let { account ->
        ManageEmailAccountDialog(
            account = account,
            onSaveDisplayName = { name ->
                viewModel.updateDisplayName(account.emailAddress, name)
                managingAccount = null
            },
            onDisconnect = {
                viewModel.disconnectAccount(account.emailAddress)
                managingAccount = null
            },
            onDismiss = { managingAccount = null }
        )
    }

    // Edit Profile Dialog
    if (showEditProfileDialog && userProfile != null) {
        EditProfileDialog(
            userProfile = userProfile!!,
            onDismiss = { showEditProfileDialog = false },
            onSave = { updated ->
                viewModel.updateUserProfile(updated)
                showEditProfileDialog = false
            }
        )
    }

    // Sign Out Confirmation Dialog
    if (showLogoutConfirmDialog) {
        SignOutConfirmDialog(
            onConfirm = {
                showLogoutConfirmDialog = false
                viewModel.logout()
                onLogout()
            },
            onDismiss = { showLogoutConfirmDialog = false }
        )
    }
}

// ─── System status ───────────────────────────────────────────────────────────

/** Android-level state Triqx depends on, re-read while Settings is open. */
private data class SystemStatus(
    val notificationAccess: Boolean,
    val unrestrictedBattery: Boolean
)

private fun readSystemStatus(context: Context): SystemStatus {
    val notificationAccess = NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
    val unrestrictedBattery = context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true
    return SystemStatus(notificationAccess, unrestrictedBattery)
}

/**
 * Status that refreshes every couple of seconds, so it updates as soon as the user comes
 * back from Android's settings screen. The reads are system calls, so they run off the main
 * thread; the first frame assumes "all good" so the warning banner never flashes on open.
 */
@Composable
private fun rememberSystemStatus(): SystemStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(SystemStatus(notificationAccess = true, unrestrictedBattery = true)) }
    LaunchedEffect(Unit) {
        while (true) {
            status = withContext(Dispatchers.IO) { readSystemStatus(context) }
            delay(1_500L)
        }
    }
    return status
}

/** Opens Triqx's own notification-access toggle, falling back to the full list. */
internal fun openNotificationAccessSettings(context: Context) {
    val component = ComponentName(context, TriqxNotificationListenerService::class.java)
    val direct = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
    try {
        context.startActivity(direct)
    } catch (_: Exception) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

/** Opens Triqx's App info page, where Android keeps the battery usage setting. */
private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun readAppVersion(context: Context): String? = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
} catch (_: Exception) {
    null
}

// ─── Building blocks ─────────────────────────────────────────────────────────

/** Section title (and optional one-line description) above a card of rows. */
@Composable
private fun SettingsGroup(
    title: String,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)) {
        Column(modifier = Modifier.padding(horizontal = Dimens.SpacingMicro)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TriqxCard(contentPadding = PaddingValues(vertical = Dimens.SpacingMicro)) {
            content()
        }
    }
}

/** The one row layout used on this screen, in the activity list and on the Today card: icon tile, title, subtitle, trailing control. */
@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    iconContainer: Color = MaterialTheme.colorScheme.secondaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    iconContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingMedium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
    ) {
        Surface(
            modifier = Modifier.size(RowIconSize),
            shape = Dimens.SquircleShape,
            color = iconContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (iconContent != null) {
                    iconContent()
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(Dimens.IconSizeMedium)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

private val RowIconSize = 40.dp

/** Divider inset to line up with the row text, not the icon. */
@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = Dimens.SpacingStandard + RowIconSize + Dimens.SpacingMedium),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
internal fun Chevron() {
    Icon(
        imageVector = TriqxIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Small "On" pill for a setting that is already in a good state. */
@Composable
private fun StatusPill(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpacingSmall + 2.dp, vertical = Dimens.SpacingMicro),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)
        ) {
            Icon(
                TriqxIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/** Compact tonal button used as a row's trailing action ("Turn on", "Connect"). */
@Composable
private fun RowAction(label: String, isLoading: Boolean = false, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = !isLoading,
        contentPadding = PaddingValues(horizontal = Dimens.SpacingStandard),
        modifier = Modifier.height(36.dp),
        shape = CircleShape
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        } else {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Inline message card: warnings (error colours) or confirmations, with an optional action or close. */
@Composable
private fun StatusBanner(
    icon: ImageVector,
    text: String,
    isError: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val container = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Surface(shape = Dimens.CardShape, color = container, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(
                start = Dimens.SpacingStandard,
                end = Dimens.SpacingSmall,
                top = Dimens.SpacingMedium,
                bottom = Dimens.SpacingMedium
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(Dimens.IconSizeMedium))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = content,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = content, fontWeight = FontWeight.Bold)
                }
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        TriqxIcons.Close,
                        contentDescription = "Dismiss",
                        tint = content,
                        modifier = Modifier.size(Dimens.IconSizeSmall)
                    )
                }
            }
        }
    }
}

// ─── Email accounts ──────────────────────────────────────────────────────────

/**
 * Rows for one email provider: a "Connect" row when nothing is connected, otherwise one
 * row per account plus an "Add another" row.
 */
@Composable
private fun EmailProviderRows(
    providerName: String,
    accounts: List<EmailAccountEntity>,
    iconContainer: Color,
    iconTint: Color,
    isPreparing: Boolean,
    onConnect: () -> Unit,
    onManage: (EmailAccountEntity) -> Unit
) {
    if (accounts.isEmpty()) {
        SettingsRow(
            icon = TriqxIcons.Email,
            title = providerName,
            subtitle = "Not connected",
            iconContainer = iconContainer,
            iconTint = iconTint,
            onClick = onConnect,
            enabled = !isPreparing,
            trailing = { RowAction("Connect", isLoading = isPreparing, onClick = onConnect) }
        )
        return
    }

    accounts.forEachIndexed { index, account ->
        if (index > 0) RowDivider()
        SettingsRow(
            icon = TriqxIcons.Email,
            title = account.displayName?.takeIf { it.isNotBlank() } ?: account.emailAddress,
            subtitle = if (!account.displayName.isNullOrBlank()) "${account.emailAddress} · $providerName"
            else "$providerName · Connected",
            iconContainer = iconContainer,
            iconTint = iconTint,
            onClick = { onManage(account) },
            trailing = { Chevron() }
        )
    }
    RowDivider()
    SettingsRow(
        icon = TriqxIcons.Add,
        title = "Add another $providerName account",
        titleColor = MaterialTheme.colorScheme.primary,
        iconContainer = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconTint = MaterialTheme.colorScheme.primary,
        onClick = onConnect,
        enabled = !isPreparing,
        iconContent = if (isPreparing) {
            {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.IconSizeSmall),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else null
    )
}
