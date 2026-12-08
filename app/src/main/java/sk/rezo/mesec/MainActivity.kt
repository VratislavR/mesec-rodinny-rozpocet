package sk.rezo.mesec

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import sk.rezo.mesec.ui.CalculatorScreen
import sk.rezo.mesec.ui.CalculatorsScreen
import sk.rezo.mesec.ui.EditScreen
import sk.rezo.mesec.ui.HomeScreen
import sk.rezo.mesec.ui.MainViewModel
import sk.rezo.mesec.ui.OnboardingScreen
import sk.rezo.mesec.ui.SettingsScreen
import sk.rezo.mesec.ui.TransactionsScreen
import sk.rezo.mesec.ui.theme.MesecTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Horná lišta je vždy tmavozelená, preto svetlé ikony stavového riadku v oboch témach
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // Pri každom návrate do appky doplní opakované platby, ktorých dátum medzitým nastal
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { (application as MesecApp).repository.materialize() }
        }
        setContent { MesecTheme { MesecNavHost() } }
    }
}

private enum class Tab(@param:StringRes val label: Int) {
    HOME(R.string.tab_home),
    TRANSACTIONS(R.string.tab_transactions),
    CALCULATORS(R.string.tab_calculators),
    SETTINGS(R.string.tab_settings),
}

@Composable
private fun TabIcon(tab: Tab) = when (tab) {
    Tab.HOME -> Icon(Icons.Filled.Home, contentDescription = null)
    Tab.TRANSACTIONS -> Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
    Tab.CALCULATORS -> Icon(painterResource(R.drawable.ic_calculate), contentDescription = null)
    Tab.SETTINGS -> Icon(Icons.Filled.Settings, contentDescription = null)
}

@Composable
private fun MesecNavHost() {
    val nav = rememberNavController()
    val repository = (LocalContext.current.applicationContext as MesecApp).repository
    val start = remember { if (repository.plan.state.value.onboarded) "main" else "onboarding" }
    NavHost(nav, startDestination = start) {
        composable("onboarding") {
            val plan by repository.plan.state.collectAsStateWithLifecycle()
            OnboardingScreen(
                initial = plan,
                onFinish = {
                    repository.plan.save(it.copy(onboarded = true))
                    if (nav.previousBackStackEntry != null) nav.popBackStack() else nav.openMain()
                },
            )
        }
        composable("main") {
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory)
            var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
            val add = { nav.navigate("edit/0") }
            val open = { id: Long -> nav.navigate("edit/$id") }
            // Spodná lišta na telefóne, navigačný rail na tablete / rozloženom skladacom
            NavigationSuiteScaffold(
                navigationSuiteItems = {
                    Tab.entries.forEach { t ->
                        item(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { TabIcon(t) },
                            label = { Text(stringResource(t.label)) },
                        )
                    }
                },
            ) {
                when (tab) {
                    Tab.HOME -> HomeScreen(vm, onAdd = add, onOpen = open, onPlan = { nav.navigate("onboarding") }, onAll = { tab = Tab.TRANSACTIONS })
                    Tab.TRANSACTIONS -> TransactionsScreen(vm, onAdd = add, onOpen = open)
                    Tab.CALCULATORS -> CalculatorsScreen(onOpen = { nav.navigate("calc/$it") })
                    Tab.SETTINGS -> SettingsScreen(vm, onGuide = { nav.navigate("onboarding") })
                }
            }
        }
        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            EditScreen(onDone = { nav.popBackStack() })
        }
        composable("calc/{kind}") { entry ->
            CalculatorScreen(kind = entry.arguments?.getString("kind").orEmpty(), onBack = { nav.popBackStack() })
        }
    }
}

/** Zo sprievodcu na hlavnú obrazovku bez návratu späť do sprievodcu. */
private fun NavHostController.openMain() = navigate("main") {
    popUpTo(graph.id) { inclusive = true }
}
