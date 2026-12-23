package dev.pulkit.traillog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.pulkit.traillog.ui.ReportsScreen
import dev.pulkit.traillog.ui.ReportsViewModel
import dev.pulkit.traillog.ui.TrailLogTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: ReportsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            TrailLogTheme {
                ReportsScreen(
                    state = state,
                    onAdd = viewModel::add,
                    onResolvedChange = viewModel::setResolved,
                    onRefresh = viewModel::refresh,
                    onOnlineChange = viewModel::setOnline,
                    onTeammateEdit = viewModel::simulateTeammateEdit,
                    onMessageShown = viewModel::messageShown,
                )
            }
        }
    }
}
