package eu.kanade.tachiyomi.data.avatar

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

// KMK -->

/** Ready-made avatars for the editor. They only use free items, so anyone can wear any of them. */
object EggikuAvatarLooks {

    class Look(val key: String, val title: StringResource, val avatar: EggikuAvatar)

    val all: List<Look> = listOf(
        Look(
            "ninja",
            KMR.strings.avatar_look_ninja,
            EggikuAvatar(
                body = "trip-peach",
                eyes = "cat-slit",
                hat = "ninja-headband",
                back = "ember-coat",
                held = "sealed-scroll",
                bgColor = "#C9E4FF",
            ),
        ),
        Look(
            "shadow",
            KMR.strings.avatar_look_shadow,
            EggikuAvatar(
                body = "zorp-purple",
                eyes = "power",
                mouth = "flat",
                cheeks = null,
                hat = "shadow-crown",
                back = "ember-coat",
                held = "shadow-daggers",
                bgColor = "#3A3360",
            ),
        ),
        Look(
            "captain",
            KMR.strings.avatar_look_captain,
            EggikuAvatar(
                eyes = "shiny",
                mouth = "grin",
                hat = "captain-straw-hat",
                held = "swirl-fruit",
                bgColor = "#A9DDE6",
            ),
        ),
        Look(
            "fox",
            KMR.strings.avatar_look_fox,
            EggikuAvatar(
                body = "cream",
                eyes = null,
                mouth = null,
                cheeks = null,
                face = "fox-mask",
                hat = "top-knot",
                held = "hunter-dagger",
                bgColor = "#FFC2D4",
            ),
        ),
        Look(
            "oni",
            KMR.strings.avatar_look_oni,
            EggikuAvatar(
                body = "plink-pink",
                eyes = "cat-slit",
                mouth = "grin",
                cheeks = null,
                hat = "oni-horns",
                ear = "moon-tags",
                held = "demon-sword",
                bgColor = "#FFE3C2",
            ),
        ),
        Look(
            "ranger",
            KMR.strings.avatar_look_ranger,
            EggikuAvatar(
                body = "owlet",
                eyes = "shiny",
                back = "ranger-cape",
                held = "hunter-dagger",
                bgColor = "#CDEBC5",
            ),
        ),
        Look(
            "swordsman",
            KMR.strings.avatar_look_swordsman,
            EggikuAvatar(
                eyes = "dots",
                mouth = "flat",
                cheeks = null,
                hat = "golden-spikes",
                held = "wrapped-greatsword",
                back = "ember-coat",
                bgColor = "#D9D3E8",
            ),
        ),
        Look(
            "slime",
            KMR.strings.avatar_look_slime,
            EggikuAvatar(body = "chick", eyes = "happy", mouth = "cheer", held = "slime-buddy", bgColor = "#C9E4FF"),
        ),
        Look(
            "emperor",
            KMR.strings.avatar_look_emperor,
            EggikuAvatar(
                eyes = "dots",
                mouth = "flat",
                hat = "mian-crown",
                clothes = "dragon-robe",
                held = "jian-sword",
                bgPattern = "palace-courtyard",
            ),
        ),
        Look(
            "cultivator",
            KMR.strings.avatar_look_cultivator,
            EggikuAvatar(
                eyes = "shiny",
                hat = "hair-crown",
                clothes = "cultivator-robe",
                back = "silk-ribbon",
                held = "folding-fan",
                bgPattern = "misty-peaks",
            ),
        ),
        Look(
            "festival",
            KMR.strings.avatar_look_festival,
            EggikuAvatar(
                eyes = "happy",
                mouth = "cheer",
                hat = "lion-dance",
                clothes = "tang-jacket",
                held = "tanghulu",
                bgPattern = "lantern-street",
            ),
        ),
        Look(
            "plum-swordsman",
            KMR.strings.avatar_look_plum_swordsman,
            EggikuAvatar(
                eyes = "dots",
                mouth = "flat",
                cheeks = null,
                hat = "top-knot",
                clothes = "mount-hua-robe",
                held = "mount-hua-sword",
                bgPattern = "moon-gate",
            ),
        ),
        Look(
            "hero",
            KMR.strings.avatar_look_hero,
            EggikuAvatar(
                eyes = null,
                mouth = "grin",
                face = "invincible-mask",
                clothes = "invincible-suit",
                bgPattern = "city-rooftop",
            ),
        ),
        Look(
            "estate",
            KMR.strings.avatar_look_estate,
            EggikuAvatar(
                eyes = "happy",
                mouth = "grin",
                clothes = "blacksmith-apron",
                held = "lloyd-shovel",
                bgColor = "#CDEBC5",
            ),
        ),
    )
}
// KMK <--
