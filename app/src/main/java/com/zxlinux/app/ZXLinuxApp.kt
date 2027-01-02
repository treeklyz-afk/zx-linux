package com.zxlinux.app

import android.app.Application
import com.zxlinux.app.core.AppPreferences
import com.zxlinux.app.core.BotAndTunnelManager
import com.zxlinux.app.core.CloudHubManager
import com.zxlinux.app.core.ErrorLogManager
import com.zxlinux.app.core.FileRepository
import com.zxlinux.app.core.GitHubConnector
import com.zxlinux.app.core.ProjectRepository
import com.zxlinux.app.core.RemoteConfigManager
import com.zxlinux.app.core.StorageAnalyzer
import com.zxlinux.app.core.TermuxSessionManager
import com.zxlinux.app.core.UbuntuBootstrap
import com.zxlinux.app.core.UbuntuEngine
import com.zxlinux.app.core.VideoDownloaderManager
import com.zxlinux.app.core.ZxPackManager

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
    lateinit var zxPackManager: ZxPackManager
        private set
    lateinit var githubConnector: GitHubConnector
        private set
    lateinit var botTunnelManager: BotAndTunnelManager
        private set
    lateinit var videoDownloaderManager: VideoDownloaderManager
        private set
    lateinit var remoteConfigManager: RemoteConfigManager
        private set
    lateinit var termuxSessionManager: TermuxSessionManager
        private set
    lateinit var cloudHubManager: CloudHubManager
        private set

    override fun onCreate() {
        super.onCreate()
        ErrorLogManager.init(this)
        prefs = AppPreferences(this)
        bootstrap = UbuntuBootstrap(this)
        com.zxlinux.sdk.ZxTerminalSdk.setRuntime(
            com.zxlinux.sdk.ZxProotRuntime(
                context = this,
                prefixDir = bootstrap.rootfsDir,
                homeDir = bootstrap.homeDir,
                cacheDir = bootstrap.cacheDir,
                tmpDir = bootstrap.prootTmpDir
            )
        )
        engine = UbuntuEngine(this, bootstrap, prefs)
        fileRepo = FileRepository(this, bootstrap)
        projectRepo = ProjectRepository(bootstrap)
        storageAnalyzer = StorageAnalyzer(bootstrap)
        zxPackManager = ZxPackManager(this, engine, prefs)
        githubConnector = GitHubConnector(engine, prefs)
        botTunnelManager = BotAndTunnelManager(this, engine, prefs)
        videoDownloaderManager = VideoDownloaderManager(this, engine)
        remoteConfigManager = RemoteConfigManager(this)
        termuxSessionManager = TermuxSessionManager(engine)
        cloudHubManager = CloudHubManager(this)
        bootstrap.checkState()
        bootstrap.syncEnvSecrets(prefs.telegramBotToken.value, prefs.githubToken.value)
        zxPackManager.refreshInstalledState()
    }
}
