package com.webstudio

import android.app.Application
import com.webstudio.storage.ProjectStorage
import java.io.File

class WebStudioApp : Application() {
    /** Penyimpanan project tunggal untuk seluruh aplikasi: filesDir/web-studio. */
    val storage: ProjectStorage by lazy { ProjectStorage(File(filesDir, "web-studio")) }
}
