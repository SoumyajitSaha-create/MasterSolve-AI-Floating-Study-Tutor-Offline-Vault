package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.AppContainer
import com.example.R
import com.example.ui.screens.HubScreen
import com.example.ui.screens.InAppSolverScreen
import com.example.ui.screens.MasteryScreen
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FocusAmber
import com.example.ui.viewmodel.HubViewModel
import com.example.ui.viewmodel.MasteryViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.VaultViewModel

const val ROUTE_ONBOARDING = "onboarding"
const val ROUTE_HUB = "hub"
const val ROUTE_VAULT = "vault"
const val ROUTE_MASTERY = "mastery"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_SOLVER = "solver"

private data class TopNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_DESTINATIONS = listOf(
    TopNavDestination(ROUTE_HUB, R.string.nav_hub, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tab_hub"),
    TopNavDestination(ROUTE_VAULT, R.string.nav_vault, Icons.Filled.FolderSpecial, Icons.Outlined.FolderSpecial, "nav_tab_vault"),
    TopNavDestination(ROUTE_MASTERY, R.string.nav_mastery, Icons.Filled.Insights, Icons.Outlined.Insights, "nav_tab_mastery"),
    TopNavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_tab_settings")
)

@Composable
fun MasterSolveRoot(
    container: AppContainer,
    initialTabOverride: String? = null,
    onMoveAppToBackground: () -> Unit
) {
    val hubViewModel: HubViewModel = viewModel(factory = HubViewModel.Factory(container))
    val vaultViewModel: VaultViewModel = viewModel(factory = VaultViewModel.Factory(container))
    val masteryViewModel: MasteryViewModel = viewModel(factory = MasteryViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    val onboardingLoaded by hubViewModel.onboardingCompletedState.collectAsStateWithLifecycle()
    val isOnline by hubViewModel.isOnline.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val resolvedOnboarding = onboardingLoaded
    if (resolvedOnboarding == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val startDestination = if (resolvedOnboarding) ROUTE_HUB else ROUTE_ONBOARDING

    LaunchedEffect(initialTabOverride) {
        if (initialTabOverride == "vault") {
            navController.navigate(ROUTE_VAULT) {
                launchSingleTop = true
            }
        }
    }

    val showChrome = currentRoute in setOf(ROUTE_HUB, ROUTE_VAULT, ROUTE_MASTERY, ROUTE_SETTINGS)

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Live Offline Status Banner
                    AnimatedVisibility(visible = !isOnline && showChrome) {
                        Surface(
                            color = FocusAmber.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.offline_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = FocusAmber,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {
                            composable(ROUTE_ONBOARDING) {
                                OnboardingWizardScreen(
                                    container = container,
                                    hubViewModel = hubViewModel,
                                    onContinueToHub = {
                                        navController.navigate(ROUTE_HUB) {
                                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                                        }
                                    },
                                    onLaunchedFloatingTutor = {
                                        navController.navigate(ROUTE_HUB) {
                                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                                        }
                                        onMoveAppToBackground()
                                    }
                                )
                            }
                            composable(ROUTE_HUB) {
                                HubScreen(
                                    container = container,
                                    viewModel = hubViewModel,
                                    onOpenSolverScreen = { navController.navigate(ROUTE_SOLVER) },
                                    onOpenVaultTab = { navigateTopTab(ROUTE_VAULT) },
                                    onOpenMasteryTab = { navigateTopTab(ROUTE_MASTERY) }
                                )
                            }
                            composable(ROUTE_VAULT) {
                                VaultScreen(
                                    viewModel = vaultViewModel,
                                    onOpenQuestionDetail = { navController.navigate(ROUTE_SOLVER) }
                                )
                            }
                            composable(ROUTE_MASTERY) {
                                MasteryScreen(
                                    viewModel = masteryViewModel,
                                    onOpenQuestionReview = { navController.navigate(ROUTE_SOLVER) }
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    onReopenWizard = {
                                        navController.navigate(ROUTE_ONBOARDING) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_SOLVER) {
                                InAppSolverScreen(
                                    container = container,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
