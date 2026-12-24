package com.webstudio.importer

import java.io.File

/**
 * Menggabungkan [relative] ke [root] dan memastikan hasilnya tetap berada di dalam [root].
 * Melempar IllegalArgumentException jika path keluar dari root (misalnya lewat "..").
 */
fun resolveInside(root: File, relative: String): File {
    val rootPath = root.canonicalPath
    val target = if (relative.isEmpty()) root else File(root, relative)
    val targetPath = target.canonicalPath
    require(targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)) {
        "Path di luar folder project: $relative"
    }
    return target
}
