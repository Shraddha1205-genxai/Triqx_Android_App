package com.example.triqx.ui.auth

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.triqx.ui.apps.AppSelectionRow
import com.example.triqx.ui.apps.AppViewModel
import com.example.triqx.ui.apps.isMessagingPackage
import com.example.triqx.ui.components.M3ExpressiveButton
import com.example.triqx.ui.components.TriqxCard
import com.example.triqx.ui.contacts.ContactViewModel
import com.example.triqx.ui.contacts.rememberContactPicker
import com.example.triqx.ui.priority.groupShape
import com.example.triqx.ui.settings.Chevron
import com.example.triqx.ui.settings.SettingsRow
import com.example.triqx.ui.settings.openNotificationAccessSettings
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

private enum class Step(val title: String, val description: String) {
    Access("Let Triqx see your notifications", "This is how Triqx finds the messages that need you."),
    Apps("Which apps matter?", "Triqx watches these apps for you. You can change this in Filters."),
    People(
        "Who should never be missed?",
        "Messages from these people always reach you in Triqx, whichever app they use."
    )
}

private fun hasNotificationAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

/** Three short steps for new users, after their profile: notification access, apps and people. */
@Composable
fun FirstStartScreen(
    appViewModel: AppViewModel,
    contactViewModel: ContactViewModel,
    onFinish: () -> Unit
) {
    var step by rememberSaveable { mutableStateOf(Step.Access) }
    BackHandler(enabled = step != Step.Access) { step = Step.entries[step.ordinal - 1] }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = Dimens.SpacingExtraLarge)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.SpacingStandard)
                .semantics { contentDescription = "Step ${step.ordinal + 1} of ${Step.entries.size}" }
        ) {
            Step.entries.forEach {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (it <= step) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                )
            }
        }
        when (step) {
            Step.Access -> AccessStep(onNext = { step = Step.Apps })
            Step.Apps -> AppsStep(appViewModel, onNext = { step = Step.People })
            Step.People -> PeopleStep(contactViewModel, onFinish)
        }
    }
}

@Composable
private fun ColumnScope.AccessStep(onNext: () -> Unit) {
    val context = LocalContext.current
    var accessOn by remember { mutableStateOf(hasNotificationAccess(context)) }
    var settingsOpened by rememberSaveable { mutableStateOf(false) }

    // Checked each time the user comes back to this page
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            accessOn = hasNotificationAccess(context)
            if (settingsOpened && accessOn) onNext()
            settingsOpened = false
        }
    }

    LazyColumn(modifier = Modifier.weight(1f)) {
        item { StepHeader(TriqxIcons.Notifications, Step.Access) }
        item {
            TriqxCard(contentPadding = PaddingValues(vertical = Dimens.SpacingMicro)) {
                SettingsRow(TriqxIcons.Tune, "Only the apps and people you pick", "Everything else is ignored.")
                SettingsRow(TriqxIcons.Send, "You press send", "Triqx suggests replies. It never sends one by itself.")
                SettingsRow(
                    TriqxIcons.Lock,
                    "Your chats are saved on this phone",
                    "Recent messages go to the AI only to write replies and find tasks."
                )
            }
        }
    }
    if (accessOn) {
        StepButtons(main = "Continue", onMain = onNext)
    } else {
        StepButtons(
            main = "Turn on access",
            onMain = {
                settingsOpened = true
                openNotificationAccessSettings(context)
            },
            quiet = "Do this later",
            onQuiet = onNext
        )
    }
}

@Composable
private fun ColumnScope.AppsStep(viewModel: AppViewModel, onNext: () -> Unit) {
    val apps by viewModel.allApps.collectAsState()
    val isLoading by viewModel.isLoadingApps.collectAsState()
    val saved by viewModel.savedImportantApps.collectAsState()
    var picked by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadInstalledAppsIfNeeded() }

    // What was saved before (after going back) stays ticked until the user changes something
    val selected = picked ?: saved.map { it.packageName }
    val (messaging, others) = remember(apps) { apps.partition { isMessagingPackage(it.packageName) } }
    val shown = if (showAll) messaging + others else messaging

    LazyColumn(modifier = Modifier.weight(1f)) {
        item { StepHeader(TriqxIcons.Apps, Step.Apps) }
        if (isLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(Dimens.SpacingHuge), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        itemsIndexed(shown, key = { _, app -> app.packageName }) { index, app ->
            val isSelected = app.packageName in selected
            Box(
                Modifier
                    .padding(top = if (index == 0) 0.dp else 2.dp)
                    .clip(groupShape(index, shown.size))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                AppSelectionRow(
                    app = app,
                    isSelected = isSelected,
                    onToggle = {
                        picked = if (isSelected) selected - app.packageName else selected + app.packageName
                    },
                    showPackageName = false
                )
            }
        }
    }
    StepButtons(
        main = when (selected.size) {
            0 -> "Continue"
            1 -> "Continue with 1 app"
            else -> "Continue with ${selected.size} apps"
        },
        onMain = {
            viewModel.saveSelectedApps(selected.toSet(), apps)
            onNext()
        },
        quiet = if (showAll) "Show fewer apps" else "See all apps",
        onQuiet = { showAll = !showAll }
    )
}

@Composable
private fun ColumnScope.PeopleStep(viewModel: ContactViewModel, onFinish: () -> Unit) {
    val people by viewModel.priorityContacts.collectAsState()
    val pickContact = rememberContactPicker(viewModel)

    LazyColumn(modifier = Modifier.weight(1f)) {
        item { StepHeader(TriqxIcons.Person, Step.People) }
        item {
            TriqxCard(contentPadding = PaddingValues(vertical = Dimens.SpacingMicro)) {
                people.forEach { person ->
                    SettingsRow(
                        icon = TriqxIcons.Person,
                        title = person.displayName,
                        subtitle = person.primaryPhone.ifBlank { person.primaryEmail.orEmpty() }
                    )
                }
                SettingsRow(
                    icon = TriqxIcons.Add,
                    title = "Add from contacts",
                    onClick = pickContact,
                    trailing = { Chevron() }
                )
            }
        }
    }
    StepButtons(main = "Finish", onMain = onFinish, quiet = "Skip for now", onQuiet = onFinish)
}

@Composable
private fun StepHeader(icon: ImageVector, step: Step) {
    Column(modifier = Modifier.padding(top = Dimens.SpacingStandard, bottom = Dimens.SpacingExtraLarge)) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = Dimens.CardShape,
            color = MaterialTheme.colorScheme.primary
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        Spacer(Modifier.height(Dimens.SpacingLarge))
        Text(
            text = step.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(Dimens.SpacingSmall))
        Text(
            text = step.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StepButtons(main: String, onMain: () -> Unit, quiet: String? = null, onQuiet: () -> Unit = {}) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.SpacingSmall)
    ) {
        M3ExpressiveButton(text = main, onClick = onMain, modifier = Modifier.fillMaxWidth())
        if (quiet != null) {
            TextButton(onClick = onQuiet) { Text(quiet) }
        }
    }
}
