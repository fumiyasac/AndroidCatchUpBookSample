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
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeGate
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeLockScreen
import com.fumiyasac.minimumkakeibo.ui.root.RootScaffold
import com.fumiyasac.minimumkakeibo.ui.theme.MinimumKakeiboTheme

class MainActivity : ComponentActivity() {
    private lateinit var gate: PasscodeGate

    private val processObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            // 他のアプリから戻ってきた瞬間。有効ならロック、無効なら解除のまま。
            gate.lockIfEnabled()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Compose の TopAppBar が status bar inset を正しく消費できるよう、
        // エッジ・ツー・エッジを有効化する。system bar は透過にしつつアイコンは
        // ライト/ダークテーマに合わせて自動反転される。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(0, 0),
            navigationBarStyle = SystemBarStyle.auto(0, 0)
        )
        // 覗き見防止: アプリ切替画面のプレビューにも家計簿を映さない
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        gate = PasscodeGate((application as MinimumKakeiboApplication).container.passcodeStore)
        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)

        setContent {
            MinimumKakeiboTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val state by gate.state.collectAsState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        RootScaffold()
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
