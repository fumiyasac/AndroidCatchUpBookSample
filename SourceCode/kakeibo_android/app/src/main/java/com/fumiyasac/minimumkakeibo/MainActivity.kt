package com.fumiyasac.minimumkakeibo

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.fumiyasac.minimumkakeibo.data.debug.FixtureSeeder
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeGate
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeLockScreen
import com.fumiyasac.minimumkakeibo.ui.root.RootScaffold
import com.fumiyasac.minimumkakeibo.ui.theme.MinimumKakeiboTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var gate: PasscodeGate

    private val processObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            // アプリが前面に表示されるとき（起動時と、他のアプリから戻ったとき）に呼ばれる。有効ならロックする。
            gate.lockIfEnabled()
            // 覗き見防止フラグも最新のパスコード状態に合わせて付け外しする。
            syncSecureFlag()
        }
    }

    /**
     * 覗き見防止 (`FLAG_SECURE`) をパスコードの有効・無効に合わせる。設定の変更は、次に前面へ戻ったときに反映される。
     * - 有効時: アプリ切替画面に家計簿を映さず、スクリーンショットも禁止する
     * - 無効時: 既定のまま。スクリーンショットを撮れる
     */
    private fun syncSecureFlag() {
        val enabled = (application as MinimumKakeiboApplication).container.passcodeStore.isEnabled()
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Compose の TopAppBar が status bar inset を正しく消費できるよう、
        // エッジ・ツー・エッジを有効化する。system bar は透過にし、アイコンの明暗は
        // 端末のダークモード設定に合わせて切り替わる（アプリの配色は常にライト）。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(0, 0),
            navigationBarStyle = SystemBarStyle.auto(0, 0)
        )
        val container = (application as MinimumKakeiboApplication).container
        gate = PasscodeGate(container.passcodeStore)
        // 覗き見防止はパスコード有効時だけに限定（無効時は開発中もスクリーンショットが撮れる）
        syncSecureFlag()
        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)

        // 開発時のスクリーンショット収集用フィクスチャ投入:
        //   adb shell am start -n com.fumiyasac.minimumkakeibo/.MainActivity --ez seed_fixture true
        //
        // 書き込みは IO ディスパッチャで実行してメインスレッドを塞がない。
        // ViewModel は Repository の Flow を購読しているので、書き込みが完了次第 UI が更新される。
        val seed = intent?.getBooleanExtra("seed_fixture", false) == true
        val initialPeriod: MonthPeriod? = if (seed) {
            CoroutineScope(Dispatchers.IO).launch {
                FixtureSeeder.seed(container.ledgerRepository)
            }
            FixtureSeeder.initialPeriod
        } else {
            null
        }

        setContent {
            MinimumKakeiboTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val state by gate.state.collectAsState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        RootScaffold(initialPeriod = initialPeriod)
                        if (state is PasscodeGate.State.Locked) {
                            PasscodeLockScreen(
                                state = state as PasscodeGate.State.Locked,
                                onSubmit = { gate.tryUnlock(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
    }
}
