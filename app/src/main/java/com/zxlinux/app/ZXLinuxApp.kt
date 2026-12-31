package com.zxlinux.app

import android.app.Application
import com.zxlinux.app.core.AppPreferences
import com.zxlinux.app.core.FileRepository
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.StorageAnalyzer
import com.zxlinux.app.core.UbuntuBootstrap
import com.zxlinux.app.core.UbuntuEngine

class ZXLinuxApp : Application() {
    lateinit var prefs: AppPreferences
        private set
    lateinit var bootstrap: UbuntuBootstrap
        private set
    lateinit var engine: UbuntuEngine
        private set
    lateinit var fileRepo: FileRepository
        private set
    lateinit var projectRepo: ProjectRepository
        private set
    lateinit var storageAnalyzer: StorageAnalyzer
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        bootstrap = UbuntuBootstrap(this)
        engine = UbuntuEngine(this, bootstrap, prefs)
        fileRepo = FileRepository(this, bootstrap)
        projectRepo = ProjectRepository(bootstrap)
        storageAnalyzer = StorageAnalyzer(bootstrap)
        bootstrap.checkState()
    }
}
