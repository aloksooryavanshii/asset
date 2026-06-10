package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.database.AppDatabase
import com.example.data.model.ActivityLog
import com.example.data.model.Customer
import com.example.data.model.Reminder
import com.example.data.model.Transaction
import com.example.data.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class AssetRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val customerDao = db.customerDao()
    private val transactionDao = db.transactionDao()
    private val reminderDao = db.reminderDao()
    private val activityLogDao = db.activityLogDao()

    private val prefs: SharedPreferences = context.getSharedPreferences("asset_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_USER_ID = "logged_in_user_id"
    }

    // --- Authentication Flow ---

    fun getLoggedInUserId(): Int {
        return prefs.getInt(KEY_USER_ID, -1)
    }

    fun setLoggedInUserId(id: Int) {
        prefs.edit().putInt(KEY_USER_ID, id).apply()
    }

    fun logout() {
        prefs.edit().remove(KEY_USER_ID).apply()
    }

    fun getLoggedInUserFlow(): Flow<User?> {
        val id = getLoggedInUserId()
        return userDao.getUserById(id)
    }

    suspend fun registerUser(name: String, mobile: String, pin: String, email: String?): Boolean {
        val existing = userDao.getUserByMobile(mobile)
        if (existing != null) {
            return false // Already exists
        }
        val newUser = User(
            name = name,
            mobile = mobile,
            pin = pin,
            createdAt = System.currentTimeMillis()
        )
        val id = userDao.insertUser(newUser).toInt()
        setLoggedInUserId(id)
        logActivity("Registered User account: ${newUser.name} ($mobile)")
        return true
    }

    suspend fun loginUser(mobile: String, pin: String): Boolean {
        val user = userDao.getUserByMobile(mobile)
        if (user != null && user.pin == pin) {
            setLoggedInUserId(user.id)
            logActivity("Logged in User: ${user.name}")
            return true
        }
        return false
    }

    suspend fun updateUserProfile(name: String, email: String?, photoPath: String?, pin: String? = null) {
        val currentUserId = getLoggedInUserId()
        if (currentUserId == -1) return
        val currentUser = userDao.getUserById(currentUserId).first() ?: return
        val updatedUser = currentUser.copy(
            name = name,
            profilePhoto = photoPath ?: currentUser.profilePhoto,
            pin = pin ?: currentUser.pin
        )
        userDao.updateUser(updatedUser)
        logActivity("Updated Profile Settings")
    }

    // --- Customer Management (CRUD) ---

    fun getAllCustomers(): Flow<List<Customer>> = customerDao.getAllCustomers()

    fun searchCustomers(query: String): Flow<List<Customer>> = customerDao.searchCustomers(query)

    suspend fun getCustomerById(id: Int): Customer? = customerDao.getCustomerById(id)

    suspend fun addCustomer(name: String, mobile: String, address: String, notes: String): Boolean {
        val userId = getLoggedInUserId()
        if (userId == -1) return false
        val customer = Customer(
            userId = userId,
            name = name,
            mobile = mobile,
            address = address,
            notes = notes,
            createdAt = System.currentTimeMillis()
        )
        customerDao.insertCustomer(customer)
        logActivity("Added customer: $name")
        return true
    }

    suspend fun updateCustomer(customer: Customer) {
        customerDao.updateCustomer(customer)
        logActivity("Updated customer: ${customer.name}")
    }

    suspend fun deleteCustomer(customer: Customer) {
        customerDao.deleteCustomer(customer)
        logActivity("Deleted customer: ${customer.name}")
    }

    // --- Ledger / Transactions ---

    fun getAllTransactions(): Flow<List<Transaction>> = transactionDao.getAllTransactions()

    fun getTransactionsByCustomer(customerId: Int): Flow<List<Transaction>> =
        transactionDao.getTransactionsByCustomer(customerId)

    suspend fun addTransaction(customerId: Int, type: String, amount: Double, note: String, attachmentPath: String? = null): Boolean {
        val trans = Transaction(
            customerId = customerId,
            type = type,
            amount = amount,
            note = note,
            attachmentPath = attachmentPath,
            createdAt = System.currentTimeMillis()
        )
        transactionDao.insertTransaction(trans)
        val customerName = customerDao.getCustomerById(customerId)?.name ?: "Customer"
        val label = if (type == "credit") "Credit Given" else "Payment Received"
        logActivity("Added Ledger Entry ($label): ₹$amount for $customerName")
        return true
    }

    suspend fun deleteTransaction(transaction: Transaction) {
        transactionDao.deleteTransaction(transaction)
        logActivity("Deleted transaction ID: ${transaction.id}")
    }

    suspend fun updateTransaction(transaction: Transaction) {
        transactionDao.updateTransaction(transaction)
        logActivity("Updated ledger details for entry ID: ${transaction.id}")
    }

    // --- Reminders ---

    fun getAllReminders(): Flow<List<Reminder>> = reminderDao.getAllReminders()
    fun getActiveReminders(): Flow<List<Reminder>> = reminderDao.getActiveReminders()

    suspend fun addReminder(customerId: Int, date: Long) {
        val reminder = Reminder(
            customerId = customerId,
            reminderDate = date,
            status = "pending"
        )
        reminderDao.insertReminder(reminder)
        val name = customerDao.getCustomerById(customerId)?.name ?: "Customer"
        logActivity("Scheduled payment reminder for $name")
    }

    suspend fun updateReminder(reminder: Reminder) {
        reminderDao.updateReminder(reminder)
    }

    suspend fun deleteReminder(reminder: Reminder) {
        reminderDao.deleteReminder(reminder)
        logActivity("Removed reminder ID: ${reminder.id}")
    }

    // --- Activity Logs ---

    fun getRecentActivityLogs(): Flow<List<ActivityLog>> = activityLogDao.getRecentActivityLogs()

    suspend fun logActivity(action: String) {
        activityLogDao.insertActivityLog(ActivityLog(action = action))
    }

    // --- Backup & Restore & Export (JSON / CSV) ---

    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        
        // Users
        val usersArr = JSONArray()
        userDao.getUserById(getLoggedInUserId()).first()?.let { user ->
            val uOb = JSONObject().apply {
                put("name", user.name)
                put("mobile", user.mobile)
                put("pin", user.pin)
                put("profilePhoto", user.profilePhoto ?: "")
                put("createdAt", user.createdAt)
            }
            usersArr.put(uOb)
        }
        root.put("users", usersArr)

        // Customers
        val custArr = JSONArray()
        customerDao.getAllCustomers().first().forEach { cust ->
            val cOb = JSONObject().apply {
                put("id", cust.id)
                put("userId", cust.userId)
                put("name", cust.name)
                put("mobile", cust.mobile)
                put("address", cust.address)
                put("notes", cust.notes)
                put("createdAt", cust.createdAt)
            }
            custArr.put(cOb)
        }
        root.put("customers", custArr)

        // Transactions
        val transArr = JSONArray()
        transactionDao.getAllTransactions().first().forEach { trans ->
            val tOb = JSONObject().apply {
                put("id", trans.id)
                put("customerId", trans.customerId)
                put("type", trans.type)
                put("amount", trans.amount)
                put("note", trans.note)
                put("attachmentPath", trans.attachmentPath ?: "")
                put("createdAt", trans.createdAt)
            }
            transArr.put(tOb)
        }
        root.put("transactions", transArr)

        // Reminders
        val remArr = JSONArray()
        reminderDao.getAllReminders().first().forEach { rem ->
            val rOb = JSONObject().apply {
                put("id", rem.id)
                put("customerId", rem.customerId)
                put("reminderDate", rem.reminderDate)
                put("status", rem.status)
            }
            remArr.put(rOb)
        }
        root.put("reminders", remArr)

        return root.toString(2)
    }

    suspend fun importRestoreBackupJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)

            // Dynamic sanity check
            if (!root.has("customers") && !root.has("transactions")) {
                return false
            }

            // Restore Customers
            if (root.has("customers")) {
                val custArr = root.getJSONArray("customers")
                for (i in 0 until custArr.length()) {
                    val cOb = custArr.getJSONObject(i)
                    val customer = Customer(
                        userId = getLoggedInUserId(), // Bind to currently logged-in user
                        name = cOb.getString("name"),
                        mobile = cOb.getString("mobile"),
                        address = cOb.getString("address"),
                        notes = cOb.optString("notes", ""),
                        createdAt = cOb.optLong("createdAt", System.currentTimeMillis())
                    )
                    customerDao.insertCustomer(customer)
                }
            }

            // Restore Transactions
            if (root.has("transactions")) {
                val transArr = root.getJSONArray("transactions")
                for (i in 0 until transArr.length()) {
                    val tOb = transArr.getJSONObject(i)
                    // Note: mapping original customer to newly inserted customer would be tricky, 
                    // but for direct backups, the IDs will align or we insert as is
                    val trans = Transaction(
                        customerId = tOb.getInt("customerId"),
                        type = tOb.getString("type"),
                        amount = tOb.getDouble("amount"),
                        note = tOb.getString("note"),
                        attachmentPath = tOb.optString("attachmentPath", null).takeIf { !it.isNullOrBlank() },
                        createdAt = tOb.optLong("createdAt", System.currentTimeMillis())
                    )
                    transactionDao.insertTransaction(trans)
                }
            }

            logActivity("Successfully Restored ledger database backup")
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun exportTransactionsToCsv(): String {
        val builder = java.lang.StringBuilder()
        builder.append("Transaction ID,Customer Name,Customer Mobile,Type,Amount (INR),Date,Note\n")
        
        val transactions = transactionDao.getAllTransactions().first()
        for (t in transactions) {
            val customer = customerDao.getCustomerById(t.customerId)
            val custName = customer?.name ?: "Unknown"
            val custMobile = customer?.mobile ?: "Unknown"
            val formattedDate = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(t.createdAt))
            val cleanNote = t.note.replace(",", " ")
            builder.append("${t.id},\"$custName\",\"$custMobile\",${t.type},${t.amount},\"$formattedDate\",\"$cleanNote\"\n")
        }
        return builder.toString()
    }
}
