package com.ashwani.timberconnectnative

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TimberTheme { App() } }
    }
}

@Composable
fun TimberTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme())
        darkColorScheme(primary = Color(0xFF7CC486), secondary = Color(0xFFE0A05E))
    else lightColorScheme(primary = Color(0xFF2E5D34), secondary = Color(0xFF8A4F1D))
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun App(vm: AppVM = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var sel by remember { mutableStateOf<Listing?>(null) }
    val tabs = listOf("Timber" to Icons.Default.Home, "Shops" to Icons.Default.Place, "AI Chat" to Icons.Default.Face,
        "Tools" to Icons.Default.Build, "Sell" to Icons.Default.Add)
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, (label, icon) ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i; sel = null },
                    icon = { Icon(icon, contentDescription = label) }, label = { Text(label) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad)) {
            val s = sel
            if (s != null) Detail(s) { sel = null }
            else when (tab) {
                0 -> Home(vm) { sel = it }
                1 -> Shops(vm)
                2 -> Chat(vm)
                3 -> Tools(vm)
                else -> Sell(vm)
            }
        }
    }
}
