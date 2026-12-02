package me.lucid.domchat.ui.pages.setting

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.lucid.domchat.R
import me.lucid.domchat.service.WebServerService
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.components.ui.AutoSaveIndicator
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.DebouncedTextField
import me.lucid.domchat.ui.components.ui.ToastType
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.pages.setting.components.SettingGroupInputItem
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.utils.openUrl
import me.lucid.domchat.utils.plus
import me.lucid.domchat.utils.writeClipboardText
import me.lucid.domchat.web.WebServerManager
import me.lucid.domchat.web.WebServerPhase
import me.lucid.domchat.web.WebServerState
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private data class PendingWebServerStart(
    val port: Int,
    val password: String,
)

@Composable
fun SettingWebPage(
    vm: SettingVM = koinViewModel(),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val webServerManager: WebServerManager = koinInject()
    val serverState by webServerManager.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val haptics = rememberPremiumHaptics(enabled = settings.displaySetting.enableUIHaptics)
    val toaster = LocalToaster.current
    val context = LocalContext.current

    val serverLocked = serverState.phase == WebServerPhase.Starting ||
        serverState.phase == WebServerPhase.Running ||
        serverState.phase == WebServerPhase.Stopping
    val canStopServer = serverState.phase == WebServerPhase.Running ||
        serverState.phase == WebServerPhase.Stopping
    val localDeviceUrl = "http://localhost:${serverState.port}"
    val lanUrl = serverState.address?.let { "http://$it:${serverState.port}" }
    val mdnsUrl = serverState.hostname?.let { "http://$it:${serverState.port}" }
    val batteryOptimizationIgnored = context.isIgnoringBatteryOptimization()
    val shouldShowBackgroundWarning = settings.webServerEnabled && !batteryOptimizationIgnored

    var portText by remember(settings.webServerPort, serverLocked) {
        mutableStateOf(settings.webServerPort.toString())
    }
    var passwordText by remember(settings.webServerAccessPassword, serverLocked) {
        mutableStateOf(settings.webServerAccessPassword)
    }
    var portPending by remember { mutableStateOf(false) }
    var passwordPending by remember { mutableStateOf(false) }
    var pendingStart by remember { mutableStateOf<PendingWebServerStart?>(null) }
    var showBackgroundSetupDialog by remember { mutableStateOf(false) }

    fun persistServerPreferencesAndStart(request: PendingWebServerStart) {
        vm.updateSettings(
            settings.copy(
                webServerPort = request.port,
                webServerAccessPassword = request.password,
                webServerJwtEnabled = settings.webServerJwtEnabled && request.password.isNotBlank(),
                webServerEnabled = true,
                webServerBackgroundSetupShown = true,
            )
        ) {
            WebServerService.start(context, request.port)
            pendingStart = null
        }
    }

    fun launchBatteryOptimizationRequest(
        launcher: ActivityResultLauncher<Intent>,
        request: PendingWebServerStart,
    ) {
        if (context.isIgnoringBatteryOptimization()) {
            persistServerPreferencesAndStart(request)
            return
        }

        val intent = Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        val launched = runCatching {
            launcher.launch(intent)
        }.isSuccess

        if (!launched) {
            toaster.show(
                message = context.getString(R.string.setting_page_web_server_background_warning_desc),
                type = ToastType.Warning,
            )
            persistServerPreferencesAndStart(request)
        }
    }

    val batteryOptimizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val request = pendingStart ?: return@rememberLauncherForActivityResult
        if (!context.isIgnoringBatteryOptimization()) {
            toaster.show(
                message = context.getString(R.string.setting_page_web_server_background_warning_desc),
                type = ToastType.Warning,
            )
        }
        persistServerPreferencesAndStart(request)
    }

    val batteryOptimizationSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (!context.isIgnoringBatteryOptimization()) {
            toaster.show(
                message = context.getString(R.string.setting_page_web_server_background_warning_desc),
                type = ToastType.Warning,
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val request = pendingStart ?: return@rememberLauncherForActivityResult
        if (!granted) {
            toaster.show(
                message = context.getString(R.string.setting_page_web_server_notification_permission_warning),
                type = ToastType.Warning,
            )
        }
        launchBatteryOptimizationRequest(batteryOptimizationLauncher, request)
    }

    fun startServerWithSetup(request: PendingWebServerStart) {
        if (!settings.webServerBackgroundSetupShown) {
            pendingStart = request
            showBackgroundSetupDialog = true
            return
        }
        persistServerPreferencesAndStart(request)
    }

    fun requestBackgroundSetupAndStart(request: PendingWebServerStart) {
        pendingStart = request
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchBatteryOptimizationRequest(batteryOptimizationLauncher, request)
        }
    }

    fun requestBatteryOptimizationExemption() {
        val intent = Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching {
            batteryOptimizationSettingsLauncher.launch(intent)
        }.onFailure {
            toaster.show(
                message = context.getString(R.string.setting_page_web_server_background_warning_desc),
                type = ToastType.Warning,
            )
        }
    }

    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.setting_page_web_server),
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() }
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        val webListState = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(
            state = webListState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = webListState, topInsetDp = innerPadding.calculateTopPadding()),
            contentPadding = innerPadding + PaddingValues(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                val isDark = LocalDarkMode.current
                val isRunning = serverState.phase == WebServerPhase.Running
                Card(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF000000)
                    ),
                    border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 0.dp)
                        .padding(bottom = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to (if (isRunning) Color(0xFF10B981).copy(alpha = 0.15f) else Color.Transparent),
                                        0.45f to Color.Transparent,
                                    )
                                )
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_page_web_server_hero_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color.White else Color.White
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(if (isRunning) Color(0xFF10B981) else (if (isDark) Color(0xFFA6A6A6) else Color(0xFF6E6E73)))
                                )
                                Text(
                                    text = stringResource(serverState.statusTextResId()),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isRunning) Color(0xFF34D399) else (if (isDark) Color(0xFFA6A6A6) else Color.White.copy(alpha = 0.65f))
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_page_web_server_hero_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isDark) Color(0xFFA6A6A6) else Color.White.copy(alpha = 0.65f)
                            )

                            WebActionButtons(
                                showOpenButton = serverState.phase == WebServerPhase.Running,
                                canStopServer = canStopServer,
                                serverLoading = serverState.isLoading,
                                onPrimaryClick = {
                                    if (canStopServer) {
                                        WebServerService.stop(context)
                                    } else {
                                        val parsedPort = portText.toIntOrNull()?.coerceIn(1024, 65535)
                                             ?: settings.webServerPort
                                        startServerWithSetup(
                                            PendingWebServerStart(
                                                port = parsedPort,
                                                password = passwordText,
                                            )
                                        )
                                    }
                                },
                                onOpenClick = {
                                    context.openUrl(localDeviceUrl)
                                }
                            )
                        }
                    }
                }
            }

            item {
                SettingsGroup(
                    title = stringResource(R.string.setting_page_web_server_access)
                ) {
                    SettingGroupInputItem(
                        title = stringResource(R.string.setting_page_web_server_port),
                        subtitle = stringResource(R.string.setting_page_web_server_port_desc),
                        icon = { Icon(Icons.Rounded.Public, null) },
                        trailing = { AutoSaveIndicator(visible = portPending) },
                    ) {
                        DebouncedTextField(
                            value = portText,
                            onValueChange = { value ->
                                val digits = value.filter(Char::isDigit).take(5)
                                portText = digits
                                val port = digits.toIntOrNull()
                                if (port != null && port in 1024..65535 && !serverLocked) {
                                    vm.updateSettings(settings.copy(webServerPort = port))
                                }
                            },
                            stateKey = "web_server_port_${serverLocked}",
                            enabled = !serverLocked,
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = portText.toIntOrNull()?.let { it !in 1024..65535 } == true,
                            onPendingChange = { portPending = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp),
                        )
                    }

                    SettingGroupItem(
                        title = stringResource(R.string.setting_page_web_server_protect),
                        subtitle = stringResource(R.string.setting_page_web_server_protect_desc),
                        icon = { Icon(Icons.Rounded.Lock, null) },
                        trailing = {
                            HapticSwitch(
                                checked = settings.webServerJwtEnabled,
                                enabled = !serverLocked && (settings.webServerJwtEnabled || passwordText.isNotBlank()),
                                onCheckedChange = { enabled ->
                                    vm.updateSettings(
                                        settings.copy(
                                            webServerJwtEnabled = enabled,
                                            webServerAccessPassword = passwordText,
                                        )
                                    )
                                }
                            )
                        }
                    )

                    SettingGroupInputItem(
                        title = stringResource(R.string.setting_page_web_server_password),
                        icon = { Icon(Icons.Rounded.Lock, null) },
                        trailing = { AutoSaveIndicator(visible = passwordPending) },
                    ) {
                        DebouncedTextField(
                            value = passwordText,
                            onValueChange = { value ->
                                passwordText = value
                                if (!serverLocked) {
                                    vm.updateSettings(
                                        settings.copy(
                                            webServerAccessPassword = value,
                                            webServerJwtEnabled = settings.webServerJwtEnabled && value.isNotBlank(),
                                        )
                                    )
                                }
                            },
                            stateKey = "web_server_password_${serverLocked}",
                            enabled = !serverLocked,
                            label = stringResource(R.string.setting_page_web_server_password),
                            isSecure = true,
                            onPendingChange = { passwordPending = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp),
                        )
                    }
                }
            }

            item {
                SettingsGroup(
                    title = stringResource(R.string.setting_page_web_server_addresses)
                ) {
                    SettingGroupItem(
                        title = stringResource(R.string.setting_page_web_server_lan_address),
                        subtitle = lanUrl ?: stringResource(R.string.setting_page_web_server_waiting_for_network),
                        icon = { Icon(Icons.Rounded.Public, null) },
                        trailing = {
                            if (lanUrl != null) {
                                CopyAddressButton(
                                    onClick = {
                                        haptics.perform(HapticPattern.Pop)
                                        context.writeClipboardText(lanUrl)
                                    }
                                )
                            }
                        }
                    )

                    if (mdnsUrl != null) {
                        SettingGroupItem(
                            title = stringResource(R.string.setting_page_web_server_mdns_address),
                            subtitle = mdnsUrl,
                            icon = { Icon(Icons.Rounded.Language, null) },
                            trailing = {
                                CopyAddressButton(
                                    onClick = {
                                        haptics.perform(HapticPattern.Pop)
                                        context.writeClipboardText(mdnsUrl)
                                    }
                                )
                            }
                        )
                    }
                }
            }

            if (shouldShowBackgroundWarning) {
                item {
                    Card(
                        shape = AppShapes.CardLarge,
                        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF000000)),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_page_web_server_background_warning_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFFFFF)
                            )
                            Text(
                                text = stringResource(R.string.setting_page_web_server_background_warning_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFFFFFF).copy(alpha = 0.92f)
                            )
                            TextButton(
                                onClick = {
                                    requestBatteryOptimizationExemption()
                                }
                            ) {
                                Text(stringResource(R.string.setting_page_web_server_background_warning_action))
                            }
                        }
                    }
                }
            }

            if (serverState.error != null) {
                item {
                    Card(
                        shape = AppShapes.CardLarge,
                        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF000000)),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFFF453A).copy(alpha = 0.5f)),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_page_web_server_error),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFF453A)
                            )
                            Text(
                                text = serverState.error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFF453A).copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBackgroundSetupDialog) {
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
                        containerColor = Color(0xFF000000),
            shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
            modifier = Modifier.border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
            titleContentColor = Color(0xFFF2F2F7),
            textContentColor = Color(0xFFF2F2F7),
            onDismissRequest = {
                showBackgroundSetupDialog = false
                pendingStart = null
            },
            title = {
                me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur()
                Text(stringResource(R.string.setting_page_web_server_background_setup_title))
            },
            text = {
                Text(stringResource(R.string.setting_page_web_server_background_setup_desc))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBackgroundSetupDialog = false
                        pendingStart?.let(::requestBackgroundSetupAndStart)
                    }
                ) {
                    Text(stringResource(R.string.setting_page_web_server_background_setup_continue))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBackgroundSetupDialog = false
                        pendingStart = null
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun WebActionButtons(
    showOpenButton: Boolean,
    canStopServer: Boolean,
    serverLoading: Boolean,
    onPrimaryClick: () -> Unit,
    onOpenClick: () -> Unit,
) {
    val spacing = 10.dp

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        val openWidth = ((maxWidth - spacing) / 2f).coerceAtLeast(0.dp)
        val primaryTargetWidth = if (showOpenButton) {
            openWidth
        } else {
            maxWidth
        }
        val primaryWidth by animateDpAsState(
            targetValue = primaryTargetWidth,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
            label = "web_primary_width"
        )
        val openAlpha by animateFloatAsState(
            targetValue = if (showOpenButton) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = 380f),
            label = "web_open_alpha"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            WebActionButton(
                label = stringResource(R.string.setting_page_web_server_open),
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                enabled = showOpenButton,
                onClick = onOpenClick,
                containerColor = if (LocalDarkMode.current) Color(0xFF000000).copy(alpha = 0.85f) else Color.White,
                contentColor = if (LocalDarkMode.current) Color.White else Color.Black,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(openWidth)
                    .graphicsLayer {
                        alpha = openAlpha
                    }
            )

            WebActionButton(
                label = if (canStopServer) {
                    stringResource(R.string.setting_page_web_server_stop)
                } else {
                    stringResource(R.string.setting_page_web_server_start)
                },
                icon = if (canStopServer) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                enabled = !serverLoading,
                loading = serverLoading,
                hapticPattern = if (canStopServer) HapticPattern.Thud else HapticPattern.Pop,
                onClick = onPrimaryClick,
                containerColor = if (canStopServer) {
                    Color(0xFFEF4444).copy(alpha = if (LocalDarkMode.current) 0.22f else 0.12f)
                } else {
                    Color.White
                },
                contentColor = if (canStopServer) {
                    if (LocalDarkMode.current) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                } else {
                    Color.Black
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(primaryWidth)
            )
        }
    }
}

@Composable
private fun WebActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    contentColor: Color,
    loading: Boolean = false,
    hapticPattern: HapticPattern = HapticPattern.Pop,
) {
    val haptics = rememberPremiumHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
        label = "web_action_scale"
    )

    Surface(
        onClick = {
            haptics.perform(hapticPattern)
            onClick()
        },
        enabled = enabled,
        color = containerColor,
        contentColor = contentColor,
        shape = AppShapes.ButtonPill,
        interactionSource = interactionSource,
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                LoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    color = contentColor,
                )
                Box(modifier = Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.width(10.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CopyAddressButton(
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF000000),
        shape = AppShapes.ButtonPill,
        border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White
            )
        }
    }
}

private fun WebServerState.statusTextResId(): Int {
    return when (phase) {
        WebServerPhase.Idle -> R.string.setting_page_web_server_status_idle
        WebServerPhase.Starting -> R.string.setting_page_web_server_status_starting
        WebServerPhase.Running -> R.string.setting_page_web_server_status_running
        WebServerPhase.Stopping -> R.string.setting_page_web_server_status_stopping
        WebServerPhase.Error -> R.string.setting_page_web_server_status_error
    }
}

private fun Context.isIgnoringBatteryOptimization(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
        return true
    }
    val powerManager = getSystemService(PowerManager::class.java) ?: return true
    return powerManager.isIgnoringBatteryOptimizations(packageName)
}
