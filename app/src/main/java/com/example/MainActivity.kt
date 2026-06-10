@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.Customer
import com.example.data.model.Transaction
import com.example.ui.AssetViewModel
import com.example.ui.components.CollectionsBarChart
import com.example.ui.components.OutstandingDonutChart
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val viewModel: AssetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            MyApplicationTheme(darkTheme = isDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AssetNavigationHost(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun AssetNavigationHost(viewModel: AssetViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Observe flow triggers for feedback toast alerts
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        // --- splash ---
        composable("splash") {
            SplashScreen(viewModel, onNavigate = { route ->
                navController.navigate(route) {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }

        // --- auth ---
        composable("auth") {
            AuthScreen(viewModel, onAuthSuccess = {
                navController.navigate("dashboard") {
                    popUpTo("auth") { inclusive = true }
                }
            })
        }

        // --- dashboard ---
        composable("dashboard") {
            DashboardMainContainer(viewModel, navController)
        }

        // --- customer details ---
        composable(
            route = "customer_details/{customerId}",
            arguments = listOf(navArgument("customerId") { type = NavType.IntType })
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getInt("customerId") ?: 0
            LaunchedEffect(customerId) {
                viewModel.selectCustomer(customerId)
            }
            CustomerDetailsScreen(
                viewModel = viewModel,
                customerId = customerId,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // --- audit activity logs ---
        composable("logs") {
            ActivityLogsScreen(viewModel, onBack = { navController.popBackStack() })
        }
    }
}

// --- SCREEN 1: SPLASH SCREEN ---
@Composable
fun SplashScreen(viewModel: AssetViewModel, onNavigate: (String) -> Unit) {
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2000) // Beautiful splash entrance delay
        if (currentUserId != -1) {
            onNavigate("dashboard")
        } else {
            onNavigate("auth")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Elegant Ledger logo container
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = "Asset Logo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "ASSET",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 4.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Premium Digital Credit & Ledger Book",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(24.dp)
            )
        }

        // Footer version brand
        Text(
            text = "v1.0.0 • Offline-First Secure Encryption",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        )
    }
}

// --- SCREEN 2: AUTH SCREEN (LOGIN / REGISTER) ---
@Composable
fun AuthScreen(viewModel: AssetViewModel, onAuthSuccess: () -> Unit) {
    var isLoginMode by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Lock",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        CircleShape
                    )
                    .padding(16.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isLoginMode) viewModel.t("welcome_back") else viewModel.t("create_account"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = if (isLoginMode) viewModel.t("manage_credits_securely") else viewModel.t("double_entry_bookkeeping"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
            )

            if (authError != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = authError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (!isLoginMode) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(viewModel.t("full_name")) },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_name_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(viewModel.t("email_optional")) },
                    leadingIcon = { Icon(Icons.Default.Email, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = mobile,
                onValueChange = { if (it.length <= 10) mobile = it },
                label = { Text(viewModel.t("mobile_number")) },
                leadingIcon = { Icon(Icons.Default.Phone, null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_mobile_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 4) pin = it },
                label = { Text(viewModel.t("security_pin")) },
                leadingIcon = { Icon(Icons.Default.Fingerprint, null) },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_pin_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (isLoginMode) {
                        viewModel.login(mobile, pin, onAuthSuccess)
                    } else {
                        viewModel.register(name, mobile, pin, email, onAuthSuccess)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isLoginMode) viewModel.t("secure_login") else viewModel.t("register_pin"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = { isLoginMode = !isLoginMode },
                modifier = Modifier.testTag("toggle_auth_mode")
            ) {
                Text(
                    text = if (isLoginMode) viewModel.t("new_to_asset") else viewModel.t("have_account")
                )
            }
        }
    }
}

// --- CONTAINER: MAIN CONTAINER (WITH BOTTOM BAR NAV DESIGN) ---
@Composable
fun DashboardMainContainer(viewModel: AssetViewModel, navController: androidx.navigation.NavHostController) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(if (selectedTab == 0) Icons.Filled.Dashboard else Icons.Outlined.Dashboard, "Dashboard") },
                    label = { Text(viewModel.t("home")) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(if (selectedTab == 1) Icons.Filled.People else Icons.Outlined.People, "Customers") },
                    label = { Text(viewModel.t("customers")) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(if (selectedTab == 2) Icons.Filled.Analytics else Icons.Outlined.Analytics, "Stats") },
                    label = { Text(viewModel.t("reports")) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(if (selectedTab == 3) Icons.Filled.Settings else Icons.Outlined.Settings, "Settings") },
                    label = { Text(viewModel.t("settings")) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> DashboardHomeScreen(viewModel, onNavigateToCustomers = { selectedTab = 1 }, onNavigateToCustomerDetails = { id ->
                    navController.navigate("customer_details/$id")
                }, onShowLogs = {
                    navController.navigate("logs")
                })
                1 -> CustomerManagementScreen(viewModel, onSelectCustomer = { id ->
                    navController.navigate("customer_details/$id")
                })
                2 -> ReportsAnalyticsScreen(viewModel)
                3 -> SettingsScreen(viewModel)
            }
        }
    }
}// --- SUB-SCREEN 0: DASHBOARD HOME TAB ---
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardHomeScreen(
    viewModel: AssetViewModel,
    onNavigateToCustomers: () -> Unit,
    onNavigateToCustomerDetails: (Int) -> Unit,
    onShowLogs: () -> Unit
) {
    val user by viewModel.loggedInUser.collectAsStateWithLifecycle()
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val outstandingAmount by viewModel.totalOutstanding.collectAsStateWithLifecycle()
    val totalCredit by viewModel.totalCreditGiven.collectAsStateWithLifecycle()
    val totalReceived by viewModel.totalPaymentsReceived.collectAsStateWithLifecycle()
    val syncText by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isOnline by viewModel.networkConnected.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    var showAddCustomerDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // App Header Bar (MD3 Sleek Style)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Soft rounded avatar with white letter "A"
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = Color(0xFF6750A4),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "A",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                    Column {
                        Text(
                            text = viewModel.t("app_name"),
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = Color(0xFF1D1B20),
                            letterSpacing = (-0.5).sp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onShowLogs,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Transparent, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search logs",
                            tint = Color(0xFF1D1B20)
                        )
                    }
                    
                    // Profile image or clean initial letter badge bounded by 2px primary border
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color.White, CircleShape)
                            .border(2.dp, Color(0xFF6750A4), CircleShape)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (user?.name ?: "AS").split(" ").map { it.take(1) }.joinToString("").take(2).uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF381E72)
                        )
                    }
                }
            }
        }

        // Operational Sync panel
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7)),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE7E0EC)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (isOnline) Color(0xFF006A60) else Color(0xFFB3261E), CircleShape)
                        )
                        Text(
                            text = syncText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF49454F)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.triggerManualSync() },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            Icons.Filled.Sync,
                            contentDescription = "Manual Cloud Sync",
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFF6750A4)
                        )
                    }
                }
            }
        }

        // Summary Dashboard Card
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(Color(0xFF6750A4), Color(0xFF4F378B))
                            )
                        )
                        .padding(24.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = viewModel.t("total_net_balance"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = Color(0xFFD0BCFF)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "₹$outstandingAmount",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    color = Color.White
                                )
                            }
                            // Date/Month Pill Badge inside Card
                            val currentMonth = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date())
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF4F378B), RoundedCornerShape(50.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = currentMonth,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // Thin custom card separator
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFF5D439C))
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Column 1: You'll Give
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = viewModel.t("you_give"),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = Color(0xFFD0BCFF)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "₹$totalCredit",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFD8E4) // soft pink contrast
                                )
                            }
                            
                            // Vertical Separator
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(40.dp)
                                    .background(Color(0xFF5D439C))
                            )
                            
                            Spacer(modifier = Modifier.width(16.dp))

                            // Column 2: You'll Get
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = viewModel.t("you_get"),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = Color(0xFFD0BCFF)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "₹$totalReceived",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB2F0E0) // soft mint contrast
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row (Elegant Fab-style buttons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Add Credit Button
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8DEF8)),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable { onNavigateToCustomers() }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = viewModel.t("add_credit"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D192B)
                        )
                    }
                }

                // Received Button
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFD3E4FF)),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable { onNavigateToCustomers() }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = viewModel.t("received"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF001D35)
                        )
                    }
                }

                // + Customer Button
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCAC4D0)),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable { showAddCustomerDialog = true }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = viewModel.t("plus_customer"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF49454F)
                        )
                    }
                }
            }
        }

        // Recent Activity / Transactions Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = viewModel.t("recent_activity"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = Color(0xFF49454F)
                )
                Text(
                    text = viewModel.t("view_all"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF6750A4),
                    style = androidx.compose.ui.text.TextStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                    modifier = Modifier.clickable { onNavigateToCustomers() }
                )
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE7E0EC))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.FindInPage,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = Color(0xFF49454F).copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = viewModel.t("no_recent_activity"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D1B20)
                        )
                        Text(
                            text = viewModel.t("no_recent_activity_desc"),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = Color(0xFF49454F),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        } else {
            items(transactions.take(5)) { transaction ->
                val associatedCustomer = customers.find { it.id == transaction.customerId }
                TransactionRowItem(
                    transaction = transaction,
                    customerName = associatedCustomer?.name ?: "Customer",
                    onClick = {
                        onNavigateToCustomerDetails(transaction.customerId)
                    }
                )
            }
        }
    }

    if (showAddCustomerDialog) {
        AddCustomerDialog(
            viewModel = viewModel,
            onDismiss = { showAddCustomerDialog = false }
        )
    }
}

// --- SUB-SCREEN 1: CUSTOMER MANAGEMENT TAB ---
@Composable
fun CustomerManagementScreen(viewModel: AssetViewModel, onSelectCustomer: (Int) -> Unit) {
    val customers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val searchStr by viewModel.searchCustomerQuery.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Filled.Add, viewModel.t("add_customer"))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text(
                text = viewModel.t("customers"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = searchStr,
                onValueChange = { viewModel.searchCustomerQuery.value = it },
                label = { Text(viewModel.t("search_customer_hint")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .testTag("customer_search_input"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            if (customers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Contacts,
                            null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchStr.isNotBlank()) "No matching customers found" else "No customers on file",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap + below to expand your ledger book.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(customers) { customer ->
                        val customerTrans = transactions.filter { it.customerId == customer.id }
                        var balance = 0.0
                        customerTrans.forEach {
                            if (it.type == "credit") balance += it.amount
                            else balance -= it.amount
                        }

                        CustomerCardItem(
                            customer = customer,
                            balance = balance,
                            onClick = { onSelectCustomer(customer.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomerDialog(
            viewModel = viewModel,
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
fun CustomerCardItem(customer: Customer, balance: Double, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("customer_card_${customer.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = customer.name.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = customer.name,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = customer.mobile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (balance > 0) "Outstanding" else if (balance < 0) "Advance" else "Settled",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "₹${Math.abs(balance)}",
                    fontWeight = FontWeight.Bold,
                    color = if (balance > 0) Color(0xFFFF5252) else if (balance < 0) Color(0xFF69F0AE) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// --- SCREEN 3: CUSTOMER DETAILS SCREEN (LEDGER CONTROL SHEET) ---
@Composable
fun CustomerDetailsScreen(
    viewModel: AssetViewModel,
    customerId: Int,
    onBack: () -> Unit
) {
    val customer by viewModel.selectedCustomer.collectAsStateWithLifecycle()
    val transactions by viewModel.selectedCustomerTransactions.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }
    var showTransactionDialog by remember { mutableStateOf(false) }
    var transactionType by remember { mutableStateOf("credit") } // "credit" or "payment"
    var showReminderDialog by remember { mutableStateOf(false) }

    if (customer == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentCustomer = customer!!

    var totalCredit = 0.0
    var totalPayments = 0.0
    transactions.forEach {
        if (it.type == "credit") totalCredit += it.amount
        else totalPayments += it.amount
    }
    val balance = totalCredit - totalPayments

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentCustomer.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, "Edit")
                    }
                    IconButton(onClick = {
                        viewModel.deleteCustomer(currentCustomer) {
                            onBack()
                        }
                    }) {
                        Icon(Icons.Default.Delete, "Delete", tint = Color(0xFFFF5252))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Customer Header Stat block
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (balance > 0) "CUSTOMER OWES YOU" else if (balance < 0) "YOU OWE CUSTOMER" else "ALL CLEAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "₹${Math.abs(balance)}",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (balance > 0) Color(0xFFFF5252) else if (balance < 0) Color(0xFF69F0AE) else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Phone: ${currentCustomer.mobile} • ${currentCustomer.address}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Reminders row tool
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payment Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { showReminderDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null, 
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Remind Now", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                }
            }

            // Bottom Actions triggers (Add Credit / Add Payment)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        transactionType = "credit"
                        showTransactionDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("give_credit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.ArrowOutward, null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Give Credit", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        transactionType = "payment"
                        showTransactionDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("receive_payment_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF69F0AE), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.CallReceived, null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recv Payment", fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Ledger Book Entries",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No transactions logged for this client.")
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(transactions) { trans ->
                        DetailTransactionRow(
                            transaction = trans,
                            onDelete = { viewModel.deleteTransaction(trans) }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditCustomerDialog(
            customer = currentCustomer,
            viewModel = viewModel,
            onDismiss = { showEditDialog = false }
        )
    }

    if (showTransactionDialog) {
        RecordLedgerDialog(
            customerId = currentCustomer.id,
            type = transactionType,
            viewModel = viewModel,
            onDismiss = { showTransactionDialog = false }
        )
    }

    if (showReminderDialog) {
        ReminderManagerDialog(
            customer = currentCustomer,
            viewModel = viewModel,
            onDismiss = { showReminderDialog = false }
        )
    }
}

fun colorAvatarByName(name: String): Pair<Color, Color> {
    val rawHash = name.hashCode()
    val hash = if (rawHash < 0) -rawHash else rawHash
    return when (hash % 3) {
        0 -> Pair(Color(0xFFD0BCFF), Color(0xFF381E72)) // Ramesh / Purple
        1 -> Pair(Color(0xFFB2F0E0), Color(0xFF003735)) // Kiran / Mint
        else -> Pair(Color(0xFFD3E4FF), Color(0xFF001D35)) // Sunil / Blue
    }
}

@Composable
fun currentColorToUse(): Modifier = Modifier

@Composable
fun TransactionRowItem(
    transaction: Transaction,
    customerName: String,
    onClick: () -> Unit
) {
    val dateStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(transaction.createdAt))
    val (avatarBg, avatarText) = colorAvatarByName(customerName)
    val initials = customerName.split(" ").mapNotNull { it.firstOrNull() }.joinToString("").take(2).uppercase()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE7E0EC))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Round Avatar Circle of initials
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(avatarBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = avatarText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
                
                Column {
                    Text(
                        text = customerName,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D1B20),
                        fontSize = 15.sp
                    )
                    Text(
                        text = "$dateStr • ${if (transaction.note.isNotBlank()) transaction.note else "Bookkeeping Detail"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF49454F),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            
            Column(horizontalAlignment = Alignment.End) {
                val isCredit = transaction.type == "credit"
                Text(
                    text = if (isCredit) "- ₹${transaction.amount}" else "+ ₹${transaction.amount}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = if (isCredit) Color(0xFFB3261E) else Color(0xFF006A60)
                )
                Text(
                    text = if (isCredit) "CREDIT" else "RECEIVED",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF49454F).copy(alpha = 0.8f),
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun DetailTransactionRow(transaction: Transaction, onDelete: () -> Unit) {
    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(transaction.createdAt))
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (transaction.type == "credit") "Credit Given" else "Payment Received",
                    fontWeight = FontWeight.Bold,
                    color = if (transaction.type == "credit") Color(0xFFFF5252) else Color(0xFF69F0AE)
                )
                Text(text = dateStr, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (transaction.note.isNotBlank()) {
                    Text(text = transaction.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
                if (!transaction.attachmentPath.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AttachFile, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(transaction.attachmentPath, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "₹${transaction.amount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (transaction.type == "credit") Color(0xFFFF5252) else Color(0xFF69F0AE)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, null, tint = Color(0xFFFF5252).copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

// --- SCREEN 4: REPORTS AND ANALYTICS ---
@Composable
fun ReportsAnalyticsScreen(viewModel: AssetViewModel) {
    val totalCredit by viewModel.totalCreditGiven.collectAsStateWithLifecycle()
    val totalPayments by viewModel.totalPaymentsReceived.collectAsStateWithLifecycle()
    val outstandingAmount by viewModel.totalOutstanding.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = viewModel.t("reports"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            IconButton(onClick = {
                viewModel.shareCsvReport { csv ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "Asset_Ledger_Report.csv")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Ledger CSV"))
                }
            }) {
                Icon(Icons.Default.Share, viewModel.t("reports"), tint = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // High visual charts matching report criteria
        CollectionsBarChart(
            creditAmount = totalCredit,
            paymentAmount = totalPayments,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutstandingDonutChart(
            outstanding = outstandingAmount,
            totalCredit = totalCredit,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

// --- SCREEN 5: SETTINGS SCREEN ---
@Composable
fun SettingsScreen(viewModel: AssetViewModel) {
    val user by viewModel.loggedInUser.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var backupStringInput by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
    ) {
        Text(
            text = viewModel.t("settings"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Profile Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = user?.name?.take(1)?.uppercase() ?: "A",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = user?.name ?: viewModel.t("business_id_manager"),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = user?.mobile ?: viewModel.t("offline_profile_active"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { showEditProfileDialog = true }) {
                    Icon(Icons.Default.Edit, viewModel.t("edit_profile"))
                }
            }
        }

        Text(
            text = viewModel.t("preferences"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        // Preferred Language Row Selectors
        Text(
            text = viewModel.t("preferred_language"),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )
        Text(
            text = viewModel.t("language_desc"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            com.example.ui.Localization.languages.forEach { lang ->
                val isSelected = currentLang == lang.code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            color = if (isSelected) Color(0xFFE8DEF8) else Color.White,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color(0xFF6750A4) else Color(0xFFE7E0EC),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { viewModel.selectLanguage(lang.code) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lang.name.split(" ").first(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isSelected) Color(0xFF1D192B) else Color(0xFF49454F)
                    )
                }
            }
        }

        // Dark/Light toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DarkMode, null)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(viewModel.t("dark_mode"), fontWeight = FontWeight.Bold)
                    Text(viewModel.t("dark_mode_desc"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(
                checked = isDark,
                onCheckedChange = { viewModel.isDarkTheme.value = it }
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        Text(
            text = viewModel.t("backup_local_sync"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        // Export backup
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    viewModel.exportDatabaseBackup { json ->
                        // Copy to clipboard
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Asset Backup", json)
                        clipboard.setPrimaryClip(clip)
                        Toast
                            .makeText(
                                context,
                                "Backup JSON representation copied to clipboard!",
                                Toast.LENGTH_LONG
                             )
                            .show()
                    }
                }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Backup, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(viewModel.t("generate_backup"), fontWeight = FontWeight.Bold)
                Text(viewModel.t("generate_backup_desc"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Restore backup
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showImportDialog = true }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.SettingsBackupRestore, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(viewModel.t("restore_database"), fontWeight = FontWeight.Bold)
                Text(viewModel.t("restore_database_desc"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Log out
        Button(
            onClick = {
                viewModel.logout {
                    // Navigate to auth
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp)
                .height(48.dp)
        ) {
            Icon(Icons.Default.Logout, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(viewModel.t("logout_session"), fontWeight = FontWeight.Bold)
        }
    }

    if (showEditProfileDialog && user != null) {
        var pName by remember { mutableStateOf(user!!.name) }
        var pPin by remember { mutableStateOf("") }
        var pEmail by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text(viewModel.t("edit_business_profile")) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pName,
                        onValueChange = { pName = it },
                        label = { Text(viewModel.t("business_owner_name")) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pPin,
                        onValueChange = { pPin = it },
                        label = { Text(viewModel.t("new_pin_placeholder")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val passPin = pPin.takeIf { it.isNotBlank() && it.length == 4 }
                    viewModel.updateProfile(pName, pEmail, null, passPin) {
                        showEditProfileDialog = false
                    }
                }) {
                    Text(viewModel.t("save_changes"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(viewModel.t("cancel"))
                }
            }
        )
    }

    if (showImportDialog) {
        var importBackupStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(viewModel.t("restore_ledger_backup")) },
            text = {
                Column {
                    Text(viewModel.t("paste_backup_json"), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                    OutlinedTextField(
                        value = importBackupStr,
                        onValueChange = { importBackupStr = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        label = { Text(viewModel.t("backup_json_label")) }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.restoreDatabaseBackup(importBackupStr)
                    showImportDialog = false
                }) {
                    Text(viewModel.t("restore_ledger_now"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(viewModel.t("cancel"))
                }
            }
        )
    }
}

// --- SCREEN 6: AUDIT HISTORIC LOGS SCREEN ---
@Composable
fun ActivityLogsScreen(viewModel: AssetViewModel, onBack: () -> Unit) {
    val logs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.t("audit_logs_title"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No activities logged yet.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                items(logs) { log ->
                    val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(log.timestamp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(text = log.action, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(text = timeStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}


// --- SUPPORT DIALOGS CONTAINER ---

@Composable
fun AddCustomerDialog(viewModel: AssetViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(viewModel.t("add_customer")) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(viewModel.t("customer_name")) },
                    modifier = Modifier.testTag("customer_name_field"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { if (it.length <= 10) mobile = it },
                    label = { Text(viewModel.t("mobile_number")) },
                    modifier = Modifier.testTag("customer_mobile_field"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(viewModel.t("address_label")) },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(viewModel.t("notes")) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.addCustomer(name, mobile, address, notes) {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text(viewModel.t("submit"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(viewModel.t("cancel"))
            }
        }
    )
}

@Composable
fun EditCustomerDialog(customer: Customer, viewModel: AssetViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(customer.name) }
    var mobile by remember { mutableStateOf(customer.mobile) }
    var address by remember { mutableStateOf(customer.address) }
    var notes by remember { mutableStateOf(customer.notes) }
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(viewModel.t("edit_profile")) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(viewModel.t("customer_name")) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text(viewModel.t("mobile_number")) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(viewModel.t("address_label")) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(viewModel.t("notes")) }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                viewModel.updateCustomerDetail(customer.id, name, mobile, address, notes) {
                    onDismiss()
                }
            }) {
                Text(viewModel.t("save_changes"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(viewModel.t("cancel"))
            }
        }
    )
}

@Composable
fun RecordLedgerDialog(
    customerId: Int,
    type: String, // "credit" or "payment"
    viewModel: AssetViewModel,
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var attachment by remember { mutableStateOf("") }
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (type == "credit") viewModel.t("record_credit") else viewModel.t("record_payment"),
                fontWeight = FontWeight.Bold,
                color = if (type == "credit") Color(0xFFFF5252) else Color(0xFF69F0AE)
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(viewModel.t("amount")) },
                    modifier = Modifier.fillMaxWidth().testTag("ledger_amount_input"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(viewModel.t("note_description")) },
                    modifier = Modifier.fillMaxWidth().testTag("ledger_note_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = attachment,
                    onValueChange = { attachment = it },
                    label = { Text("Receipt File (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val doubleAmount = amount.toDoubleOrNull() ?: 0.0
                    viewModel.addTransaction(
                        customerId = customerId,
                        type = type,
                        amount = doubleAmount,
                        note = note,
                        attachmentPath = attachment.takeIf { it.isNotBlank() }
                    ) {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("save_ledger_entry_button")
            ) {
                Text(viewModel.t("save_changes"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(viewModel.t("cancel"))
            }
        }
    )
}

@Composable
fun ReminderManagerDialog(customer: Customer, viewModel: AssetViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(viewModel.t("reminder")) },
        text = {
            Column {
                Text("Choose reminder delivery method for ${customer.name}:", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.sendImmediateReminder(customer.id, "WhatsApp")
                            onDismiss()
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Sms, "WhatsApp Share", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(viewModel.t("send_whatsapp"))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.sendImmediateReminder(customer.id, "SMS")
                            onDismiss()
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhoneAndroid, "SMS", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(viewModel.t("send_sms"))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.scheduleReminder(customer.id, 3)
                            onDismiss()
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Schedule, "Schedule", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(viewModel.t("reminder_schedule"))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(viewModel.t("cancel"))
            }
        }
    )
}
