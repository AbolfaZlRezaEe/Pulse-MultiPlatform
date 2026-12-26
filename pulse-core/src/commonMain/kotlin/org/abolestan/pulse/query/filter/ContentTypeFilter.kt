package org.abolestan.pulse.query.filter

import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_any
import org.abolestan.pulse.resources.inspector_type_css
import org.abolestan.pulse.resources.inspector_type_csv
import org.abolestan.pulse.resources.inspector_type_gif
import org.abolestan.pulse.resources.inspector_type_html
import org.abolestan.pulse.resources.inspector_type_image
import org.abolestan.pulse.resources.inspector_type_javascript
import org.abolestan.pulse.resources.inspector_type_jpeg
import org.abolestan.pulse.resources.inspector_type_json
import org.abolestan.pulse.resources.inspector_type_pdf
import org.abolestan.pulse.resources.inspector_type_png
import org.abolestan.pulse.resources.inspector_type_text
import org.abolestan.pulse.resources.inspector_type_video
import org.abolestan.pulse.resources.inspector_type_webp
import org.abolestan.pulse.resources.inspector_type_xml
import org.jetbrains.compose.resources.StringResource

enum class ContentTypeFilter(
    val title: StringResource,
    val value: String,
) {
    ANY(Res.string.inspector_any, ""),
    JSON(Res.string.inspector_type_json, "application/json"),
    PLAIN_TEXT(Res.string.inspector_type_text, "text/plain"),
    HTML(Res.string.inspector_type_html, "text/html"),
    CSS(Res.string.inspector_type_css, "text/css"),
    CSV(Res.string.inspector_type_csv, "text/csv"),
    JAVASCRIPT(Res.string.inspector_type_javascript, "javascript"),
    XML(Res.string.inspector_type_xml, "xml"),
    PDF(Res.string.inspector_type_pdf, "application/pdf"),
    IMAGE(Res.string.inspector_type_image, "image/"),
    JPEG(Res.string.inspector_type_jpeg, "image/jpeg"),
    PNG(Res.string.inspector_type_png, "image/png"),
    GIF(Res.string.inspector_type_gif, "image/gif"),
    WEBP(Res.string.inspector_type_webp, "image/webp"),
    VIDEO(Res.string.inspector_type_video, "video/"),
}
