package com.webstudio.preview

import com.webstudio.detection.ProjectKind

/** Cara pratinjau yang dipilih untuk sebuah project. */
sealed interface PreviewChoice {
    /** Server statis di folder project. Tidak membutuhkan runtime. */
    data class Static(val indexFile: String) : PreviewChoice

    /** Dev server dijalankan lewat Runtime Manager. Membutuhkan runtime yang sesuai. */
    data class DevServer(val command: String) : PreviewChoice

    /** Tidak bisa dipratinjau. [reason] menjelaskan penyebabnya dengan jujur. */
    data class Unsupported(val reason: String) : PreviewChoice
}

/** Lebar tampilan pratinjau (PRD 5.13). Null berarti memenuhi layar. */
enum class PreviewDevice(val label: String, val widthDp: Int?) {
    DESKTOP("Desktop", null),
    TABLET("Tablet", 768),
    MOBILE("Mobile", 390),
}

/**
 * Memilih cara pratinjau dari hasil deteksi (PRD 5.3). Tidak pernah mengklaim project berjalan
 * hanya karena file konfigurasinya ada.
 */
object PreviewPlan {

    fun choose(
        kind: ProjectKind,
        packageManager: String?,
        frameworks: List<String>,
        scripts: Set<String>,
        hasIndexHtml: Boolean,
    ): PreviewChoice {
        if (kind == ProjectKind.BACKEND) {
            return PreviewChoice.Unsupported("Project backend belum bisa dipratinjau. Live Preview untuk backend ada di Fase 7.")
        }
        if (kind == ProjectKind.UNKNOWN) {
            return PreviewChoice.Unsupported("Tidak ada framework yang dikenali, jadi tidak ada yang bisa dipratinjau.")
        }
        if (kind == ProjectKind.STATIC) {
            return if (hasIndexHtml) PreviewChoice.Static("index.html")
            else PreviewChoice.Unsupported("File index.html tidak ditemukan.")
        }

        // FRONTEND atau FULLSTACK: butuh dev server jika ada script dev.
        if ("dev" in scripts) {
            val pm = packageManager ?: "npm"
            val command = devCommand(pm, frameworks)
                ?: return PreviewChoice.Unsupported("Package manager $pm belum didukung untuk pratinjau.")
            return PreviewChoice.DevServer(command)
        }
        if (hasIndexHtml) return PreviewChoice.Static("index.html")
        return PreviewChoice.Unsupported("Tidak ada script \"dev\" di package.json, dan tidak ada index.html.")
    }

    /**
     * Perintah dev server yang memakai port dari variabel PORT. Vite dan Next.js tidak membaca PORT secara
     * otomatis, jadi port diteruskan lewat argumen. Tanpa itu, port yang dialokasikan tidak akan pernah aktif.
     */
    fun devCommand(packageManager: String, frameworks: List<String>): String? {
        val base = when (packageManager) {
            "npm" -> "npm run dev"
            "pnpm" -> "pnpm dev"
            "yarn" -> "yarn dev"
            else -> return null
        }
        val portArgs = when {
            "Vite" in frameworks -> "--port \"\$PORT\" --strictPort"
            "Next.js" in frameworks -> "-p \"\$PORT\""
            else -> return base
        }
        val separator = if (packageManager == "npm") " -- " else " "
        return base + separator + portArgs
    }
}
