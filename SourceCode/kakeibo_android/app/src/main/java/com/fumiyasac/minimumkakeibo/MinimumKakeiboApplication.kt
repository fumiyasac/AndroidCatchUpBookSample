package com.fumiyasac.minimumkakeibo

import android.app.Application
import com.fumiyasac.minimumkakeibo.shared.di.AppContainer
import com.fumiyasac.minimumkakeibo.shared.di.DefaultAppContainer
/**
 * 画面・ViewModel が利用する依存をひとまとめにして保持するエントリ。
 * Hilt は使わず、Application に `container` を1つ持つ素朴なDIにしている。
 */
class MinimumKakeiboApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
