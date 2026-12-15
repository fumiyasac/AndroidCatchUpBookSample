package com.fumiyasac.minimumkakeibo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.fumiyasac.minimumkakeibo.ui.RootScaffold
import com.fumiyasac.minimumkakeibo.ui.theme.MinimumKakeiboTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MinimumKakeiboTheme { RootScaffold() }
        }
    }
}
