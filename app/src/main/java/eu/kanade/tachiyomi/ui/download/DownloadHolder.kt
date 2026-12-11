package eu.kanade.tachiyomi.ui.download

import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.ItemTouchHelper
import eu.davidea.viewholders.FlexibleViewHolder
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.colorscheme.AndroidViewColorScheme.Companion.setColors
import eu.kanade.presentation.theme.effectiveGui
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.databinding.DownloadItemBinding
import eu.kanade.tachiyomi.util.view.popupMenu
import tachiyomi.presentation.core.components.material.EggikuGui
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Class used to hold the data of a download.
 * All the elements from the layout file "download_item" are available in this class.
 *
 * @param view the inflated view for this holder.
 * @constructor creates a new download holder.
 */
class DownloadHolder(private val view: View, val adapter: DownloadAdapter) :
    FlexibleViewHolder(view, adapter) {

    private val binding = DownloadItemBinding.bind(view)

    init {
        setDragHandleView(binding.reorder)
        binding.menu.setOnClickListener { it.post { showPopupMenu(it) } }
    }

    private lateinit var download: Download

    /**
     * Binds this holder with the given download.
     *
     * @param download The download to bind.
     */
    fun bind(download: Download) {
        this.download = download
        // Update the chapter name.
        binding.chapterTitle.text = download.chapter.name

        // Update the manga title
        binding.mangaFullTitle.text = download.manga.title

        // Update the progress bar and the number of downloaded pages
        val pages = download.pages
        if (pages == null) {
            binding.downloadProgress.progress = 0
            binding.downloadProgress.max = 1
            binding.downloadProgressText.text = ""
        } else {
            binding.downloadProgress.max = pages.size * 100
            notifyProgress()
            notifyDownloadedPages()
        }
        // KMK -->
        binding.downloadProgress.setColors(adapter.colorScheme)
        styleForGui()
        // KMK <--
    }

    // KMK -->
    /** Floating Islands: rounder cards with a soft rim and more air; Aurora: see-through frosted cards */
    private fun styleForGui() {
        val card = binding.root
        val density = card.resources.displayMetrics.density
        val params = card.layoutParams as? ViewGroup.MarginLayoutParams
        when (downloadGui) {
            EggikuGui.FLOATING_ISLANDS -> {
                card.radius = 24 * density
                card.strokeWidth = density.toInt().coerceAtLeast(1)
                card.strokeColor = ColorUtils.setAlphaComponent(card.cardBackgroundColor.defaultColor, 0xFF)
                    .let { ColorUtils.blendARGB(it, android.graphics.Color.WHITE, 0.08f) }
                params?.setMargins((14 * density).toInt(), (5 * density).toInt(), (14 * density).toInt(), (5 * density).toInt())
            }
            EggikuGui.AURORA -> {
                card.radius = 26 * density
                card.strokeWidth = 0
                card.setCardBackgroundColor(
                    ColorUtils.setAlphaComponent(card.cardBackgroundColor.defaultColor, (0.72f * 255).toInt()),
                )
                params?.setMargins((16 * density).toInt(), (3 * density).toInt(), (16 * density).toInt(), (3 * density).toInt())
            }
            EggikuGui.CUSTOM -> Unit
        }
    }
    // KMK <--

    /**
     * Updates the progress bar of the download.
     */
    fun notifyProgress() {
        val pages = download.pages ?: return
        if (binding.downloadProgress.max == 1) {
            binding.downloadProgress.max = pages.size * 100
        }
        binding.downloadProgress.setProgressCompat(download.totalProgress, true)
    }

    /**
     * Updates the text field of the number of downloaded pages.
     */
    fun notifyDownloadedPages() {
        val pages = download.pages ?: return
        binding.downloadProgressText.text = "${download.downloadedImages}/${pages.size}"
    }

    override fun onItemReleased(position: Int) {
        super.onItemReleased(position)
        adapter.downloadItemListener.onItemReleased(position)
        binding.container.isDragged = false
    }

    override fun onActionStateChanged(position: Int, actionState: Int) {
        super.onActionStateChanged(position, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
            binding.container.isDragged = true
        }
    }

    private fun showPopupMenu(view: View) {
        view.popupMenu(
            menuRes = R.menu.download_single,
            initMenu = {
                findItem(R.id.move_to_top).isVisible = bindingAdapterPosition > 1
                findItem(R.id.move_to_bottom).isVisible =
                    bindingAdapterPosition != adapter.itemCount - 1
            },
            onMenuItemClick = {
                adapter.downloadItemListener.onMenuItemClick(bindingAdapterPosition, this)
            },
        )
    }
}

// KMK -->
/** The GUI downloads are drawn in */
private val downloadGui: EggikuGui
    get() = Injekt.get<UiPreferences>().effectiveGui()
// KMK <--
