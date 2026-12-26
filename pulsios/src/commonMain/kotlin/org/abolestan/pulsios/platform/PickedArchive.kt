package org.abolestan.pulsios.platform

import okio.Path

/** A file the user picked to open. */
class PickedArchive(
    val file: Path,
    val name: String,
    val isTemporary: Boolean,
)
