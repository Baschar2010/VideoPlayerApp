package com.baschar.videoplayer

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baschar.videoplayer.ui.PlayerRoute
import com.baschar.videoplayer.ui.PlayerViewModel
import com.baschar.videoplayer.ui.UpdateViewModel
import com.baschar.videoplayer.ui.theme.ThemeMode
import com.baschar.videoplayer.ui.theme.VideoPlayerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The actual bar colours and icon contrast are applied by VideoPlayerTheme so they follow
        // the user's light/dark choice, not just the system setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val preferences = remember {
                getSharedPreferences(UI_PREFERENCES, Context.MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(
                    ThemeMode.fromStorage(preferences.getString(KEY_THEME_MODE, null)),
                )
            }
            VideoPlayerTheme(themeMode = themeMode) {
                val playerViewModel: PlayerViewModel = viewModel()
                val updateViewModel: UpdateViewModel = viewModel()
                PlayerRoute(
                    playerViewModel = playerViewModel,
                    updateViewModel = updateViewModel,
                    themeMode = themeMode,
                    onThemeModeChange = { selected ->
                        themeMode = selected
                        preferences.edit()
                            .putString(KEY_THEME_MODE, selected.name)
                            .apply()
                    },
                )
            }
        }
    }

    companion object {
        private const val UI_PREFERENCES = "ui_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
