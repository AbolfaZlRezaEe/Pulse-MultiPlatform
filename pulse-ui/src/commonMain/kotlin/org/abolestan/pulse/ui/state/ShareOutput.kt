package org.abolestan.pulse.ui.state

import org.abolestan.pulse.export.ShareFormat

enum class ShareOutput(val format: ShareFormat) {
    ARCHIVE(ShareFormat.ARCHIVE),
    PLAIN_TEXT(ShareFormat.TEXT),
    HTML(ShareFormat.HTML),
    HAR(ShareFormat.HAR),
}
