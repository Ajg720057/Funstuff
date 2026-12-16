package com.funstuff.pricecheck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.funstuff.pricecheck.ui.PriceCheckTheme
import com.funstuff.pricecheck.ui.PriceViewModel
import com.funstuff.pricecheck.ui.SearchScreen
import com.funstuff.pricecheck.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PriceCheckTheme {
                val vm: PriceViewModel = viewModel()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                if (showSettings) {
                    BackHandler { showSettings = false }
                    SettingsScreen(vm, onBack = { showSettings = false })
                } else {
                    SearchScreen(vm, onOpenSettings = { showSettings = true })
                }
            }
        }
    }
}
