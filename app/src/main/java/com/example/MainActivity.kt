package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.IndustryProfiles
import com.example.core.ShiftLockManager
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.components.AtPosNavigationRail
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.FloatingGlassDock
import com.example.ui.components.ShiftPinLockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessPickerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesFinanceScreen
import com.example.ui.screens.KhataScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.PurchasesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsStaffScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WarrantyScreen
import com.example.ui.state.AppScreen
import com.example.ui.state.AppViewModel
import com.example.ui.theme.AtPosTheme
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.PrimaryTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check BEFORE setContent or any ViewModel / Firebase AI Logic call.
        configureAppCheck(this, intent)

        setContent {
            AtPosTheme {
                AtPosRootApp()
            }
        }
    }
}

@Composable
private fun AtPosRootApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(uid = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedShell(uid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val viewModel: AppViewModel = viewModel(
        key = uid,
        factory = AppViewModel.factory(context)
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shiftState by ShiftLockManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.profile?.displayName, state.isSuperAdmin) {
        if (!state.isSuperAdmin) {
            ShiftLockManager.load(
                context,
                state.profile?.displayName?.ifBlank { "Owner" } ?: "Owner"
            )
        }
    }

    LaunchedEffect(state.bannerMessage) {
        if (state.bannerMessage != null) {
            delay(3500)
            viewModel.clearBanner()
        }
    }

    val showPrimaryNav = state.currentScreen in setOf(
        AppScreen.Home,
        AppScreen.Pos,
        AppScreen.Products,
        AppScreen.Reports,
        AppScreen.More
    )
    var hidePosChrome by remember { mutableStateOf(false) }
    LaunchedEffect(state.currentScreen) {
        if (state.currentScreen != AppScreen.Pos) hidePosChrome = false
    }
    val showDockChrome = showPrimaryNav && !hidePosChrome

    val handleSignOut: () -> Unit = {
        viewModel.stopListeners()
        signOutUser(credentialManager, scope)
    }

    if (!showPrimaryNav &&
        state.currentScreen !is AppScreen.Loading &&
        state.currentScreen !is AppScreen.Onboarding &&
        !(state.isSuperAdmin && state.currentScreen is AppScreen.SuperAdmin)
    ) {
        BackHandler { viewModel.navigateBack() }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val activeProfile = remember(state.activeBusiness?.businessType) {
            IndustryProfiles.forBusiness(state.activeBusiness)
        }
        val useRail = maxWidth >= 600.dp && showDockChrome

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                AtPosNavigationRail(
                    currentScreen = state.currentScreen,
                    onSelect = { viewModel.navigateTo(it, clearStack = true) },
                    profile = activeProfile
                )
            }

            val bottomDockPadding = if (showDockChrome && !useRail) 84.dp else 0.dp
            CompositionLocalProvider(LocalBottomDockPadding provides bottomDockPadding) {
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (state.currentScreen) {
                        AppScreen.Loading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = 36.dp),
                                verticalArrangement = Arrangement.Top,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Loading AT POS TRADER...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                com.example.ui.components.ShimmerListPlaceholder(count = 6)
                            }
                        }

                        AppScreen.Onboarding -> OnboardingScreen(
                            busy = state.busy,
                            canGoBack = state.memberships.isNotEmpty(),
                            onBack = { viewModel.navigateBack() },
                            onCreateBusiness = { name, type, phone, addr, city, cur, taxOn, taxRate, footer, refCode ->
                                viewModel.createBusiness(name, type, phone, addr, city, cur, taxOn, taxRate, footer, refCode)
                            }
                        )

                        AppScreen.BusinessPicker -> BusinessPickerScreen(
                            memberships = state.memberships,
                            activeBusinessId = state.activeBusiness?.id,
                            onSelectBusiness = { viewModel.selectBusiness(it) },
                            onCreateNewBusiness = { viewModel.navigateTo(AppScreen.Onboarding) },
                            onSignOut = handleSignOut
                        )

                        AppScreen.Home -> DashboardScreen(
                            state = state,
                            onNavigate = { viewModel.navigateTo(it) },
                            onSmartReorder = { viewModel.navigateToSmartReorder() },
                            onDismissAnnouncement = { viewModel.dismissAnnouncement(it) }
                        )

                        AppScreen.Pos -> PosScreen(
                            state = state,
                            viewModel = viewModel,
                            onChromeVisibilityChange = { visible -> hidePosChrome = !visible }
                        )

                        AppScreen.Products -> ProductsScreen(
                            state = state,
                            viewModel = viewModel
                        )

                        AppScreen.Reports -> ReportsScreen(
                            state = state,
                            viewModel = viewModel
                        )

                        AppScreen.More -> MoreScreen(
                            state = state,
                            onNavigate = { viewModel.navigateTo(it) },
                            onSignOut = handleSignOut
                        )

                        AppScreen.Khata -> KhataScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Purchases -> PurchasesScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Expenses -> ExpensesFinanceScreen(
                            state = state,
                            viewModel = viewModel,
                            initialTab = 0,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Documents -> ExpensesFinanceScreen(
                            state = state,
                            viewModel = viewModel,
                            initialTab = 2,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Warranty -> WarrantyScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.StaffSettings -> SettingsStaffScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Subscription -> SubscriptionScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.Support -> SupportScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() }
                        )

                        AppScreen.SuperAdmin -> SuperAdminScreen(
                            state = state,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onSignOut = handleSignOut
                        )
                    }

                    state.bannerMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 86.dp)
                        ) {
                            FeedbackBanner(
                                message = msg,
                                isError = state.bannerIsError,
                                onDismiss = { viewModel.clearBanner() }
                            )
                        }
                    }
                    if (showDockChrome && !useRail) {
                        FloatingGlassDock(
                            currentScreen = state.currentScreen,
                            onSelect = { viewModel.navigateTo(it, clearStack = true) },
                            profile = activeProfile,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    if (state.initialized && !state.isSuperAdmin && state.platformConfig.maintenanceEnabled) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize().testTag("maintenance_overlay")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.Build,
                    contentDescription = "Under Maintenance",
                    tint = PrimaryTeal,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Scheduled Maintenance",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    state.platformConfig.maintenanceMessage.ifBlank {
                        "AT POS TRADER is currently being upgraded. Your shop data is safe. Please check back shortly."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = handleSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("maintenance_sign_out")
                ) {
                    Text("Sign Out")
                }
            }
        }
    } else if (!state.isSuperAdmin && shiftState.isLocked && shiftState.pinEnabled) {
        val ownerName = state.profile?.displayName?.ifBlank { "Owner" } ?: "Owner"
        val cashiers = remember(ownerName, state.staff) {
            (listOf(ownerName) + state.staff.filter { it.active }.map { it.name }).distinct()
        }
        ShiftPinLockOverlay(
            businessName = state.activeBusiness?.name ?: "AT POS TRADER",
            cashierOptions = cashiers,
            activeCashier = shiftState.activeCashierName
        )
    }
}
