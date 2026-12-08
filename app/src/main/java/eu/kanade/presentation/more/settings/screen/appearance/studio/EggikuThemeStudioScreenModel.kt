package eu.kanade.presentation.more.settings.screen.appearance.studio

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.EggikuCustomTheme
import eu.kanade.presentation.theme.EggikuCustomThemes
import eu.kanade.presentation.theme.EggikuFont
import eu.kanade.presentation.theme.EggikuGuiApply
import eu.kanade.presentation.theme.EggikuThemeCodec
import eu.kanade.presentation.theme.EggikuThemeColorRole
import eu.kanade.presentation.theme.EggikuThemeRoles
import eu.kanade.presentation.theme.eggikuThemeScheme
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.components.material.EggikuBackground
import tachiyomi.presentation.core.components.material.EggikuBackgroundStyle
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuEffectColors
import tachiyomi.presentation.core.components.material.EggikuEffectStrength
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuTextureKind
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.util.UUID

// KMK -->
/**
 * Eggiku theme customizer: holds the theme you're making (the draft) and your Style choices until you
 * save or apply them. Nothing changes in the rest of the app until then. Unsaved work is also kept
 * aside while the app is open, so it comes back if the screen is rebuilt.
 */
class EggikuThemeStudioScreenModel(
    importCode: String?,
    startDark: Boolean,
    private val prefs: UiPreferences = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
) : StateScreenModel<EggikuThemeStudioScreenModel.State>(
    EggikuCustomThemes.current(prefs).let { applied ->
        State(
            draft = UnsavedDraft.theme ?: applied,
            baseline = applied,
            style = UnsavedDraft.style ?: StyleDraft.from(prefs),
            savedStyle = StyleDraft.from(prefs),
            editingDark = UnsavedDraft.editingDark ?: startDark,
            section = UnsavedDraft.section ?: Section.COLORS,
            saved = EggikuCustomThemes.all(prefs),
            activeId = prefs.customThemeActiveId().get().takeIf { prefs.appTheme().get() == AppTheme.CUSTOM },
        )
    },
) {

    enum class Section { COLORS, STYLE, EFFECTS, MOTION, SHARE }

    /** Corners, glass, tab bar, font and spacing: for the whole app, not one theme */
    @Immutable
    data class StyleDraft(
        val corners: EggikuCorners,
        val glass: Boolean,
        val glassStrength: Int,
        val flatTabBar: Boolean,
        val font: EggikuFont,
        val compactLists: Boolean,
        val effects: Boolean,
        val effectStrength: EggikuEffectStrength,
        val effectColors: EggikuEffectColors,
        val backgroundStyle: EggikuBackgroundStyle,
        val backgroundImage: String,
        val backgroundBlur: Int,
        val backgroundDim: Int,
        val textScale: Int,
        val glassTint: Int,
        val glassGrain: Int,
        val topBar: EggikuTopBarStyle,
        val motion: EggikuMotion,
        // KMK -->
        val texture: EggikuTextureKind,
        val textureStrength: Int,
        // KMK <--
    ) {
        /** How many choices differ from [other] */
        fun changesFrom(other: StyleDraft): Int = fields().zip(other.fields()).count { (a, b) -> a != b }

        private fun fields(): List<Any> = listOf(
            corners, glass, glassStrength, flatTabBar, font, compactLists, effects, effectStrength,
            effectColors, backgroundStyle, backgroundImage, backgroundBlur, backgroundDim, textScale, glassTint,
            glassGrain, topBar, motion, texture, textureStrength,
        )

        val background: EggikuBackground?
            get() = EggikuBackground(
                style = backgroundStyle,
                imagePath = backgroundImage.takeIf { it.isNotBlank() },
                blur = backgroundBlur,
                dim = backgroundDim,
            ).takeIf { it.visible }

        companion object {
            fun from(prefs: UiPreferences) = StyleDraft(
                corners = prefs.eggikuCorners().get(),
                glass = prefs.glassEffect().get(),
                glassStrength = prefs.glassStrength().get(),
                flatTabBar = prefs.flatTabBar().get(),
                font = prefs.eggikuFont().get(),
                compactLists = prefs.compactLists().get(),
                effects = prefs.themeEffects().get(),
                effectStrength = prefs.effectStrength().get(),
                effectColors = prefs.effectColors().get(),
                backgroundStyle = prefs.backgroundStyle().get(),
                backgroundImage = prefs.backgroundImage().get(),
                backgroundBlur = prefs.backgroundBlur().get(),
                backgroundDim = prefs.backgroundDim().get(),
                textScale = prefs.textScale().get(),
                glassTint = prefs.glassTint().get(),
                glassGrain = prefs.glassGrain().get(),
                topBar = prefs.topBarStyle().get(),
                motion = EggikuMotion.decode(prefs.eggikuMotion().get()),
                texture = prefs.matteTexture().get(),
                textureStrength = prefs.matteTextureStrength().get(),
            )
        }
    }

    @Immutable
    data class State(
        val draft: EggikuCustomTheme,
        /** The theme as it is in the app right now */
        val baseline: EggikuCustomTheme,
        val style: StyleDraft,
        /** Style as it is in the app right now */
        val savedStyle: StyleDraft,
        val editingDark: Boolean,
        val saved: List<EggikuCustomTheme>,
        val activeId: String?,
        val section: Section = Section.COLORS,
        val picking: EggikuThemeColorRole? = null,
        val canUndo: Boolean = false,
        val canRedo: Boolean = false,
        val covers: List<Manga> = emptyList(),
        val recent: List<Int> = emptyList(),
        val coverSwatches: List<Int> = emptyList(),
        val loadingCover: Boolean = false,
        val imported: Boolean = false,
    ) {
        val roles: EggikuThemeRoles get() = draft.roles(editingDark)
        val isSaved: Boolean get() = saved.any { it.id == draft.id }
        val styleChanged: Boolean get() = style != savedStyle

        /** The theme you're editing as it was last saved; null for a new theme */
        val savedCopy: EggikuCustomTheme?
            get() = saved.firstOrNull { it.id == draft.id } ?: baseline.takeIf { it.id == draft.id }

        /** Things changed since the last save. A new theme counts as one until it's saved */
        val unsavedCount: Int
            get() = (savedCopy?.let { draft.changesFrom(it) } ?: 1) + style.changesFrom(savedStyle)

        val hasUnsaved: Boolean get() = unsavedCount > 0

        /** The app is using the theme you're editing */
        val inUse: Boolean get() = draft.id == activeId
    }

    /** What undo goes back to */
    private data class Snapshot(val theme: EggikuCustomTheme, val style: StyleDraft)

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()

    init {
        importCode?.let(EggikuThemeCodec::decode)?.let { theme ->
            mutableState.update { it.copy(draft = theme, imported = true, section = Section.COLORS) }
        }
        // Keep unsaved work aside, so it isn't lost if this screen is ever rebuilt
        screenModelScope.launch {
            state.collect { s ->
                UnsavedDraft.theme = s.draft.takeIf { it != s.baseline }
                UnsavedDraft.style = s.style.takeIf { s.styleChanged }
                UnsavedDraft.editingDark = s.editingDark
                UnsavedDraft.section = s.section
            }
        }
        screenModelScope.launchIO {
            val covers = getLibraryManga.await()
                .map { it.manga }
                .filter { !it.thumbnailUrl.isNullOrBlank() }
                .sortedByDescending { it.lastUpdate }
                .take(COVER_LIMIT)
            mutableState.update { it.copy(covers = covers) }
        }
    }

    private fun change(block: (EggikuCustomTheme) -> EggikuCustomTheme) {
        mutableState.update { state ->
            val next = block(state.draft)
            if (next == state.draft) return@update state
            pushUndo(state)
            state.copy(draft = next, canUndo = true, canRedo = false)
        }
    }

    /** Remembers how things were before a change; a new change also ends any redo */
    private fun pushUndo(state: State) {
        undoStack.addLast(Snapshot(state.draft, state.style))
        if (undoStack.size > UNDO_LIMIT) undoStack.removeFirst()
        redoStack.clear()
    }

    /** Changes a Style choice. Shown in the customizer only, until you apply or save */
    fun changeStyle(block: (StyleDraft) -> StyleDraft) {
        mutableState.update { state ->
            val next = block(state.style)
            if (next == state.style) return@update state
            pushUndo(state)
            state.copy(style = next, canUndo = true, canRedo = false)
        }
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        val current = state.value
        redoStack.addLast(Snapshot(current.draft, current.style))
        mutableState.value = current.copy(
            draft = previous.theme,
            style = previous.style,
            canUndo = undoStack.isNotEmpty(),
            canRedo = true,
        )
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = state.value
        undoStack.addLast(Snapshot(current.draft, current.style))
        mutableState.value = current.copy(
            draft = next.theme,
            style = next.style,
            canUndo = true,
            canRedo = redoStack.isNotEmpty(),
        )
    }

    /** Puts the theme and Style back the way they were last saved. Undo brings the changes back */
    fun throwAway() {
        val current = state.value
        val back = current.savedCopy ?: current.baseline
        if (back == current.draft && current.style == current.savedStyle) return
        pushUndo(current)
        mutableState.value = current.copy(
            draft = back,
            style = current.savedStyle,
            canUndo = true,
            canRedo = false,
        )
    }

    /** Leaving on purpose: unsaved work isn't brought back next time */
    fun discardUnsaved() = UnsavedDraft.clear()

    /** Writes the Style choices to the app. The caller restarts the screen so they show */
    fun applyStyle() {
        val style = state.value.style
        prefs.eggikuCorners().set(style.corners)
        prefs.glassEffect().set(style.glass)
        prefs.glassStrength().set(style.glassStrength)
        prefs.flatTabBar().set(style.flatTabBar)
        prefs.eggikuFont().set(style.font)
        prefs.compactLists().set(style.compactLists)
        prefs.themeEffects().set(style.effects)
        prefs.effectStrength().set(style.effectStrength)
        prefs.effectColors().set(style.effectColors)
        prefs.backgroundStyle().set(style.backgroundStyle)
        prefs.backgroundImage().set(style.backgroundImage)
        prefs.backgroundBlur().set(style.backgroundBlur)
        prefs.backgroundDim().set(style.backgroundDim)
        prefs.textScale().set(style.textScale)
        prefs.glassTint().set(style.glassTint)
        prefs.glassGrain().set(style.glassGrain)
        prefs.topBarStyle().set(style.topBar)
        prefs.eggikuMotion().set(style.motion.encode())
        prefs.matteTexture().set(style.texture)
        prefs.matteTextureStrength().set(style.textureStrength)
        removeUnusedPictures(style.backgroundImage)
        EggikuGuiApply.afterCustomizerSaved(
            corners = style.corners,
            glass = style.glass,
            glassStrength = style.glassStrength,
            glassTint = style.glassTint,
            flatTabBar = style.flatTabBar,
            compactLists = style.compactLists,
            topBar = style.topBar,
        )
        mutableState.update { it.copy(savedStyle = style) }
    }

    fun setSection(section: Section) = mutableState.update { it.copy(section = section) }

    fun setEditingDark(dark: Boolean) = mutableState.update { it.copy(editingDark = dark) }

    fun dismissImported() = mutableState.update { it.copy(imported = false) }

    fun openPicker(role: EggikuThemeColorRole) = mutableState.update {
        it.copy(picking = role, coverSwatches = emptyList())
    }

    fun closePicker() = mutableState.update { it.copy(picking = null, coverSwatches = emptyList()) }

    /** Sets one color of the mode you're editing; 0 makes it automatic again */
    fun setColor(role: EggikuThemeColorRole, color: Int) {
        val dark = state.value.editingDark
        change { theme -> theme.withRoles(dark, theme.roles(dark).with(role, color)).withSeedFromAccent() }
        if (color != 0) {
            mutableState.update { state ->
                state.copy(recent = (listOf(color) + state.recent.filterNot { it == color }).take(RECENT_LIMIT))
            }
        }
    }

    /**
     * Simple mode's one color: it becomes the accent for dark and light, and everything else goes
     * back to Automatic so it all matches
     */
    fun setSimpleAccent(color: Int) {
        change { theme ->
            theme.copy(dark = EggikuThemeRoles(accent = color), light = EggikuThemeRoles(accent = color))
                .withSeedFromAccent()
        }
        mutableState.update { state ->
            state.copy(recent = (listOf(color) + state.recent.filterNot { it == color }).take(RECENT_LIMIT))
        }
    }

    /** All colors back to automatic, made from the accent */
    fun resetColors() = change { it.copy(dark = EggikuThemeRoles(), light = EggikuThemeRoles()) }

    /** Copies a built-in theme's colors (and its effect, if it has one) */
    fun startFrom(context: Context, theme: AppTheme) {
        fun rolesOf(scheme: ColorScheme) = EggikuThemeRoles(
            background = scheme.background.toArgb(),
            cards = scheme.surfaceContainerLow.toArgb(),
            accent = scheme.primary.toArgb(),
            accent2 = scheme.tertiary.toArgb(),
            text = scheme.onBackground.toArgb(),
        )
        val dark = rolesOf(eggikuThemeScheme(context, theme, isDark = true))
        val light = rolesOf(eggikuThemeScheme(context, theme, isDark = false))
        val effect = EggikuEffect.entries.firstOrNull { it.name == theme.name }?.name
        change { it.copy(dark = dark, light = light, seed = dark.accent, effect = effect ?: it.effect) }
    }

    /** Copies a picture from the phone into the app, as the background you're trying */
    fun setBackgroundPicture(uri: Uri) {
        screenModelScope.launchIO {
            val app = Injekt.get<Application>()
            val bitmap = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PICTURE_SIDE) sample *= 2
                app.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }.getOrNull() ?: return@launchIO
            savePicture(bitmap)
        }
    }

    /** One of your covers as the background */
    fun setBackgroundCover(manga: Manga) {
        screenModelScope.launchIO {
            val app = Injekt.get<Application>()
            val image = withTimeoutOrNull(COVER_TIMEOUT_MS) {
                val request = ImageRequest.Builder(app)
                    .data(manga)
                    .size(PICTURE_SIDE)
                    .allowHardware(false)
                    .build()
                app.imageLoader.execute(request).image
            } ?: return@launchIO
            savePicture(image.toBitmap())
        }
    }

    private fun savePicture(bitmap: Bitmap) {
        val app = Injekt.get<Application>()
        val file = File(app.filesDir, PICTURE_PREFIX + System.currentTimeMillis() + ".jpg")
        val saved = runCatching {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }.getOrDefault(false)
        if (saved) {
            changeStyle {
                it.copy(backgroundStyle = EggikuBackgroundStyle.PICTURE, backgroundImage = file.absolutePath)
            }
        }
    }

    /** Old background pictures nothing uses any more */
    private fun removeUnusedPictures(keep: String) {
        val app = Injekt.get<Application>()
        app.filesDir.listFiles { file -> file.name.startsWith(PICTURE_PREFIX) && file.absolutePath != keep }
            ?.forEach { it.delete() }
    }

    /** Makes a whole theme from a cover's colors */
    fun startFromCover(manga: Manga) {
        screenModelScope.launchIO {
            mutableState.update { it.copy(loadingCover = true) }
            val palette = palette(manga)
            mutableState.update { it.copy(loadingCover = false) }
            if (palette == null) return@launchIO
            val main = palette.vibrantSwatch?.rgb ?: palette.lightVibrantSwatch?.rgb ?: palette.dominantSwatch?.rgb
                ?: return@launchIO
            val soft = palette.lightMutedSwatch?.rgb ?: palette.mutedSwatch?.rgb ?: main
            val deep = palette.darkMutedSwatch?.rgb ?: palette.darkVibrantSwatch?.rgb
                ?: lerp(Color(main), Color.Black, 0.85f).toArgb()

            val darkBg = lerp(Color(deep), Color.Black, 0.55f)
            val darkAccent = readableAccent(Color(main), darkBg)
            val dark = EggikuThemeRoles(
                background = darkBg.toArgb(),
                cards = lerp(darkBg, darkAccent, 0.10f).toArgb(),
                accent = darkAccent.toArgb(),
                accent2 = readableAccent(Color(soft), darkBg).toArgb(),
            )
            val lightBg = lerp(Color(soft), Color.White, 0.86f)
            val lightAccent = readableAccent(Color(palette.darkVibrantSwatch?.rgb ?: main), lightBg)
            val light = EggikuThemeRoles(
                background = lightBg.toArgb(),
                cards = lerp(lightBg, lightAccent, 0.07f).toArgb(),
                accent = lightAccent.toArgb(),
                accent2 = readableAccent(Color(palette.mutedSwatch?.rgb ?: soft), lightBg).toArgb(),
            )
            change { theme ->
                theme.copy(
                    dark = dark,
                    light = light,
                    seed = dark.accent,
                    name = theme.name.ifBlank { manga.title.take(NAME_LIMIT) },
                )
            }
        }
    }

    /** A cover's colors, for the color picker's "Cover" button */
    fun loadCoverSwatches(manga: Manga) {
        screenModelScope.launchIO {
            mutableState.update { it.copy(loadingCover = true) }
            val palette = palette(manga)
            val swatches = listOfNotNull(
                palette?.vibrantSwatch,
                palette?.lightVibrantSwatch,
                palette?.darkVibrantSwatch,
                palette?.mutedSwatch,
                palette?.lightMutedSwatch,
                palette?.darkMutedSwatch,
                palette?.dominantSwatch,
            ).map { it.rgb }.distinct()
            mutableState.update { it.copy(loadingCover = false, coverSwatches = swatches) }
        }
    }

    private suspend fun palette(manga: Manga): Palette? = withIOContext {
        val app = Injekt.get<Application>()
        val image = withTimeoutOrNull(COVER_TIMEOUT_MS) {
            val request = ImageRequest.Builder(app)
                .data(manga)
                .size(256)
                .allowHardware(false)
                .build()
            app.imageLoader.execute(request).image
        } ?: return@withIOContext null
        runCatching { Palette.from(image.toBitmap()).generate() }.getOrNull()
    }

    fun setEffect(effect: EggikuEffect?) = change { it.copy(effect = effect?.name.orEmpty()) }

    fun setName(name: String) = mutableState.update { it.copy(draft = it.draft.copy(name = name.take(NAME_LIMIT))) }

    fun setIcon(icon: String) = change { it.copy(icon = icon) }

    /** Starts a fresh theme: automatic colors made from the current accent */
    fun newTheme() {
        change { EggikuCustomTheme(seed = it.seed, style = it.style) }
        mutableState.update { it.copy(section = Section.COLORS) }
    }

    /** Opens a saved theme for editing */
    fun edit(theme: EggikuCustomTheme) {
        change { theme }
        mutableState.update { it.copy(section = Section.COLORS) }
    }

    fun duplicate(theme: EggikuCustomTheme): EggikuCustomTheme {
        val copy = theme.copy(id = UUID.randomUUID().toString(), name = (theme.name + " 2").take(NAME_LIMIT))
        EggikuCustomThemes.save(prefs, copy)
        refreshSaved()
        return copy
    }

    /** Saves a copy of the theme you're editing and opens the copy */
    fun duplicateAndEdit(defaultName: String) {
        val draft = state.value.draft
        edit(duplicate(draft.copy(name = draft.name.trim().ifBlank { defaultName })))
    }

    fun delete(theme: EggikuCustomTheme) {
        EggikuCustomThemes.delete(prefs, theme.id)
        refreshSaved()
    }

    /** Loads a theme from a code or link; false if it isn't one */
    fun import(code: String): Boolean {
        val theme = EggikuThemeCodec.decode(code) ?: return false
        change { theme }
        mutableState.update { it.copy(section = Section.COLORS, imported = true) }
        return true
    }

    /**
     * Saves the draft to your themes and switches the app to it, along with your Style choices.
     * The caller restarts the screen
     */
    fun saveAndUse(defaultName: String) {
        val theme = state.value.draft.let { it.copy(name = it.name.trim().ifBlank { defaultName }) }
        EggikuCustomThemes.save(prefs, theme)
        EggikuCustomThemes.use(prefs, theme)
        applyStyle()
        mutableState.update { it.copy(draft = theme, baseline = theme, activeId = theme.id, imported = false) }
        refreshSaved()
    }

    /** Saves what you're editing as a new theme, next to the one you started from. The caller restarts the screen */
    fun saveAsNew(defaultName: String) {
        val draft = state.value.draft
        val name = draft.name.trim().let { if (it.isBlank()) defaultName else (it + " 2").take(NAME_LIMIT) }
        mutableState.update { it.copy(draft = draft.copy(id = UUID.randomUUID().toString(), name = name)) }
        saveAndUse(defaultName)
    }

    /** Switches the app to a saved theme (and applies your Style choices). The caller restarts the screen */
    fun use(theme: EggikuCustomTheme) {
        EggikuCustomThemes.use(prefs, theme)
        applyStyle()
        mutableState.update { it.copy(draft = theme, baseline = theme, activeId = theme.id) }
    }

    private fun refreshSaved() = mutableState.update { it.copy(saved = EggikuCustomThemes.all(prefs)) }

    /** Unsaved work, kept while the app is open */
    internal object UnsavedDraft {
        var theme: EggikuCustomTheme? = null
        var style: StyleDraft? = null
        var editingDark: Boolean? = null
        var section: Section? = null

        fun clear() {
            theme = null
            style = null
            editingDark = null
            section = null
        }
    }

    companion object {
        const val NAME_LIMIT = 24
        private const val UNDO_LIMIT = 40
        private const val RECENT_LIMIT = 8
        private const val COVER_LIMIT = 90
        private const val COVER_TIMEOUT_MS = 8_000L
        private const val PICTURE_SIDE = 1600
        private const val PICTURE_PREFIX = "eggiku_bg_"

        /** [color] nudged lighter (on dark) or darker (on light) until it stands out from [background] */
        fun readableAccent(color: Color, background: Color): Color {
            val towards = if (EggikuContrast.luminance(background) < 0.5) Color.White else Color.Black
            var result = color
            repeat(10) {
                if (EggikuContrast.ratio(result, background) >= 3.0) return result
                result = lerp(result, towards, 0.15f)
            }
            return result
        }
    }
}

/** How many things differ from [other]: each color in either mode, the name, icon, effect and palette */
private fun EggikuCustomTheme.changesFrom(other: EggikuCustomTheme): Int {
    val colors = EggikuThemeColorRole.entries.count { dark[it] != other.dark[it] } +
        EggikuThemeColorRole.entries.count { light[it] != other.light[it] }
    // The seed follows the accent, so it only counts on its own
    val seedOnly = if (colors == 0 && seed != other.seed) 1 else 0
    return colors + seedOnly +
        listOf(name.trim() to other.name.trim(), icon to other.icon, effect to other.effect, style to other.style)
            .count { (a, b) -> a != b }
}
// KMK <--
