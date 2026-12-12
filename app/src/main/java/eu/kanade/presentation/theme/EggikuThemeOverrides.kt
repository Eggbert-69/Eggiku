package eu.kanade.presentation.theme

import android.net.Uri
import android.util.Base64
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import tachiyomi.presentation.core.components.material.EggikuEffect
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.util.UUID

// KMK -->

/** Which part of the custom theme a color replaces */
enum class EggikuThemeColorRole { BACKGROUND, CARDS, ACCENT, ACCENT2, TEXT }

/** One mode's colors of a custom theme. 0 means "automatic": made from the accent */
@Serializable
data class EggikuThemeRoles(
    val background: Int = 0,
    val cards: Int = 0,
    val accent: Int = 0,
    val accent2: Int = 0,
    val text: Int = 0,
) {
    operator fun get(role: EggikuThemeColorRole): Int = when (role) {
        EggikuThemeColorRole.BACKGROUND -> background
        EggikuThemeColorRole.CARDS -> cards
        EggikuThemeColorRole.ACCENT -> accent
        EggikuThemeColorRole.ACCENT2 -> accent2
        EggikuThemeColorRole.TEXT -> text
    }

    fun with(role: EggikuThemeColorRole, value: Int): EggikuThemeRoles = when (role) {
        EggikuThemeColorRole.BACKGROUND -> copy(background = value)
        EggikuThemeColorRole.CARDS -> copy(cards = value)
        EggikuThemeColorRole.ACCENT -> copy(accent = value)
        EggikuThemeColorRole.ACCENT2 -> copy(accent2 = value)
        EggikuThemeColorRole.TEXT -> copy(text = value)
    }

    val isAuto: Boolean get() = EggikuThemeColorRole.entries.all { get(it) == 0 }

    fun encode(): String = EggikuThemeColorRole.entries.joinToString(",") { get(it).toString() }

    companion object {
        fun decode(text: String): EggikuThemeRoles? {
            val parts = text.split(",").map { it.trim().toIntOrNull() ?: return null }
            if (parts.size != EggikuThemeColorRole.entries.size) return null
            return EggikuThemeColorRole.entries.foldIndexed(EggikuThemeRoles()) { i, roles, role ->
                roles.with(role, parts[i])
            }
        }
    }
}

/** Little picture shown next to a saved theme's name */
enum class EggikuThemeIcon { FLAME, MOON, LEAF, STAR, BOOK, WAVE }

/** A custom theme: colors for dark and light mode, an effect, a name and an icon */
@Serializable
data class EggikuCustomTheme(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val icon: String = EggikuThemeIcon.FLAME.name,
    val seed: Int = 0xFFDF0090.toInt(),
    val style: String = PaletteStyle.Fidelity.name,
    val dark: EggikuThemeRoles = EggikuThemeRoles(),
    val light: EggikuThemeRoles = EggikuThemeRoles(),
    val effect: String = "",
) {
    fun roles(isDark: Boolean) = if (isDark) dark else light

    fun withRoles(isDark: Boolean, roles: EggikuThemeRoles) = if (isDark) copy(dark = roles) else copy(light = roles)

    val paletteStyle: PaletteStyle
        get() = PaletteStyle.entries.firstOrNull { it.name == style } ?: PaletteStyle.Fidelity

    val eggikuEffect: EggikuEffect? get() = EggikuEffect.entries.firstOrNull { it.name == effect }

    val iconType: EggikuThemeIcon
        get() = EggikuThemeIcon.entries.firstOrNull { it.name == icon } ?: EggikuThemeIcon.FLAME

    /** Same colors; the seed follows the accent so the automatic colors match it */
    fun withSeedFromAccent(): EggikuCustomTheme {
        val accent = dark.accent.takeIf { it != 0 } ?: light.accent.takeIf { it != 0 } ?: return this
        return copy(seed = accent)
    }
}

/** The colors the Custom theme uses for [isDark] */
fun UiPreferences.customThemeRoles(isDark: Boolean): EggikuThemeRoles {
    val dark = EggikuThemeRoles(
        background = customThemeBackground().get(),
        cards = customThemeCards().get(),
        accent = customThemeAccent().get(),
        accent2 = customThemeAccent2().get(),
        text = customThemeText().get(),
    )
    if (isDark) return dark
    // Themes made before light colors existed use the same colors in both modes
    val light = customThemeLight()
    return if (light.isSet()) EggikuThemeRoles.decode(light.get()) ?: dark else dark
}

/**
 * Applies the user's own colors on top of the generated custom theme. A stored value of 0 means
 * "automatic".
 */
fun ColorScheme.withEggikuOverrides(
    isDark: Boolean,
    prefs: UiPreferences = Injekt.get(),
): ColorScheme = withEggikuRoles(prefs.customThemeRoles(isDark))

fun ColorScheme.withEggikuRoles(roles: EggikuThemeRoles): ColorScheme {
    if (roles.isAuto) return this
    fun Int.color() = takeIf { it != 0 }?.let(::Color)
    val background = roles.background.color()
    val cards = roles.cards.color()
    val accent = roles.accent.color()
    val accent2 = roles.accent2.color()
    val text = roles.text.color()

    var scheme = this
    val bg = background ?: scheme.background
    val fg = text ?: if (background != null) readableOn(bg) else scheme.onBackground

    if (background != null || text != null) {
        scheme = scheme.copy(
            background = bg,
            surface = bg,
            onBackground = fg,
            onSurface = fg,
            onSurfaceVariant = lerp(fg, bg, 0.2f),
            surfaceVariant = lerp(bg, fg, 0.08f),
            surfaceContainerLowest = lerp(bg, fg, 0.01f),
            surfaceContainerLow = lerp(bg, fg, 0.04f),
            surfaceContainer = lerp(bg, fg, 0.07f),
            surfaceContainerHigh = lerp(bg, fg, 0.10f),
            surfaceContainerHighest = lerp(bg, fg, 0.14f),
            inverseSurface = fg,
            inverseOnSurface = bg,
            outline = lerp(fg, bg, 0.5f),
            outlineVariant = lerp(fg, bg, 0.75f),
        )
    }
    if (cards != null) {
        scheme = scheme.copy(
            surfaceContainerLowest = lerp(bg, cards, 0.5f),
            surfaceContainerLow = cards,
            surfaceContainer = cards,
            surfaceContainerHigh = lerp(cards, fg, 0.05f),
            surfaceContainerHighest = lerp(cards, fg, 0.10f),
            surfaceVariant = lerp(cards, fg, 0.06f),
        )
    }
    if (accent != null) {
        scheme = scheme.copy(
            primary = accent,
            onPrimary = readableOn(accent),
            primaryContainer = lerp(bg, accent, 0.35f),
            onPrimaryContainer = readableOn(lerp(bg, accent, 0.35f)),
            secondaryContainer = lerp(bg, accent, 0.25f),
            onSecondaryContainer = readableOn(lerp(bg, accent, 0.25f)),
            surfaceTint = accent,
            inversePrimary = lerp(accent, bg, 0.4f),
        )
    }
    if (accent2 != null) {
        scheme = scheme.copy(
            secondary = accent2,
            onSecondary = readableOn(accent2),
            tertiary = accent2,
            onTertiary = readableOn(accent2),
            tertiaryContainer = lerp(bg, accent2, 0.35f),
            onTertiaryContainer = readableOn(lerp(bg, accent2, 0.35f)),
        )
    }
    return scheme
}

private fun readableOn(color: Color): Color = if (color.luminance() > 0.45f) Color(0xFF111111) else Color(0xFFF5F5F5)

/** Your saved custom themes, and switching between them */
object EggikuCustomThemes {
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(EggikuCustomTheme.serializer())

    fun all(prefs: UiPreferences): List<EggikuCustomTheme> {
        val text = prefs.customThemes().get().takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching { json.decodeFromString(listSerializer, text) }.getOrDefault(emptyList())
    }

    private fun write(prefs: UiPreferences, list: List<EggikuCustomTheme>) {
        prefs.customThemes().set(json.encodeToString(listSerializer, list))
    }

    /** Adds [theme], or replaces the saved theme with the same id */
    fun save(prefs: UiPreferences, theme: EggikuCustomTheme) {
        val list = all(prefs)
        val index = list.indexOfFirst { it.id == theme.id }
        write(prefs, if (index >= 0) list.toMutableList().also { it[index] = theme } else list + theme)
    }

    fun delete(prefs: UiPreferences, id: String) {
        write(prefs, all(prefs).filterNot { it.id == id })
        if (prefs.customThemeActiveId().get() == id) prefs.customThemeActiveId().delete()
        // Its heart goes with it
        prefs.favoriteThemes().set(prefs.favoriteThemes().get() - favoriteKey(id))
    }

    /** Hearted custom themes sit with the hearted built-in themes, as "custom:<id>" */
    fun favoriteKey(id: String) = FAVORITE_PREFIX + id

    /** Your hearted custom themes, in the order you saved them */
    fun favorites(prefs: UiPreferences): List<EggikuCustomTheme> {
        val names = prefs.favoriteThemes().get()
        return all(prefs).filter { favoriteKey(it.id) in names }
    }

    fun toggleFavorite(prefs: UiPreferences, id: String) {
        val key = favoriteKey(id)
        val now = prefs.favoriteThemes().get()
        prefs.favoriteThemes().set(if (key in now) now - key else now + key)
    }

    /** The saved custom theme the app is using, if it's using one */
    fun active(prefs: UiPreferences): EggikuCustomTheme? {
        if (prefs.appTheme().get() != AppTheme.CUSTOM) return null
        val id = prefs.customThemeActiveId().get()
        return all(prefs).firstOrNull { it.id == id }
    }

    private const val FAVORITE_PREFIX = "custom:"

    /** What the Custom theme looks like right now, named after the saved theme it came from */
    fun current(prefs: UiPreferences): EggikuCustomTheme {
        val saved = all(prefs).firstOrNull { it.id == prefs.customThemeActiveId().get() }
        return EggikuCustomTheme(
            id = saved?.id ?: UUID.randomUUID().toString(),
            name = saved?.name.orEmpty(),
            icon = saved?.icon ?: EggikuThemeIcon.FLAME.name,
            seed = prefs.colorTheme().get(),
            style = prefs.customThemeStyle().get().name,
            dark = prefs.customThemeRoles(isDark = true),
            light = prefs.customThemeRoles(isDark = false),
            effect = prefs.customThemeEffect().get(),
        )
    }

    /** Switches the app to [theme]. The caller restarts the screen so it shows */
    fun use(prefs: UiPreferences, theme: EggikuCustomTheme) {
        apply(prefs, theme)
        prefs.appTheme().set(AppTheme.CUSTOM)
    }

    /** Loads the shared Custom palette and effect */
    fun apply(prefs: UiPreferences, theme: EggikuCustomTheme) {
        prefs.colorTheme().set(theme.seed)
        prefs.customThemeStyle().set(theme.paletteStyle)
        prefs.customThemeBackground().set(theme.dark.background)
        prefs.customThemeCards().set(theme.dark.cards)
        prefs.customThemeAccent().set(theme.dark.accent)
        prefs.customThemeAccent2().set(theme.dark.accent2)
        prefs.customThemeText().set(theme.dark.text)
        prefs.customThemeLight().set(theme.light.encode())
        prefs.customThemeEffect().set(theme.effect)
        if (all(prefs).any { it.id == theme.id }) {
            prefs.customThemeActiveId().set(theme.id)
        } else {
            prefs.customThemeActiveId().delete()
        }
    }
}

/**
 * Theme codes for sharing: "EGK1-" and a short run of letters holding every color, the effect,
 * the icon and the name. Also reads eggiku://theme links (the QR code) and the older
 * "eggiku-theme:{…}" codes.
 */
object EggikuThemeCodec {
    private const val PREFIX = "EGK1-"
    private const val LEGACY_PREFIX = "eggiku-theme:"
    private const val LINK = "eggiku://theme?c="
    private const val MAX_NAME_BYTES = 48
    private val json = Json { ignoreUnknownKeys = true }

    private fun colorsOf(theme: EggikuCustomTheme): List<Int> =
        EggikuThemeColorRole.entries.map { theme.dark[it] } + EggikuThemeColorRole.entries.map { theme.light[it] }

    fun encode(theme: EggikuCustomTheme): String {
        val out = ByteArrayOutputStream()
        fun rgb(color: Int) {
            out.write((color shr 16) and 0xFF)
            out.write((color shr 8) and 0xFF)
            out.write(color and 0xFF)
        }
        val colors = colorsOf(theme)
        var mask = 0
        colors.forEachIndexed { i, color -> if (color != 0) mask = mask or (1 shl i) }
        out.write((mask shr 8) and 0xFF)
        out.write(mask and 0xFF)
        colors.filter { it != 0 }.forEach(::rgb)
        rgb(theme.seed)
        out.write(PaletteStyle.entries.indexOf(theme.paletteStyle).coerceAtLeast(0))
        out.write(EggikuEffect.entries.indexOfFirst { it.name == theme.effect } + 1)
        out.write(EggikuThemeIcon.entries.indexOf(theme.iconType))
        val name = theme.name.trim().toByteArray(Charsets.UTF_8)
        out.write(name, 0, minOf(name.size, MAX_NAME_BYTES))
        val body = Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return PREFIX + body
    }

    /** Link for the QR code: opens Eggiku's theme customizer when scanned with the phone's camera */
    fun link(theme: EggikuCustomTheme): String = LINK + encode(theme)

    /** The theme in [text] (a code, a link or an older code), or null if it isn't one */
    fun decode(text: String): EggikuCustomTheme? {
        val trimmed = text.trim()
        if (trimmed.startsWith("eggiku://")) {
            val code = runCatching { Uri.parse(trimmed).getQueryParameter("c") }.getOrNull() ?: return null
            return decode(code)
        }
        if (trimmed.startsWith(LEGACY_PREFIX)) return decodeLegacy(trimmed.removePrefix(LEGACY_PREFIX))
        val start = trimmed.indexOf(PREFIX)
        if (start < 0) return null
        val body = trimmed.substring(start + PREFIX.length)
            .takeWhile { it.isLetterOrDigit() || it == '-' || it == '_' }
        return runCatching { decodeBody(body) }.getOrNull()
    }

    private fun decodeBody(body: String): EggikuCustomTheme? {
        val bytes = Base64.decode(body, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        var pos = 0
        fun byte(): Int = bytes[pos++].toInt() and 0xFF
        fun rgb(): Int = (0xFF shl 24) or (byte() shl 16) or (byte() shl 8) or byte()
        val mask = (byte() shl 8) or byte()
        val count = EggikuThemeColorRole.entries.size
        val colors = List(count * 2) { i -> if ((mask and (1 shl i)) != 0) rgb() else 0 }
        val seed = rgb()
        val style = PaletteStyle.entries.getOrNull(byte()) ?: PaletteStyle.Fidelity
        val effect = EggikuEffect.entries.getOrNull(byte() - 1)
        val icon = EggikuThemeIcon.entries.getOrNull(byte()) ?: EggikuThemeIcon.FLAME
        val name = String(bytes, pos, bytes.size - pos, Charsets.UTF_8)
        fun roles(offset: Int) = EggikuThemeColorRole.entries.foldIndexed(EggikuThemeRoles()) { i, roles, role ->
            roles.with(role, colors[offset + i])
        }
        return EggikuCustomTheme(
            name = name,
            icon = icon.name,
            seed = seed,
            style = style.name,
            dark = roles(0),
            light = roles(count),
            effect = effect?.name.orEmpty(),
        )
    }

    @Serializable
    private data class LegacyThemeFile(
        val version: Int = 1,
        val seed: Int,
        val style: String,
        val background: Int = 0,
        val accent: Int = 0,
        val text: Int = 0,
    )

    private fun decodeLegacy(body: String): EggikuCustomTheme? {
        val file = runCatching { json.decodeFromString(LegacyThemeFile.serializer(), body) }.getOrNull() ?: return null
        val roles = EggikuThemeRoles(background = file.background, accent = file.accent, text = file.text)
        return EggikuCustomTheme(seed = file.seed, style = file.style, dark = roles, light = roles)
    }
}
// KMK <--
