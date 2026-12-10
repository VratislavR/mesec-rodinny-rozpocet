package sk.rezo.mesec

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import sk.rezo.mesec.ui.FundsScreen
import sk.rezo.mesec.ui.GoalsScreen
import sk.rezo.mesec.ui.HomeActions
import sk.rezo.mesec.ui.LockScreen
import sk.rezo.mesec.ui.TrendsScreen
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

/** FragmentActivity kvôli BiometricPrompt; Compose funguje rovnako ako v ComponentActivity. */
class MainActivity : FragmentActivity() {
    private val app get() = application as MesecApp
    /** Požiadavka widgetu „Pridať pohyb“, kým ju navigácia nespracuje. */
    private val addRequest = MutableStateFlow(false)
    private lateinit var prompt: BiometricPrompt

    override fun onCreate(savedInstanceState: Bundle?) {
        // Horná lišta je vždy tmavozelená, preto svetlé ikony stavového riadku v oboch témach
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent?.action == ACTION_ADD) addRequest.value = true
        // Prompt sa vytvára v onCreate, aby sa po otočení obrazovky znovu napojil na rozbehnuté overenie
        prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                app.unlocked.value = true
            }
        })
        // Pri každom návrate do appky doplní opakované platby, ktorých dátum medzitým nastal
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { app.repository.materialize() }
        }
        setContent {
            MesecTheme {
                val plan by app.plan.state.collectAsStateWithLifecycle()
                val unlocked by app.unlocked.collectAsStateWithLifecycle()
                val locked = plan.lock && !unlocked
                var prompted by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(locked) {
                    if (!locked) {
                        prompted = false
                    } else if (!prompted) {
                        prompted = true
                        unlock()
                    }
                }
                Box(Modifier.fillMaxSize()) {
                    val pending by addRequest.collectAsStateWithLifecycle()
                    Box(if (locked) Modifier.clearAndSetSemantics {} else Modifier) {
                        MesecNavHost(pending) { addRequest.value = false }
                    }
                    if (locked) LockScreen(onUnlock = ::unlock)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_ADD) addRequest.value = true
    }

    override fun onStart() {
        super.onStart()
        app.onAppStarted()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.onAppStopped()
    }

    private fun unlock() {
        // Bez zámku obrazovky v telefóne overenie nejde; appku vtedy nezamykáme, aby sa používateľ nezamkol von
        if (BiometricManager.from(this).canAuthenticate(LOCK_AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
            app.unlocked.value = true
            return
        }
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_prompt_title))
                .setAllowedAuthenticators(LOCK_AUTHENTICATORS)
                .build(),
        )
    }

    companion object {
        const val ACTION_ADD = "sk.rezo.mesec.ADD"
        const val LOCK_AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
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
private fun MesecNavHost(addPending: Boolean, onAddHandled: () -> Unit) {
    val nav = rememberNavController()
    val repository = (LocalContext.current.applicationContext as MesecApp).repository
    val start = remember { if (repository.plan.state.value.onboarded) "main" else "onboarding" }
    LaunchedEffect(addPending) {
        if (addPending) {
            if (repository.plan.state.value.onboarded) nav.navigate("edit/0")
            onAddHandled()
        }
    }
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
                    Tab.HOME -> HomeScreen(
                        vm,
                        HomeActions(
                            onAdd = add,
                            onOpen = open,
                            onPlan = { nav.navigate("onboarding") },
                            onAll = { tab = Tab.TRANSACTIONS },
                            onHealth = { nav.navigate("calc/health") },
                            onTrends = { nav.navigate("trends") },
                            onGoals = { nav.navigate("goals") },
                            onFunds = { nav.navigate("funds") },
                        ),
                    )
                    Tab.TRANSACTIONS -> TransactionsScreen(vm, onAdd = add, onOpen = open)
                    Tab.CALCULATORS -> CalculatorsScreen(onOpen = { nav.navigate("calc/$it") })
                    Tab.SETTINGS -> SettingsScreen(vm, onGuide = { nav.navigate("onboarding") })
                }
            }
        }
        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            EditScreen(onDone = { nav.popBackStack() })
        }
        // Ciele a Vývoj zdieľajú MainViewModel hlavnej obrazovky
        composable("goals") { entry ->
            val main = remember(entry) { nav.getBackStackEntry("main") }
            GoalsScreen(viewModel(main, factory = MainViewModel.Factory), onBack = { nav.popBackStack() })
        }
        composable("funds") { entry ->
            val main = remember(entry) { nav.getBackStackEntry("main") }
            FundsScreen(viewModel(main, factory = MainViewModel.Factory), onBack = { nav.popBackStack() })
        }
        composable("trends") { entry ->
            val main = remember(entry) { nav.getBackStackEntry("main") }
            TrendsScreen(viewModel(main, factory = MainViewModel.Factory), onBack = { nav.popBackStack() })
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
