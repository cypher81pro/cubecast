package pl.cubecast

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.cubecast.ui.C
import pl.cubecast.ui.CalcViewModel
import pl.cubecast.ui.CalculatorScreen
import pl.cubecast.ui.CompetitorsScreen
import pl.cubecast.ui.Screen
import pl.cubecast.ui.SummaryScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: CalcViewModel = viewModel()
            val screen by vm.screen.collectAsStateWithLifecycle()
            val message by vm.message.collectAsStateWithLifecycle()
            val competitors by vm.competitors.collectAsStateWithLifecycle()
            val snackbar = remember { SnackbarHostState() }

            LaunchedEffect(message) {
                val m = message ?: return@LaunchedEffect
                snackbar.showSnackbar(m)
                vm.clearMessage()
            }
            BackHandler(enabled = screen == Screen.SUMMARY || (screen == Screen.COMPETITORS && competitors.isNotEmpty())) {
                vm.screen.value = Screen.CALC
            }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = C.Accent, onPrimary = C.AccentInk, background = C.Bg, surface = C.Card,
                    onSurface = C.Text, onBackground = C.Text,
                ),
            ) {
                Scaffold(containerColor = C.Bg, snackbarHost = { SnackbarHost(snackbar) }) { pad ->
                    Box(Modifier.fillMaxSize().background(C.Bg).padding(pad)) {
                        when (screen) {
                            Screen.CALC -> if (competitors.isEmpty()) CompetitorsScreen(vm) else CalculatorScreen(vm)
                            Screen.COMPETITORS -> CompetitorsScreen(vm)
                            Screen.SUMMARY -> SummaryScreen(vm)
                        }
                    }
                }
            }
        }
    }
}
