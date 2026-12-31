package com.example.triqx.ui.filters

import com.example.triqx.ui.theme.TriqxIcons
import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.triqx.data.local.ContactEntity
import com.example.triqx.ui.apps.AppInfo
import com.example.triqx.ui.apps.AppViewModel
import com.example.triqx.ui.apps.GoogleAppCard
import com.example.triqx.ui.components.ChoiceRow
import com.example.triqx.ui.components.ConfirmSheet
import com.example.triqx.ui.components.DockedSearchBar
import com.example.triqx.ui.components.HeaderActions
import com.example.triqx.ui.components.M3ExpressivePillTabSwitcher
import com.example.triqx.ui.components.NoResults
import com.example.triqx.ui.components.PageTitle
import com.example.triqx.ui.components.TriqxHeader
import com.example.triqx.ui.components.TriqxSheet
import com.example.triqx.ui.components.dockedSearchBarClearance
import com.example.triqx.ui.components.triqxHeaderClearance
import com.example.triqx.ui.contacts.ContactViewModel
import com.example.triqx.ui.contacts.GoogleContactCard
import com.example.triqx.ui.contacts.rememberContactPicker
import com.example.triqx.ui.theme.Dimens

enum class FilterTab(val title: String) {
    APPS("Apps"),
    CONTACTS("Contacts")
}

/** Keeps the end of a list clear of the floating add button. */
private val AddButtonClearance = 64.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PriorityFiltersScreen(
    appViewModel: AppViewModel,
    contactViewModel: ContactViewModel,
    initialTab: String = "apps",
    onNavigateToAppSelection: () -> Unit,
    onNavigateToContactDetail: (Int) -> Unit,
    /** Null adds a new contact. */
    onNavigateToContactForm: (Int?) -> Unit,
    header: HeaderActions
) {
    var selectedTab by remember {
        mutableStateOf(
            if (initialTab.equals("contacts", ignoreCase = true)) FilterTab.CONTACTS else FilterTab.APPS
        )
    }

    // Starts empty again on every tab
    var searchQuery by remember(selectedTab) { mutableStateOf("") }

    // Apps State
    val apps by appViewModel.savedImportantApps.collectAsState()
    // Saved with the text typed in its sheet, so after a rotation both come back for the same app
    var editingPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var appToRemove by remember { mutableStateOf<AppInfo?>(null) }

    val distinctApps = remember(apps) {
        apps.distinctBy { it.packageName }
    }

    // Contacts State
    val contacts by contactViewModel.priorityContacts.collectAsState()
    var showAddChoiceSheet by remember { mutableStateOf(false) }
    var contactToRemove by remember { mutableStateOf<ContactEntity?>(null) }

    val shownApps = remember(distinctApps, searchQuery) {
        distinctApps.filter { it.appName.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val shownContacts = remember(contacts, searchQuery) { contacts.filter { contactMatches(it, searchQuery) } }
    val canSearch = if (selectedTab == FilterTab.APPS) apps.isNotEmpty() else contacts.isNotEmpty()

    val pickContact = rememberContactPicker(contactViewModel)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            // Above the search bar
            Box(Modifier.padding(bottom = if (canSearch) Dimens.SearchBarHeight + Dimens.SpacingSmall else 0.dp)) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == FilterTab.APPS) {
                            onNavigateToAppSelection()
                        } else {
                            showAddChoiceSheet = true
                        }
                    },
                    shape = Dimens.CardShape,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(150))
                        },
                        label = "fabIconAnim"
                    ) { tab ->
                        Icon(
                            imageVector = TriqxIcons.Add,
                            contentDescription = if (tab == FilterTab.APPS) "Add Important App" else "Add Priority Contact",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .padding(top = triqxHeaderClearance())
        ) {
            PageTitle("Priority Filters", modifier = Modifier.padding(horizontal = Dimens.SpacingStandard))

            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

            // Pill Shaped Tab Switcher (Material 3 Expressive Style)
            M3ExpressivePillTabSwitcher(
                tabs = FilterTab.values().toList(),
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
                tabLabel = { it.title },
                tabBadgeCount = { tab ->
                    if (tab == FilterTab.APPS) distinctApps.size else contacts.size
                },
                modifier = Modifier.padding(horizontal = Dimens.SpacingStandard)
            )

            Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

            // Tab Content with Animated Transition
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (targetState.ordinal > initialState.ordinal) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "tabContentTransition"
            ) { currentTab ->
                when (currentTab) {
                    FilterTab.APPS -> {
                        if (apps.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 24.dp)
                                    .offset(y = (-16).dp)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.size(72.dp),
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                TriqxIcons.Apps,
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Dimens.SpacingStandard))

                                    Text(
                                        text = "No Apps Added",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
                                    Text(
                                        text = "Add apps to prioritize notifications.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = Dimens.SpacingStandard),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(Dimens.SpacingLarge))
                                    Button(
                                        onClick = onNavigateToAppSelection,
                                        shape = Dimens.SquircleShape,
                                        modifier = Modifier.height(46.dp)
                                    ) {
                                        Icon(TriqxIcons.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Add Apps", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = Dimens.SpacingNano,
                                    bottom = dockedSearchBarClearance() + AddButtonClearance
                                )
                            ) {
                                if (shownApps.isEmpty()) item { NoResults(searchQuery) }
                                items(shownApps, key = { it.packageName }) { app ->
                                    GoogleAppCard(
                                        appName = app.appName,
                                        packageName = app.packageName,
                                        prompt = app.prompt,
                                        replyStyle = app.replyStyle,
                                        onEditPrompt = { editingPackage = app.packageName },
                                        onDelete = { appToRemove = app }
                                    )
                                }
                            }
                        }
                    }

                    FilterTab.CONTACTS -> {
                        if (contacts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 24.dp)
                                    .offset(y = (-16).dp)
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.size(72.dp),
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                TriqxIcons.Contacts,
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Dimens.SpacingStandard))

                                    Text(
                                        text = "No Contacts",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
                                    Text(
                                        text = "Add contacts you want prioritized.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = Dimens.SpacingStandard),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(Dimens.SpacingLarge))
                                    Button(
                                        onClick = { showAddChoiceSheet = true },
                                        shape = Dimens.SquircleShape,
                                        modifier = Modifier.height(46.dp)
                                    ) {
                                        Icon(TriqxIcons.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Add Contact", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = Dimens.SpacingNano,
                                    bottom = dockedSearchBarClearance() + AddButtonClearance
                                )
                            ) {
                                if (shownContacts.isEmpty()) item { NoResults(searchQuery) }
                                items(shownContacts, key = { it.id }) { contact ->
                                    GoogleContactCard(
                                        contact = contact,
                                        onClick = { onNavigateToContactDetail(contact.id) },
                                        onEdit = { onNavigateToContactForm(contact.id) },
                                        onDelete = { contactToRemove = contact }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canSearch) {
            DockedSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = if (selectedTab == FilterTab.APPS) "Search your apps" else "Search by name or number"
            )
        }

        TriqxHeader(actions = header)
      }
    }

    appToRemove?.let { app ->
        ConfirmSheet(
            title = "Remove ${app.appName}?",
            text = "Its reply style and instructions are deleted too.",
            confirmText = "Remove",
            onConfirm = { appViewModel.toggleImportant(app) },
            onDismiss = { appToRemove = null }
        )
    }

    contactToRemove?.let { contact ->
        ConfirmSheet(
            title = "Remove ${contact.displayName}?",
            text = "They will no longer be a priority contact. Your phone's address book is not changed.",
            confirmText = "Remove",
            onConfirm = { contactViewModel.removeContact(contact) },
            onDismiss = { contactToRemove = null }
        )
    }

    distinctApps.find { it.packageName == editingPackage }?.let { app ->
        AppReplySheet(
            app = app,
            onSave = { prompt, replyStyle ->
                appViewModel.updateAppConfig(app.packageName, prompt, replyStyle)
                editingPackage = null
            },
            onDismiss = { editingPackage = null }
        )
    }

    if (showAddChoiceSheet) {
        TriqxSheet(
            title = "Add a contact",
            subtitle = "Messages from this person always reach you in Triqx.",
            onDismiss = { showAddChoiceSheet = false }
        ) {
            Column {
                ChoiceRow(TriqxIcons.Contacts, "Choose from your contacts", "Pick someone from your phone's address book") {
                    showAddChoiceSheet = false
                    pickContact()
                }
                ChoiceRow(TriqxIcons.Edit, "Enter the details yourself", "Name, phone numbers, emails and notes") {
                    showAddChoiceSheet = false
                    onNavigateToContactForm(null)
                }
            }
        }
    }
}
