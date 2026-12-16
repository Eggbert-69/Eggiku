package eu.kanade.presentation.watch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.watch.EggikuJellyfin
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.JfPublicInfo
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku Watch: step-by-step setup for connecting to Eggflix (the user's Jellyfin server). Every address,
 * link and code has a Copy button, and the connection is tested as you go. Passwords are never saved.
 */
class EggikuWatchSetupScreen : Screen() {

    // KMK -->
    // Opened from EggFlix, so it keeps EggFlix's look
    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        // KMK <--
        val navigator = LocalNavigator.currentOrThrow
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.watch_setup_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                EggikuWatchSetup(
                    onDone = navigator::pop,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
            }
        }
    }
}

private enum class ConnectState { IDLE, TESTING, OK, FAILED }

@Composable
fun EggikuWatchSetup(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val jellyfin = remember { Injekt.get<EggikuJellyfin>() }
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }

    var address by remember { mutableStateOf(preferences.serverUrl().get().ifBlank { EggikuWatchPreferences.EGGFLIX_URL }) }
    var connect by remember { mutableStateOf(ConnectState.IDLE) }
    var server by remember { mutableStateOf<JfPublicInfo?>(null) }
    var connectError by remember { mutableStateOf<String?>(null) }
    var quickConnect by remember { mutableStateOf<Boolean?>(null) }

    fun test(url: String) {
        val clean = url.trim().trimEnd('/').let { if (it.startsWith("http")) it else "https://$it" }
        address = clean
        connect = ConnectState.TESTING
        scope.launch {
            runCatching { jellyfin.ping(clean) }
                .onSuccess {
                    server = it
                    connect = ConnectState.OK
                    connectError = null
                    quickConnect = jellyfin.quickConnectEnabled(clean)
                }
                .onFailure {
                    connect = ConnectState.FAILED
                    connectError = it.message ?: it.javaClass.simpleName
                }
        }
    }

    fun copy(label: String, text: String) = context.copyToClipboard(label, text)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = stringResource(KMR.strings.watch_setup_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // ---- Step 1: where the server is
        StepCard(number = 1, title = stringResource(KMR.strings.watch_step_address), done = connect == ConnectState.OK) {
            AddressOption(
                title = stringResource(KMR.strings.watch_address_eggflix),
                body = stringResource(KMR.strings.watch_address_eggflix_body),
                value = EggikuWatchPreferences.EGGFLIX_URL,
                recommended = true,
                onCopy = { copy("Eggflix", EggikuWatchPreferences.EGGFLIX_URL) },
                onUse = { test(EggikuWatchPreferences.EGGFLIX_URL) },
            )
            Text(stringResource(KMR.strings.watch_address_other), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    label = { Text(stringResource(KMR.strings.watch_address_label)) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val clip = (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager)
                            ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clip.isNullOrBlank()) address = clip.trim()
                    },
                ) { Icon(Icons.Filled.ContentPaste, stringResource(KMR.strings.watch_paste)) }
            }
            Button(onClick = { test(address) }, enabled = address.isNotBlank() && connect != ConnectState.TESTING) {
                Text(stringResource(KMR.strings.watch_test_connection))
            }
            when (connect) {
                ConnectState.TESTING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(stringResource(KMR.strings.watch_testing, address), Modifier.padding(start = 10.dp))
                }
                ConnectState.OK -> StatusLine(
                    ok = true,
                    text = stringResource(
                        KMR.strings.watch_connected_to,
                        server?.serverName ?: "Jellyfin",
                        server?.version.orEmpty(),
                    ),
                )
                ConnectState.FAILED -> {
                    StatusLine(ok = false, text = stringResource(KMR.strings.watch_connect_failed, connectError.orEmpty()))
                    Text(stringResource(KMR.strings.watch_connect_failed_tips), style = MaterialTheme.typography.bodySmall)
                    CopyRow(
                        label = stringResource(KMR.strings.watch_test_link),
                        value = "${address.trimEnd('/')}/System/Info/Public",
                        onCopy = { copy("Eggflix test", "${address.trimEnd('/')}/System/Info/Public") },
                    )
                }
                ConnectState.IDLE -> Unit
            }
        }

        // ---- Step 2: getting a username and password (the owner makes accounts; nobody signs up alone)
        StepCard(number = 2, title = stringResource(KMR.strings.watch_step_account), done = false) {
            AccountStep(onCopy = ::copy)
        }

        // ---- Step 3: sign in
        AnimatedVisibility(visible = connect == ConnectState.OK) {
            StepCard(number = 3, title = stringResource(KMR.strings.watch_step_sign_in), done = false) {
                SignInStep(
                    url = address,
                    serverName = server?.serverName,
                    quickConnect = quickConnect,
                    onCopy = ::copy,
                    onSignedIn = onDone,
                )
            }
        }

        // ---- Step 4: tips that work best for Eggflix
        StepCard(number = 4, title = stringResource(KMR.strings.watch_step_tips), done = false, startOpen = false) {
            TipBlock(
                title = stringResource(KMR.strings.watch_tip_subtitles),
                body = stringResource(KMR.strings.watch_tip_subtitles_body),
            )
            CopyRow(
                label = stringResource(KMR.strings.watch_tip_open_settings),
                value = "${EggikuWatchPreferences.EGGFLIX_URL}/web/#/mypreferencessubtitles",
                onCopy = { copy("Eggflix subtitles", "${EggikuWatchPreferences.EGGFLIX_URL}/web/#/mypreferencessubtitles") },
            )
            TipBlock(
                title = stringResource(KMR.strings.watch_tip_quality),
                body = stringResource(KMR.strings.watch_tip_quality_body),
            )
            TipBlock(
                title = stringResource(KMR.strings.watch_tip_vpn),
                body = stringResource(KMR.strings.watch_tip_vpn_body),
            )
            TextButton(onClick = { uri.openUri(EggikuWatchPreferences.JELLYFIN_PLAY_STORE) }) {
                Icon(Icons.Filled.OpenInNew, null, Modifier.size(16.dp))
                Text(stringResource(KMR.strings.watch_get_jellyfin), Modifier.padding(start = 6.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SignInStep(
    url: String,
    serverName: String?,
    quickConnect: Boolean?,
    onCopy: (String, String) -> Unit,
    onSignedIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val jellyfin = remember { Injekt.get<EggikuJellyfin>() }
    var code by remember { mutableStateOf<String?>(null) }
    var secret by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // New people sign in with the username and password they were given; Quick Connect is for adding a device
    var usePassword by remember { mutableStateOf(true) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    // While a code is showing, check every few seconds whether it was approved
    LaunchedEffect(secret) {
        val s = secret ?: return@LaunchedEffect
        while (true) {
            delay(4_000)
            val state = runCatching { jellyfin.quickConnectCheck(url, s) }.getOrNull() ?: continue
            if (state.authenticated) {
                runCatching { jellyfin.quickConnectFinish(url, s) }
                    .onSuccess {
                        jellyfin.saveSession(url, serverName, it)
                        onSignedIn()
                    }
                    .onFailure { error = it.message }
                break
            }
        }
    }

    if (quickConnect == true && !usePassword) {
        Text(stringResource(KMR.strings.watch_quick_connect_body), style = MaterialTheme.typography.bodyMedium)
        if (code == null) {
            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        runCatching { jellyfin.quickConnectStart(url) }
                            .onSuccess {
                                code = it.code
                                secret = it.secret
                                error = null
                            }
                            .onFailure { error = it.message }
                        busy = false
                    }
                },
            ) { Text(stringResource(KMR.strings.watch_get_code)) }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = code.orEmpty(),
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                OutlinedButton(onClick = { onCopy("Quick Connect code", code.orEmpty()) }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                    Text(stringResource(KMR.strings.watch_copy_code), Modifier.padding(start = 6.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text(
                        stringResource(KMR.strings.watch_waiting_approval),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            Text(stringResource(KMR.strings.watch_quick_connect_steps), style = MaterialTheme.typography.bodyMedium)
            CopyRow(
                label = stringResource(KMR.strings.watch_quick_connect_link),
                value = "${url.trimEnd('/')}/web/#/quickconnect",
                onCopy = { onCopy("Eggflix Quick Connect", "${url.trimEnd('/')}/web/#/quickconnect") },
            )
        }
        TextButton(onClick = { usePassword = true }) { Text(stringResource(KMR.strings.watch_use_password)) }
    } else {
        if (quickConnect == false) {
            Text(stringResource(KMR.strings.watch_quick_connect_off), style = MaterialTheme.typography.bodySmall)
            CopyRow(
                label = stringResource(KMR.strings.watch_quick_connect_turn_on),
                value = "${url.trimEnd('/')}/web/#/dashboard/settings",
                onCopy = { onCopy("Eggflix settings", "${url.trimEnd('/')}/web/#/dashboard/settings") },
            )
        }
        Text(stringResource(KMR.strings.watch_password_body), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            singleLine = true,
            label = { Text(stringResource(KMR.strings.watch_username)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            label = { Text(stringResource(KMR.strings.watch_password)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = username.isNotBlank() && !busy,
            onClick = {
                busy = true
                scope.launch {
                    runCatching { jellyfin.signIn(url, username.trim(), password) }
                        .onSuccess {
                            password = ""
                            jellyfin.saveSession(url, serverName, it)
                            onSignedIn()
                        }
                        .onFailure {
                            error = if ((it as? EggikuJellyfin.JellyfinException)?.code == 401) "401" else it.message
                        }
                    busy = false
                }
            },
        ) { Text(stringResource(KMR.strings.watch_sign_in)) }
        if (quickConnect == true) {
            TextButton(onClick = { usePassword = false }) { Text(stringResource(KMR.strings.watch_use_quick_connect)) }
        }
    }
    error?.let {
        StatusLine(
            ok = false,
            text = if (it == "401") stringResource(KMR.strings.watch_wrong_password) else stringResource(KMR.strings.watch_sign_in_failed, it),
        )
    }
}

/** How to get a username and password: the owner makes one for each person in Eggflix's Dashboard */
@Composable
private fun AccountStep(onCopy: (String, String) -> Unit) {
    val usersPage = "${EggikuWatchPreferences.EGGFLIX_URL}/web/#/dashboard/users"
    Text(stringResource(KMR.strings.watch_account_intro), style = MaterialTheme.typography.bodyMedium)
    TipBlock(
        title = stringResource(KMR.strings.watch_account_guest_title),
        body = stringResource(KMR.strings.watch_account_guest_body),
    )
    TipBlock(
        title = stringResource(KMR.strings.watch_account_owner_title),
        body = stringResource(KMR.strings.watch_account_owner_steps),
    )
    CopyRow(
        label = stringResource(KMR.strings.watch_account_users_link),
        value = usersPage,
        onCopy = { onCopy("Eggflix users", usersPage) },
    )
    val invite = stringResource(KMR.strings.watch_invite_message, EggikuWatchPreferences.EGGFLIX_URL)
    CopyRow(
        label = stringResource(KMR.strings.watch_account_invite),
        value = invite,
        onCopy = { onCopy("Eggflix invite", invite) },
    )
    TipBlock(
        title = stringResource(KMR.strings.watch_account_change_title),
        body = stringResource(KMR.strings.watch_account_change_body),
    )
}

@Composable
private fun StepCard(
    number: Int,
    title: String,
    done: Boolean,
    startOpen: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by remember { mutableStateOf(startOpen) }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        CircleShape,
                    ),
            ) {
                if (done) {
                    Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        number.toString(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            )
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) content()
    }
}

@Composable
private fun AddressOption(
    title: String,
    body: String,
    value: String,
    recommended: Boolean,
    onCopy: () -> Unit,
    onUse: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (recommended) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (recommended) {
                Text(
                    stringResource(KMR.strings.watch_recommended),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        CopyRow(label = null, value = value, onCopy = onCopy)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onUse) { Text(stringResource(KMR.strings.watch_use_this)) }
        }
    }
}

@Composable
private fun CopyRow(label: String?, value: String, onCopy: () -> Unit) {
    Column {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp))
                .clickable(onClick = onCopy)
                .padding(start = 12.dp),
        ) {
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
            )
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, stringResource(KMR.strings.watch_copy), Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TipBlock(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusLine(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Start, modifier = Modifier.padding(start = 8.dp))
    }
}
// KMK <--
