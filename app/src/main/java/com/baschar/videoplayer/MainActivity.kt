package com.baschar.videoplayer

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baschar.videoplayer.ui.PlayerRoute
import com.baschar.videoplayer.ui.PlayerViewModel
import com.baschar.videoplayer.ui.UpdateViewModel
import com.baschar.videoplayer.ui.theme.VideoPlayerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
        )
        setContent {
            VideoPlayerTheme {
                val playerViewModel: PlayerViewModel = viewModel()
                val updateViewModel: UpdateViewModel = viewModel()
                PlayerRoute(
                    playerViewModel = playerViewModel,
                    updateViewModel = updateViewModel,
                )
            }
        }
    }
}
