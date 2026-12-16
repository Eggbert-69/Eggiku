package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

// KMK -->
/** Eggiku: an installed extension, so a restore can put it back without the user hunting for it */
@Serializable
data class BackupExtension(
    @ProtoNumber(1) val pkgName: String,
    @ProtoNumber(2) val name: String = "",
)
// KMK <--
