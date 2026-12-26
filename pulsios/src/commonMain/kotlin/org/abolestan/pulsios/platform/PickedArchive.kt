package org.abolestan.pulsios.platform

import okio.Path

class PickedArchive(
    val file: Path,
    val name: String,
    val isTemporary: Boolean,
)
