package org.abolestan.pulsios.ui.state

import org.abolestan.pulsios.export.ShareFormat

internal enum class ShareOutput(val format: ShareFormat) {
    ARCHIVE(ShareFormat.ARCHIVE),
    PLAIN_TEXT(ShareFormat.TEXT),
    HTML(ShareFormat.HTML),
    HAR(ShareFormat.HAR),
}
