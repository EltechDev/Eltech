package com.rozetka.presentation.ui.dialog

import android.webkit.MimeTypeMap
import java.util.Locale

internal fun isUnsupportedChatVideo(name: String): Boolean {
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.startsWith("video/") == true ||
        extension in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "3g2", "m4v", "mpeg", "mpg", "wmv", "flv", "ts", "mts", "m2ts", "vob", "ogv")
}
