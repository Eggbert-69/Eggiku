package eu.kanade.presentation.crash

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.CrashLogUtil
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.InfoScreen
import kotlin.random.Random

@Composable
fun CrashScreen(
    exception: Throwable?,
    onRestartClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // KMK -->
    val gui = eggikuGui
    if (gui == EggikuGui.FLOATING_ISLANDS || gui == EggikuGui.AURORA) {
        EggikuCrashLayout(
            exception = exception,
            aurora = gui == EggikuGui.AURORA,
            onShareClick = { scope.launch { CrashLogUtil(context).dumpLogs(exception) } },
            onRestartClick = onRestartClick,
        )
        return
    }
    // KMK <--

    InfoScreen(
        icon = Icons.Outlined.BugReport,
        headingText = stringResource(MR.strings.crash_screen_title),
        subtitleText = stringResource(MR.strings.crash_screen_description, stringResource(MR.strings.app_name)),
        acceptText = stringResource(MR.strings.pref_dump_crash_logs),
        onAcceptClick = {
            scope.launch {
                CrashLogUtil(context).dumpLogs(exception)
            }
        },
        rejectText = stringResource(MR.strings.crash_screen_restart_application),
        onRejectClick = onRestartClick,
        // KMK -->
        picture = { EggikuCrashEgg() },
        // KMK <--
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = MaterialTheme.padding.small)
                .clip(MaterialTheme.shapes.small)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                text = exception.toString(),
                modifier = Modifier
                    .padding(all = MaterialTheme.padding.small),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// KMK -->
/** 1 in [EGGIKU_HORROR_ODDS] crashes show the horror egg instead of the dumb one */
internal const val EGGIKU_HORROR_ODDS = 10

internal fun eggikuRollHorror(random: Random = Random.Default): Boolean = random.nextInt(EGGIKU_HORROR_ODDS) == 0

@Composable
private fun EggikuCrashEgg(size: Dp = 200.dp) {
    // Saved so turning the phone doesn't re-roll the egg
    val horror = rememberSaveable { eggikuRollHorror() }
    Image(
        painter = painterResource(if (horror) R.drawable.eggiku_crash_egg_horror else R.drawable.eggiku_crash_egg),
        contentDescription = stringResource(KMR.strings.eggiku_crash_egg),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(28.dp)),
    )
}

/** The crash screen for Floating Islands and Aurora: the egg, a calm explanation, the error and two buttons */
@Composable
private fun EggikuCrashLayout(
    exception: Throwable?,
    aurora: Boolean,
    onShareClick: () -> Unit,
    onRestartClick: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val background = if (aurora) Color.Black else scheme.background
    val onBackground = if (aurora) Color.White else scheme.onBackground
    val muted = onBackground.copy(alpha = 0.7f)
    val error = exception?.toString() ?: stringResource(KMR.strings.crash_unknown_error)
    val stackTop = exception?.stackTrace?.take(3)?.joinToString("\n") { "  at $it" }.orEmpty()
    val details = listOf(error, stackTop).filter { it.isNotBlank() }.joinToString("\n")
    val device = "Eggiku ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}"
    val cardShape = RoundedCornerShape(if (aurora) 22.dp else 20.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        if (aurora) {
            // A pink glow behind the egg, like Aurora's colour clouds
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .size(360.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFFF4FA3).copy(alpha = 0.45f), Color(0xFF7C4DFF).copy(alpha = 0.18f), Color.Transparent),
                        ),
                    ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
        ) {
            Spacer(Modifier.height(8.dp))
            EggikuCrashEgg(size = if (aurora) 190.dp else 170.dp)
            Text(
                text = stringResource(if (aurora) KMR.strings.crash_whoops else KMR.strings.crash_cracked),
                style = if (aurora) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(if (aurora) KMR.strings.crash_body_aurora else KMR.strings.crash_body),
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(KMR.strings.crash_safe),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (aurora) Color(0xFF7CF5D4) else scheme.primary,
                textAlign = TextAlign.Center,
            )

            // What happened, with a copy button
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (aurora) {
                            Modifier
                                .clip(cardShape)
                                .background(Color.White.copy(alpha = 0.08f))
                        } else {
                            Modifier.glass(cardShape)
                        },
                    )
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(KMR.strings.crash_what_happened),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { context.copyToClipboard(device, "$details\n$device") }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(KMR.strings.crash_copy))
                    }
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = muted,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = device,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted.copy(alpha = 0.6f),
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRestartClick,
                shape = RoundedCornerShape(50),
                colors = if (aurora) {
                    ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(KMR.strings.crash_restart), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onShareClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = onBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(KMR.strings.crash_share_log))
            }
        }
    }
}
// KMK <--

@PreviewLightDark
@Composable
private fun CrashScreenPreview() {
    TachiyomiPreviewTheme {
        CrashScreen(exception = RuntimeException("Dummy")) {}
    }
}
