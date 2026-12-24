package com.webstudio.runtime

/**
 * Perintah instalasi dependency untuk package manager yang terdeteksi (PRD 5.9).
 * Mengembalikan null jika tidak ada perintah yang aman untuk dijalankan.
 */
object DependencyPlan {
    fun commandFor(packageManager: String?, hasRequirementsTxt: Boolean): String? = when (packageManager) {
        "npm" -> "npm install"
        "pnpm" -> "pnpm install"
        "yarn" -> "yarn install"
        "composer" -> "composer install"
        "pip" -> if (hasRequirementsTxt) "python3 -m pip install -r requirements.txt" else null
        else -> null
    }
}
