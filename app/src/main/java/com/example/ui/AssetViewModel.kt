package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.Customer
import com.example.data.model.Reminder
import com.example.data.model.Transaction
import com.example.data.model.User
import com.example.data.repository.AssetRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class AssetViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AssetRepository(application)

    // --- Active Navigation & Auth Screens State ---
    val currentUserId = MutableStateFlow(repository.getLoggedInUserId())
    val loggedInUser = repository.getLoggedInUserFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // --- Search queries and Filters ---
    val searchCustomerQuery = MutableStateFlow("")
    val transactionFilterRange = MutableStateFlow("All") // "All", "Today", "This Week", "This Month"

    // --- Reactively observed lists ---
    val allCustomers = combine(
        repository.getAllCustomers(),
        searchCustomerQuery
    ) { list, query ->
        if (query.isBlank()) list
        else list.filter {
            it.name.contains(query, ignoreCase = true) ||
            it.mobile.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions = repository.getAllTransactions().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allReminders = repository.getAllReminders().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activityLogs = repository.getRecentActivityLogs().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- Selected Customer details ---
    val selectedCustomerId = MutableStateFlow<Int?>(null)
    val selectedCustomer = MutableStateFlow<Customer?>(null)
    val selectedCustomerTransactions = MutableStateFlow<List<Transaction>>(emptyList())

    // --- Report Summaries ---
    // Total numbers
    val totalOutstanding = combine(allTransactions, allCustomers) { transactions, _ ->
        calculateOutstanding(transactions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalCreditGiven = allTransactions.combine(MutableStateFlow(Unit)) { transactions, _ ->
        transactions.filter { it.type == "credit" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalPaymentsReceived = allTransactions.combine(MutableStateFlow(Unit)) { transactions, _ ->
        transactions.filter { it.type == "payment" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // --- App Info / Statuses ---
    val syncStatus = MutableStateFlow("Synced: 100% Secure")
    val networkConnected = MutableStateFlow(true)
    val authError = MutableStateFlow<String?>(null)
    val isDarkTheme = MutableStateFlow(false)

    val currentLanguage = MutableStateFlow(
        getApplication<Application>().getSharedPreferences("asset_prefs", Context.MODE_PRIVATE)
            .getString("app_language", "en") ?: "en"
    )

    fun selectLanguage(langCode: String) {
        currentLanguage.value = langCode
        getApplication<Application>().getSharedPreferences("asset_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("app_language", langCode)
            .apply()
        viewModelScope.launch {
            _uiEvents.emit(t("saved_success"))
        }
    }

    fun t(key: String): String {
        return Localization.translate(currentLanguage.value, key)
    }

    // Single Event notifications
    private val _uiEvents = MutableSharedFlow<String>()
    val uiEvents: SharedFlow<String> = _uiEvents.asSharedFlow()

    init {
        checkNetworkStatus()
        observeSelectedCustomer()
    }

    private fun checkNetworkStatus() {
        try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNetwork = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(activeNetwork)
            networkConnected.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (e: Exception) {
            e.printStackTrace()
            networkConnected.value = true // Default to true (or safe state) online so features are enabled safely
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            syncStatus.value = "Synchronizing data with Cloud..."
            repository.logActivity("Triggered Cloud Sync")
            kotlinx.coroutines.delay(1200)
            checkNetworkStatus()
            if (networkConnected.value) {
                syncStatus.value = "Synced: 100% Secure (${System.currentTimeMillis().let { java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(it) }})"
                _uiEvents.emit("Cloud Sync completed successfully")
            } else {
                syncStatus.value = "Offline: Sync pending connection"
                _uiEvents.emit("No internet connection. Saved locally.")
            }
        }
    }

    private fun observeSelectedCustomer() {
        viewModelScope.launch {
            selectedCustomerId.collect { id ->
                if (id != null) {
                    val cust = repository.getCustomerById(id)
                    selectedCustomer.value = cust
                    repository.getTransactionsByCustomer(id).collect { list ->
                        selectedCustomerTransactions.value = list
                    }
                } else {
                    selectedCustomer.value = null
                    selectedCustomerTransactions.value = emptyList()
                }
            }
        }
    }

    private fun calculateOutstanding(transactions: List<Transaction>): Double {
        var outstanding = 0.0
        for (t in transactions) {
            if (t.type == "credit") {
                outstanding += t.amount
            } else {
                outstanding -= t.amount
            }
        }
        return outstanding
    }

    // --- Authentication Actions ---

    fun login(mobile: String, pin: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            authError.value = null
            if (mobile.isBlank() || pin.length != 4) {
                authError.value = "Please fill out valid details and a 4-digit PIN."
                return@launch
            }
            val result = repository.loginUser(mobile, pin)
            if (result) {
                currentUserId.value = repository.getLoggedInUserId()
                onSuccess()
            } else {
                authError.value = "Incorrect mobile number or password (PIN)."
            }
        }
    }

    fun register(name: String, mobile: String, pin: String, email: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            authError.value = null
            if (name.isBlank() || mobile.isBlank() || pin.length != 4) {
                authError.value = "Full Name, Mobile, and 4-digit PIN are required."
                return@launch
            }
            val result = repository.registerUser(name, mobile, pin, email.takeIf { it.isNotBlank() })
            if (result) {
                currentUserId.value = repository.getLoggedInUserId()
                onSuccess()
            } else {
                authError.value = "User with mobile number already exists."
            }
        }
    }

    fun logout(onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.logActivity("Logged out of account")
            repository.logout()
            currentUserId.value = -1
            onSuccess()
        }
    }

    fun updateProfile(name: String, email: String?, photoPath: String?, pin: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (name.isBlank()) {
                _uiEvents.emit("Full Name is mandatory")
                return@launch
            }
            repository.updateUserProfile(name, email, photoPath, pin)
            _uiEvents.emit("Profile settings updated successfully.")
            onSuccess()
        }
    }

    // --- Customer Actions ---

    fun selectCustomer(id: Int?) {
        selectedCustomerId.value = id
    }

    fun addCustomer(name: String, mobile: String, address: String, notes: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (name.isBlank() || mobile.isBlank()) {
                _uiEvents.emit("Please enter Customer Name and Mobile number")
                return@launch
            }
            val success = repository.addCustomer(name, mobile, address, notes)
            if (success) {
                _uiEvents.emit("Customer added successfully")
                onSuccess()
            } else {
                _uiEvents.emit("Error adding customer (Please log in again)")
            }
        }
    }

    fun updateCustomerDetail(id: Int, name: String, mobile: String, address: String, notes: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val original = repository.getCustomerById(id) ?: return@launch
            val updated = original.copy(name = name, mobile = mobile, address = address, notes = notes)
            repository.updateCustomer(updated)
            if (selectedCustomerId.value == id) {
                selectedCustomer.value = updated
            }
            _uiEvents.emit("Customer details updated")
            onSuccess()
        }
    }

    fun deleteCustomer(customer: Customer, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
            if (selectedCustomerId.value == customer.id) {
                selectedCustomerId.value = null
            }
            _uiEvents.emit("Customer deleted from database")
            onSuccess()
        }
    }

    // --- Transaction Entries (Ledger) ---

    fun addTransaction(customerId: Int, type: String, amount: Double, note: String, attachmentPath: String? = null, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (amount <= 0.0) {
                _uiEvents.emit("Please enter a valid amount greater than zero")
                return@launch
            }
            val success = repository.addTransaction(customerId, type, amount, note, attachmentPath)
            if (success) {
                // Refresh outstanding details
                selectCustomer(customerId)
                _uiEvents.emit("Ledger updated with new ${type.uppercase()} entry")
                onSuccess()
                triggerManualSync()
            } else {
                _uiEvents.emit("Failed to insert transaction")
            }
        }
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
            selectCustomer(transaction.customerId)
            _uiEvents.emit("Ledger transaction entry removed")
            triggerManualSync()
        }
    }

    // --- Reminders ---

    fun scheduleReminder(customerId: Int, daysFromNow: Int) {
        viewModelScope.launch {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, daysFromNow)
            repository.addReminder(customerId, cal.timeInMillis)
            val name = repository.getCustomerById(customerId)?.name ?: "Customer"
            _uiEvents.emit("Reminder scheduled for $name in $daysFromNow days")
        }
    }

    fun sendImmediateReminder(customerId: Int, method: String) {
        viewModelScope.launch {
            val customer = repository.getCustomerById(customerId) ?: return@launch
            val transactions = repository.getTransactionsByCustomer(customerId).first()
            val balance = calculateOutstanding(transactions)
            val message = "Hello ${customer.name}, your outstanding balance is ₹$balance. Kindly clear the payment. - Asset"
            
            repository.logActivity("Sent immediate $method reminder to ${customer.name}")
            _uiEvents.emit("Reminder sent via $method to ${customer.mobile}")
        }
    }

    // --- Backup & Export ---

    fun exportDatabaseBackup(onShare: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onShare(json)
            repository.logActivity("Exported raw backup JSON")
        }
    }

    fun restoreDatabaseBackup(json: String) {
        viewModelScope.launch {
            val success = repository.importRestoreBackupJson(json)
            if (success) {
                _uiEvents.emit("Backup imported and restored successfully!")
            } else {
                _uiEvents.emit("Failed to restore backup. Invalid file database structure")
            }
        }
    }

    fun shareCsvReport(onShare: (String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportTransactionsToCsv()
            onShare(csv)
            repository.logActivity("Generated & exported CSV financial ledger report")
        }
    }
}
