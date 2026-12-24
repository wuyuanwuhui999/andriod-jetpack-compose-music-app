package com.player.music

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.player.music.player.MusicPlayerManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * 应用入口 Application，用于初始化 Hilt 依赖注入
 *
 * 另外监听 Activity 生命周期：App 退到后台 / 退出时上报当前歌曲的播放时长
 * （播放器是全局单例，页面销毁不影响这里的上报）
 */
@HiltAndroidApp
class MusicApplication : Application() {

    @Inject
    lateinit var player: MusicPlayerManager

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                // App 退到后台 / 退出：上报本次已播放时长
                player.reportPlayDuration()
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
