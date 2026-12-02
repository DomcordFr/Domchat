package me.lucid.domchat.ui.pages.setting

import me.lucid.domchat.ui.theme.appFieldColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.unit.sp
import me.lucid.domchat.data.datastore.FontSource
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.modifier.progressiveEdgeBlur
import me.lucid.domchat.ui.motion.EntranceDirection
import me.lucid.domchat.ui.motion.LocalMotionPolicy
import me.lucid.domchat.ui.motion.entrance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Warning
import me.lucid.domchat.R
import me.lucid.domchat.Screen
import me.lucid.domchat.data.datastore.isNotConfigured
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.context.LocalNavController
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.utils.openUrl
import org.koin.androidx.compose.koinViewModel

private data class SettingNavItem(
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val iconDrawableRes: Int? = null,
    val target: Screen,
    val keywords: List<String> = emptyList()
)

@Composable
fun SettingPage(
    vm: SettingVM = koinViewModel(),
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navController = LocalNavController.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lazyListState = rememberLazyListState()
    val haptics = rememberPremiumHaptics()
    val motionPolicy = LocalMotionPolicy.current
    val context = LocalContext.current
    var hasPlayedEntrance by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val mainItemPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

    val enableJanitorHub = me.lucid.domchat.ui.context.LocalDisplaySetting.current.enableJanitorHub
    val allSettings = remember(enableJanitorHub) {
        listOfNotNull(
            // Roleplay & Characters
            SettingNavItem(
                title = "Personas",
                subtitle = "Manage user identities, avatars, pronouns and descriptions",
                category = "Roleplay & Characters",
                icon = Icons.Rounded.Person,
                target = Screen.SettingPersonas,
                keywords = listOf("user", "persona", "profile", "identity", "avatar", "pronouns")
            ),
            if (enableJanitorHub) {
                SettingNavItem(
                    title = "JanitorAI Hub",
                    subtitle = "Browse trending characters, search, and import into your character hub",
                    category = "Roleplay & Characters",
                    icon = Icons.Rounded.AutoStories,
                    iconDrawableRes = R.drawable.janitorai_logo,
                    target = Screen.SettingJanitor(),
                    keywords = listOf("janitor", "character", "bot", "card", "hub", "trending", "search", "import")
                )
            } else null,
            SettingNavItem(
                title = "Character Hub",
                subtitle = "Browse, import, and manage roleplay character cards",
                category = "Roleplay & Characters",
                icon = Icons.Rounded.Group,
                target = Screen.CharacterHub,
                keywords = listOf("bot", "character", "card", "tavern", "janitor", "ai")
            ),
            SettingNavItem(
                title = "Lorebooks & World Info",
                subtitle = "Dynamic memory triggers, world entries, and keywords",
                category = "Roleplay & Characters",
                icon = Icons.Rounded.AutoStories,
                target = Screen.SettingLorebooks,
                keywords = listOf("lorebook", "world", "info", "memory", "keywords", "triggers")
            ),
            SettingNavItem(
                title = "Text Styling & Dialogue Rules",
                subtitle = "Colors for speech, actions, thoughts, and narration",
                category = "Roleplay & Characters",
                icon = Icons.Rounded.Palette,
                target = Screen.SettingRpOptimizations,
                keywords = listOf("text", "style", "color", "dialogue", "thought", "action", "roleplay", "rp", "markdown")
            ),
            SettingNavItem(
                title = "Prompt Injections & Presets",
                subtitle = "System instructions, formatting locks, and presets",
                category = "Roleplay & Characters",
                icon = Icons.Rounded.Category,
                target = Screen.SettingPresets,
                keywords = listOf("prompt", "injection", "preset", "jailbreak", "system", "instructions")
            ),

            // Visuals & Atmosphere
            SettingNavItem(
                title = "Display, Themes & Glass",
                subtitle = "OLED Liquid Glass feel, theme palette, and global wallpapers",
                category = "Visuals & Atmosphere",
                icon = Icons.Rounded.Tune,
                target = Screen.SettingDisplay,
                keywords = listOf("theme", "glass", "liquid", "wallpaper", "oled", "dark", "color", "blur")
            ),
            SettingNavItem(
                title = "Fonts & Typography",
                subtitle = "Custom header, dialogue, and code fonts",
                category = "Visuals & Atmosphere",
                icon = Icons.Rounded.Build,
                target = Screen.SettingFonts,
                keywords = listOf("font", "typography", "text", "size", "custom font", "ttf", "otf")
            ),
            SettingNavItem(
                title = "Chat Layout & Motion",
                subtitle = "Bubble styles, message jumpers, haptics, and fluid streaming",
                category = "Visuals & Atmosphere",
                icon = Icons.Rounded.Tune,
                target = Screen.SettingUICustomization,
                keywords = listOf("ui", "layout", "bubbles", "animation", "streaming", "fade", "haptics")
            ),

            // AI Models & Endpoints
            SettingNavItem(
                title = "Model Providers & API Keys",
                subtitle = "Custom endpoints, OpenAI-compatible URLs, NanoGPT, and keys",
                category = "AI Models & Endpoints",
                icon = Icons.Rounded.Cloud,
                target = Screen.SettingProvider,
                keywords = listOf("provider", "api", "key", "url", "endpoint", "nanogpt", "openrouter", "openai", "claude")
            ),
            SettingNavItem(
                title = "Default Models & Catalog",
                subtitle = "Select active chat, reasoning, and vision models",
                category = "AI Models & Endpoints",
                icon = Icons.Rounded.AccountTree,
                target = Screen.SettingModels,
                keywords = listOf("model", "chat model", "reasoning", "catalog", "vision")
            ),
            SettingNavItem(
                title = "Context & Token Budget",
                subtitle = "Manage context limits, system/history/lorebook budgets, and pruning",
                category = "AI Models & Endpoints",
                icon = Icons.Rounded.Tune,
                target = Screen.SettingContextBudget,
                keywords = listOf("token", "budget", "context", "window", "tokens", "allocation", "history", "prune")
            ),

            // Data & Storage
            SettingNavItem(
                title = "All Chats & History",
                subtitle = "Search, sort, bulk delete, and organize all conversations",
                category = "Data & Storage",
                icon = Icons.Rounded.Chat,
                target = Screen.SettingChats,
                keywords = listOf("chats", "conversations", "history", "manage", "delete", "search")
            ),
            SettingNavItem(
                title = "Backup and Restore",
                subtitle = "Export and restore chats, characters, and settings",
                category = "Data & Storage",
                icon = Icons.Rounded.CloudUpload,
                target = Screen.Backup(),
                keywords = listOf("backup", "sync", "restore", "export", "import")
            ),
            SettingNavItem(
                title = "Storage & Cache",
                subtitle = "Manage local database, image cache, and files",
                category = "Data & Storage",
                icon = Icons.Rounded.Storage,
                target = Screen.SettingChatStorage,
                keywords = listOf("storage", "cache", "clear", "images", "database", "disk")
            ),

            // System & About
            SettingNavItem(
                title = "About Domchat",
                subtitle = "Version, license, updates, and credits",
                category = "System & About",
                icon = Icons.Rounded.Info,
                target = Screen.SettingAbout,
                keywords = listOf("about", "version", "update", "github", "license")
            )
        )
    }

    val categories = remember {
        listOf(
            "Roleplay & Characters",
            "Visuals & Atmosphere",
            "AI Models & Endpoints",
            "Data & Storage",
            "System & About"
        )
    }
    val groupedSettings = remember(allSettings) {
        allSettings.groupBy { it.category }
    }
    val orderedItemIndexByTitle = remember(categories, groupedSettings) {
        buildMap {
            var idx = 0
            categories.forEach { cat ->
                groupedSettings[cat].orEmpty().forEach { item ->
                    put(item.title, idx++)
                }
            }
        }
    }
    val firstItemIndexByCategory = remember(categories, groupedSettings) {
        buildMap {
            var idx = 0
            categories.forEach { cat ->
                put(cat, idx)
                idx += groupedSettings[cat].orEmpty().size
            }
        }
    }
    val itemCardAnims = remember(allSettings.size) {
        List(allSettings.size) {
            androidx.compose.animation.core.Animatable(
                if (hasPlayedEntrance || motionPolicy.reduceMotion) 1f else 0f
            )
        }
    }
    val groupShellAnims = remember(categories.size) {
        List(categories.size) {
            androidx.compose.animation.core.Animatable(
                if (hasPlayedEntrance || motionPolicy.reduceMotion) 1f else 0f
            )
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (hasPlayedEntrance || motionPolicy.reduceMotion) {
            itemCardAnims.forEach { it.snapTo(1f) }
            groupShellAnims.forEach { it.snapTo(1f) }
            hasPlayedEntrance = true
            return@LaunchedEffect
        }
        hasPlayedEntrance = true
        kotlinx.coroutines.delay(35L)
        kotlinx.coroutines.coroutineScope {
            categories.forEachIndexed { catIdx, cat ->
                val startIdx = firstItemIndexByCategory[cat] ?: 0
                launch {
                    kotlinx.coroutines.delay(startIdx * 45L)
                    groupShellAnims[catIdx].animateTo(
                        targetValue = 1f,
                        animationSpec = tween(320),
                    )
                }
            }
            itemCardAnims.forEachIndexed { itemIdx, anim ->
                launch {
                    kotlinx.coroutines.delay(itemIdx * 45L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = 0.86f,
                            stiffness = 175f,
                        ),
                    )
                }
            }
        }
    }

    val trimmedQuery = searchQuery.trim()
    val filteredSettings = remember(trimmedQuery, allSettings) {
        if (trimmedQuery.isBlank()) {
            emptyList()
        } else {
            allSettings.filter { item ->
                item.title.contains(trimmedQuery, ignoreCase = true) ||
                item.subtitle.contains(trimmedQuery, ignoreCase = true) ||
                item.category.contains(trimmedQuery, ignoreCase = true) ||
                item.keywords.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFF000000),
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.settings),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    if (settings.developerMode) {
                        IconButton(
                            onClick = {
                                navController.navigate(Screen.Developer)
                            }
                        ) {
                            Icon(Icons.Rounded.Build, stringResource(R.string.developer))
                        }
                    }
                }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        val canScrollBack by remember { derivedStateOf { lazyListState.canScrollBackward } }
        val canScrollForward by remember { derivedStateOf { lazyListState.canScrollForward } }
        val topFadeState = animateFloatAsState(if (canScrollBack) 1f else 0f, tween(200), label = "settings_top_fade")
        val bottomFadeState = animateFloatAsState(if (canScrollForward) 1f else 0f, tween(200), label = "settings_bottom_fade")

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .progressiveEdgeBlur(
                        blurDp = 3.2f,
                        topHeightDp = (84f * topFadeState.value).dp,
                        bottomHeightDp = (88f * bottomFadeState.value).dp,
                        topInsetDp = innerPadding.calculateTopPadding(),
                    )
                    .fadeEdges(
                        topProgress = { topFadeState.value },
                        bottomProgress = { bottomFadeState.value },
                        fadeHeight = 96f,
                        edgeColor = Color(0xFF000000),
                    ),
                state = lazyListState,
                contentPadding = innerPadding,
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
            // Live Search Bar
            item(key = "settings_search_bar") {
                val searchFieldShape = me.lucid.domchat.ui.theme.AppShapes.SearchField
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search settings, models, personas...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f)
                            )
                        },
                        trailingIcon = {
                            AnimatedVisibility(
                                visible = searchQuery.isNotBlank(),
                                enter = scaleIn(spring(dampingRatio = 0.68f, stiffness = 420f)) + fadeIn(tween(140)),
                                exit = scaleOut(tween(110)) + fadeOut(tween(110)),
                            ) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = searchFieldShape,
                        colors = appFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(searchFieldShape)
                            .border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, searchFieldShape)
                    )
                }
            }

            if (settings.isNotConfigured()) {
                item {
                    ProviderConfigWarningCard(navController)
                }
            }

            if (trimmedQuery.isNotBlank()) {
                // Search Results
                item {
                    SettingsGroup(
                        title = "Search Results (${filteredSettings.size})"
                    ) {
                        if (filteredSettings.isEmpty()) {
                            Text(
                                text = "No settings matched \"$trimmedQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.padding(20.dp)
                            )
                        } else {
                            filteredSettings.forEach { item ->
                                SettingGroupItem(
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    icon = {
                                        if (item.iconDrawableRes != null) {
                                            Image(
                                                painter = painterResource(id = item.iconDrawableRes),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                contentScale = ContentScale.Fit,
                                            )
                                        } else {
                                            Icon(
                                                item.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    trailing = {
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = Color.White.copy(alpha = 0.65f)
                                        )
                                    },
                                    contentPadding = mainItemPadding,
                                    onClick = {
                                        navController.navigate(item.target)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Categorized Layout: every setting item glides upward separately in a silky cascade
                categories.forEachIndexed { catIdx, cat ->
                    val itemsInCat = groupedSettings[cat].orEmpty()
                    val shellAnim = groupShellAnims[catIdx.coerceIn(0, groupShellAnims.lastIndex)]
                    item(key = "settings_cat_$cat", contentType = "settings_category_group") {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = shellAnim.value.coerceIn(0f, 1f)
                            }
                        ) {
                        SettingsGroup(title = cat) {
                            itemsInCat.forEach { item ->
                                val itemIdx = orderedItemIndexByTitle[item.title] ?: 0
                                val itemAnim = itemCardAnims[itemIdx.coerceIn(0, itemCardAnims.lastIndex)]
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        val p = itemAnim.value
                                        alpha = p.coerceIn(0f, 1f)
                                        val s = 0.965f + 0.035f * p
                                        scaleX = s
                                        scaleY = s
                                        translationY = 28.dp.toPx() * (1f - p)
                                    }
                                ) {
                                SettingGroupItem(
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    icon = {
                                        if (item.iconDrawableRes != null) {
                                            Image(
                                                painter = painterResource(id = item.iconDrawableRes),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                contentScale = ContentScale.Fit,
                                            )
                                        } else {
                                            Icon(
                                                item.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    trailing = {
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = Color.White.copy(alpha = 0.65f)
                                        )
                                    },
                                    contentPadding = mainItemPadding,
                                    onClick = {
                                        navController.navigate(item.target)
                                    }
                                )
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
            me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge(
                modifier = Modifier.align(Alignment.BottomCenter),
                height = 72.dp,
                fromTop = false,
                alpha = bottomFadeState.value,
            )
        }
    }
}

@Composable
private fun ProviderConfigWarningCard(navController: NavHostController) {
    Card(
        onClick = { navController.navigate(Screen.SettingProvider) },
        shape = AppShapes.CardLarge,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF000000),
            contentColor = Color(0xFFF2F2F7)
        ),
        border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = Color(0xFFFF453A)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.setting_page_config_api_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFF2F2F7)
                )
                Text(
                    text = stringResource(R.string.setting_page_config_api_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF2F2F7).copy(alpha = 0.65f)
                )
            }
        }
    }
}
