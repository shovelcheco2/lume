package io.github.shovelcheco2.lume.core.media.vault

import androidx.core.content.FileProvider
import io.github.shovelcheco2.lume.core.media.R

/**
 * Serves vault files to the app's own viewer and players, and to an app a hidden item is shared with (only through a
 * temporary grant: the provider is not exported).
 */
class VaultFileProvider : FileProvider(R.xml.vault_paths)
