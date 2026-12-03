package com.telemirror.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.telemirror.app.data.*
import com.telemirror.app.ui.*
import com.telemirror.app.vm.AppViewModel
import com.telemirror.app.vm.TeleRoxyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TeleMirrorApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val db by lazy { AppDatabase.get(this) }
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        appScope.launch {
            db.dnsDao().active()?.let { NetworkConfig.activeDns = it.dnsAddress }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TeleMirrorApp
        setContent { RootHost(app) }
    }
}

@Composable
private fun RootHost(app: TeleMirrorApp) {
    var themeKey by remember { mutableStateOf(Prefs.theme()) }
    var locked by remember { mutableStateOf(Prefs.lockEnabled()) }

    TeleMirrorTheme(themeKey) {
        if (locked) {
            LockScreen(onUnlock = { locked = false })
        } else {
            RootNav(app, themeKey, onThemeChange = { themeKey = it }, onLockChanged = {
                locked = Prefs.lockEnabled()
            })
        }
    }
}

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun RootNav(app: TeleMirrorApp, themeKey: String, onThemeChange: (String) -> Unit, onLockChanged: () -> Unit) {
    val nav = rememberNavController()
    val tabs = listOf(
        TabItem("home", "خانه", Icons.Filled.Home),
        TabItem("teleroxy", "TeleRoxy", Icons.Filled.Security),
        TabItem("settings", "تنظیمات", Icons.Filled.Settings)
    )
    val appVm: AppViewModel = viewModel(factory = viewModelFactory { initializer { AppViewModel(app) } })
    val trVm: TeleRoxyViewModel = viewModel(factory = viewModelFactory { initializer { TeleRoxyViewModel(app) } })

    val backstack by nav.currentBackStackEntryAsState()
    val current = backstack?.destination?.route ?: "home"
    val showBar = current in listOf("home", "teleroxy", "settings")

    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(DarkBg, Color(0xFF0F1712), DarkBg))
    )) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { if (showBar) BottomBar(nav, tabs, current) }
        ) { pad ->
            NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
                composable("home") { HomeScreen(vm = appVm, onChannelOpen = { nav.navigate("channel/$it") }) }
                composable("channel/{username}",
                    arguments = listOf(navArgument("username") { type = NavType.StringType })
                ) { entry ->
                    ChannelScreen(vm = appVm, username = entry.arguments?.getString("username") ?: "",
                        onBack = { nav.popBackStack() })
                }
                composable("teleroxy") { TeleRoxyScreen(trVm) }
                composable("settings") {
                    SettingsScreen(vm = appVm, currentTheme = themeKey,
                        onThemeChange = onThemeChange, onLockChanged = onLockChanged)
                }
            }
        }
    }
}

@Composable
private fun BottomBar(nav: androidx.navigation.NavHostController, tabs: List<TabItem>, current: String) {
    Surface(color = DarkSurface.copy(alpha = 0.95f), tonalElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            tabs.forEach { tab ->
                val selected = current == tab.route
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(4.dp)) {
                    FilledIconButton(
                        onClick = { if (!selected) nav.navigate(tab.route) { popUpTo("home"); launchSingleTop = true } },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            contentColor = if (selected) Color.White else TextSecondary
                        )
                    ) { Icon(tab.icon, tab.label) }
                    Spacer(Modifier.height(2.dp))
                    Text(tab.label, style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else TextSecondary)
                }
            }
        }
    }
}
