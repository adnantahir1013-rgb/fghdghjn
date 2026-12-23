package com.example.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.IndustryProfiles
import com.example.core.currentMonthKey
import com.example.core.formatPkr
import com.example.core.friendlyErrorMessage
import com.example.core.todayDayKey
import com.example.data.model.AdminAuditLog
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Business
import com.example.data.model.BusinessDocument
import com.example.data.model.CashClosing
import com.example.data.model.CashShift
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.FinanceAccount
import com.example.data.model.HeldBill
import com.example.data.model.LedgerEntry
import com.example.data.model.PlatformConfig
import com.example.data.model.Product
import com.example.data.model.PromoCoupon
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineItem
import com.example.data.model.RecurringBill
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.StaffMember
import com.example.data.model.StockMovement
import com.example.data.model.SubscriptionPayment
import com.example.data.model.Supplier
import com.example.data.model.SupportTicket
import com.example.data.model.UserMembership
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyRecord
import com.example.data.repository.BusinessRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.TradingRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AppScreen {
    data object Loading : AppScreen
    data object Onboarding : AppScreen
    data object BusinessPicker : AppScreen
    data object Home : AppScreen
    data object Pos : AppScreen
    data object Products : AppScreen
    data object Reports : AppScreen
    data object More : AppScreen
    data object Khata : AppScreen
    data object Purchases : AppScreen
    data object Expenses : AppScreen
    data object Documents : AppScreen
    data object Warranty : AppScreen
    data object StaffSettings : AppScreen
    data object Subscription : AppScreen
    data object Support : AppScreen
    data object SuperAdmin : AppScreen
}

data class CartItem(
    val productId: String,
    val name: String,
    val unit: String,
    val qty: Double,
    val retailPrice: Double,
    val wholesalePrice: Double,
    val costPrice: Double,
    val availableStock: Double,
    val itemDiscount: Double = 0.0,
    val useWholesale: Boolean = false,
    val variantInfo: String = "",
    val batchNumber: String = "",
    val expiryDate: String = "",
    val imeiOrSerial: String = "",
    val warrantyMonths: Long = 0L
) {
    val cartKey: String
        get() = listOf(productId, variantInfo.trim().lowercase(), imeiOrSerial.trim().lowercase()).joinToString("|")
    val activePrice: Double get() = if (useWholesale && wholesalePrice > 0.0) wholesalePrice else retailPrice
    val lineTotal: Double get() = (activePrice * qty - itemDiscount).coerceAtLeast(0.0)
}

data class AppUiState(
    val initialized: Boolean = false,
    val profile: UserProfile? = null,
    val isSuperAdmin: Boolean = false,
    val memberships: List<UserMembership> = emptyList(),
    val activeBusiness: Business? = null,
    val currentScreen: AppScreen = AppScreen.Loading,
    val screenHistory: List<AppScreen> = emptyList(),
    val products: List<Product> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val heldBills: List<HeldBill> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val ledgerEntries: List<LedgerEntry> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val accounts: List<FinanceAccount> = emptyList(),
    val cashClosings: List<CashClosing> = emptyList(),
    val cashShifts: List<CashShift> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val warrantyRecords: List<WarrantyRecord> = emptyList(),
    val openSmartReorder: Boolean = false,
    val documents: List<BusinessDocument> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val branches: List<Branch> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val subscriptionPayments: List<SubscriptionPayment> = emptyList(),
    val supportTickets: List<SupportTicket> = emptyList(),
    // Global Platform Config & Broadcast Banner
    val platformConfig: PlatformConfig = PlatformConfig(),
    val dismissedAnnouncementKey: String = "",
    // Admin datasets
    val adminBusinesses: List<Business> = emptyList(),
    val adminPayments: List<SubscriptionPayment> = emptyList(),
    val adminTickets: List<SupportTicket> = emptyList(),
    val adminCoupons: List<PromoCoupon> = emptyList(),
    val adminAuditLogs: List<AdminAuditLog> = emptyList(),
    // POS Cart State
    val cart: List<CartItem> = emptyList(),
    val cartWholesaleEnabled: Boolean = false,
    val cartCustomerId: String = "",
    val cartCustomerName: String = "Walk-in Customer",
    val cartCustomerTaxId: String = "",
    val cartDiscount: Double = 0.0,
    val cartNotes: String = "",
    val cartOrderType: String = "Dine-In",
    val cartTableNumber: String = "T1",
    val cartKotNotes: String = "",
    val cartIdempotencyKey: String = UUID.randomUUID().toString(),
    val lastCompletedSale: Sale? = null,
    // Feedback & busy flags
    val busy: Boolean = false,
    val bannerMessage: String? = null,
    val bannerIsError: Boolean = false
) {
    val currentMemberRole: String
        get() {
            val biz = activeBusiness ?: return "OWNER"
            val membershipRole = memberships.firstOrNull { it.businessId == biz.id }?.memberRole
            return when {
                !membershipRole.isNullOrBlank() -> membershipRole.uppercase()
                profile?.userId != null && biz.ownerId == profile.userId -> "OWNER"
                else -> "CASHIER"
            }
        }

    val isOwnerOrManager: Boolean
        get() = currentMemberRole == "OWNER" || currentMemberRole == "MANAGER"
}

class AppViewModel(
    private val businessRepo: BusinessRepository,
    private val catalogRepo: CatalogRepository,
    private val tradingRepo: TradingRepository,
    private val financeRepo: FinanceRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var businessJobs: MutableList<Job> = mutableListOf()
    private var membershipJob: Job? = null
    private var userDataJobs: MutableList<Job> = mutableListOf()
    private var adminJobs: MutableList<Job> = mutableListOf()

    init {
        bootstrap()
    }

    private fun extractError(error: Throwable, fallback: String): String {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        return friendlyErrorMessage(fsError ?: error, fallback)
    }

    internal fun showBanner(message: String, isError: Boolean = false) {
        _state.update { it.copy(bannerMessage = message, bannerIsError = isError) }
    }

    fun clearBanner() {
        _state.update { it.copy(bannerMessage = null) }
    }

    private fun bootstrap() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val profileRes = businessRepo.ensureUserProfile()
            val isAdmin = businessRepo.checkIsSuperAdmin()
            val profile = profileRes.getOrNull()
            if (isAdmin) {
                _state.update {
                    it.copy(
                        profile = profile,
                        isSuperAdmin = true,
                        initialized = true,
                        currentScreen = AppScreen.SuperAdmin,
                        screenHistory = emptyList(),
                        busy = false
                    )
                }
                if (profileRes.isFailure) {
                    showBanner(friendlyErrorMessage(profileRes.exceptionOrNull(), "Could not load admin profile."), true)
                }
                startAdminListeners()
                refreshAdminData(forceServer = true)
                return@launch
            }
            _state.update { it.copy(profile = profile, isSuperAdmin = false, busy = false) }
            if (profileRes.isFailure) {
                showBanner(friendlyErrorMessage(profileRes.exceptionOrNull(), "Could not load profile."), true)
            }
            observeUserLevelStreams(profile?.activeBusinessId.orEmpty())
        }
    }

    private fun startAdminListeners() {
        adminJobs.forEach { it.cancel() }
        adminJobs.clear()
        adminJobs += viewModelScope.launch {
            businessRepo.adminObserveAllBusinesses()
                .catch { e -> showBanner(extractError(e, "Failed to sync businesses."), true) }
                .collect { list -> _state.update { it.copy(adminBusinesses = list) } }
        }
        adminJobs += viewModelScope.launch {
            businessRepo.adminObserveAllPayments()
                .catch { e -> showBanner(extractError(e, "Failed to sync payments."), true) }
                .collect { list -> _state.update { it.copy(adminPayments = list) } }
        }
        adminJobs += viewModelScope.launch {
            businessRepo.adminObserveAllTickets()
                .catch { e -> showBanner(extractError(e, "Failed to sync tickets."), true) }
                .collect { list -> _state.update { it.copy(adminTickets = list) } }
        }
        adminJobs += viewModelScope.launch {
            businessRepo.observePlatformConfig()
                .catch { e -> showBanner(extractError(e, "Failed to sync platform config."), true) }
                .collect { cfg -> _state.update { it.copy(platformConfig = cfg) } }
        }
        adminJobs += viewModelScope.launch {
            businessRepo.adminObservePromoCoupons()
                .catch { e -> showBanner(extractError(e, "Failed to sync promo coupons."), true) }
                .collect { list -> _state.update { it.copy(adminCoupons = list) } }
        }
        adminJobs += viewModelScope.launch {
            businessRepo.adminObserveAdminAuditLogs()
                .catch { e -> showBanner(extractError(e, "Failed to sync audit logs."), true) }
                .collect { list -> _state.update { it.copy(adminAuditLogs = list) } }
        }
    }

    private fun observeUserLevelStreams(initialActiveBizId: String) {
        membershipJob?.cancel()
        membershipJob = viewModelScope.launch {
            businessRepo.observeMemberships()
                .catch { e -> showBanner(extractError(e, "Failed to load businesses."), true) }
                .collect { memberships ->
                    val currentActiveId = _state.value.activeBusiness?.id?.ifBlank { initialActiveBizId }
                        ?: initialActiveBizId
                    _state.update { it.copy(memberships = memberships, initialized = true) }
                    when {
                        memberships.isEmpty() && _state.value.activeBusiness == null -> {
                            _state.update { it.copy(currentScreen = AppScreen.Onboarding, screenHistory = emptyList()) }
                        }
                        currentActiveId.isNotBlank() && memberships.any { it.businessId == currentActiveId } -> {
                            if (_state.value.activeBusiness?.id != currentActiveId) {
                                attachToBusiness(currentActiveId)
                            }
                        }
                        memberships.size == 1 -> {
                            val onlyId = memberships.first().businessId
                            if (_state.value.activeBusiness?.id != onlyId) {
                                attachToBusiness(onlyId)
                            }
                        }
                        else -> {
                            if (_state.value.activeBusiness == null) {
                                _state.update { it.copy(currentScreen = AppScreen.BusinessPicker) }
                            }
                        }
                    }
                }
        }

        userDataJobs.forEach { it.cancel() }
        userDataJobs.clear()
        userDataJobs += viewModelScope.launch {
            businessRepo.observeMySubscriptionPayments()
                .catch { e -> showBanner(extractError(e, "Failed to load payment history."), true) }
                .collect { list -> _state.update { it.copy(subscriptionPayments = list) } }
        }
        userDataJobs += viewModelScope.launch {
            businessRepo.observeMySupportTickets()
                .catch { e -> showBanner(extractError(e, "Failed to load tickets."), true) }
                .collect { list -> _state.update { it.copy(supportTickets = list) } }
        }
        userDataJobs += viewModelScope.launch {
            businessRepo.observePlatformConfig()
                .catch { /* keep defaults silently if config doc is not yet created */ }
                .collect { cfg -> _state.update { it.copy(platformConfig = cfg) } }
        }
    }

    fun selectBusiness(businessId: String) {
        viewModelScope.launch {
            businessRepo.setActiveBusiness(businessId)
            attachToBusiness(businessId)
        }
    }

    private fun attachToBusiness(businessId: String) {
        businessJobs.forEach { it.cancel() }
        businessJobs.clear()

        businessJobs += viewModelScope.launch {
            businessRepo.observeBusiness(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load business."), true) }
                .collect { biz ->
                    if (biz != null) {
                        val nextScreen = if (_state.value.currentScreen is AppScreen.Loading ||
                            _state.value.currentScreen is AppScreen.Onboarding ||
                            _state.value.currentScreen is AppScreen.BusinessPicker
                        ) AppScreen.Home else _state.value.currentScreen
                        val modeDefaultWs = IndustryProfiles.forBusiness(biz).defaultWholesaleOn
                        val shouldInitWs = _state.value.activeBusiness?.id != biz.id && _state.value.cart.isEmpty()
                        _state.update {
                            it.copy(
                                activeBusiness = biz,
                                currentScreen = nextScreen,
                                cartWholesaleEnabled = if (shouldInitWs) modeDefaultWs else it.cartWholesaleEnabled
                            )
                        }
                    }
                }
        }
        businessJobs += viewModelScope.launch {
            catalogRepo.observeProducts(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load products."), true) }
                .collect { list -> _state.update { it.copy(products = list) } }
        }
        businessJobs += viewModelScope.launch {
            catalogRepo.observeStockMovements(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load stock movements."), true) }
                .collect { list -> _state.update { it.copy(stockMovements = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observeCustomers(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load customers."), true) }
                .collect { list -> _state.update { it.copy(customers = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observeSuppliers(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load suppliers."), true) }
                .collect { list -> _state.update { it.copy(suppliers = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observeSales(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load sales."), true) }
                .collect { list -> _state.update { it.copy(sales = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observeHeldBills(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load held bills."), true) }
                .collect { list -> _state.update { it.copy(heldBills = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observePurchases(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load purchases."), true) }
                .collect { list -> _state.update { it.copy(purchases = list) } }
        }
        businessJobs += viewModelScope.launch {
            tradingRepo.observeLedger(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load khata ledger."), true) }
                .collect { list -> _state.update { it.copy(ledgerEntries = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeExpenses(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load expenses."), true) }
                .collect { list -> _state.update { it.copy(expenses = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeAccounts(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load accounts."), true) }
                .collect { list -> _state.update { it.copy(accounts = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeCashClosings(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load cash closings."), true) }
                .collect { list -> _state.update { it.copy(cashClosings = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeCashShifts(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load cash register shifts."), true) }
                .collect { list -> _state.update { it.copy(cashShifts = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeDocuments(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load documents."), true) }
                .collect { list -> _state.update { it.copy(documents = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeRecurringBills(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load recurring bills."), true) }
                .collect { list -> _state.update { it.copy(recurringBills = list) } }
        }
        businessJobs += viewModelScope.launch {
            financeRepo.observeWarrantyRecords(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load warranty records."), true) }
                .collect { list -> _state.update { it.copy(warrantyRecords = list) } }
        }
        businessJobs += viewModelScope.launch {
            businessRepo.observeStaff(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load staff."), true) }
                .collect { list -> _state.update { it.copy(staff = list) } }
        }
        businessJobs += viewModelScope.launch {
            businessRepo.observeBranches(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load branches."), true) }
                .collect { list -> _state.update { it.copy(branches = list) } }
        }
        businessJobs += viewModelScope.launch {
            businessRepo.observeAuditLogs(businessId)
                .catch { e -> showBanner(extractError(e, "Failed to load audit logs."), true) }
                .collect { list -> _state.update { it.copy(auditLogs = list) } }
        }
    }

    fun stopListeners() {
        membershipJob?.cancel()
        businessJobs.forEach { it.cancel() }
        businessJobs.clear()
        userDataJobs.forEach { it.cancel() }
        userDataJobs.clear()
        adminJobs.forEach { it.cancel() }
        adminJobs.clear()
    }

    // --- Navigation ---
    fun navigateTo(screen: AppScreen, clearStack: Boolean = false) {
        if (_state.value.isSuperAdmin && screen != AppScreen.SuperAdmin) {
            return
        }
        _state.update { s ->
            if (s.currentScreen == screen) return@update s
            val newHistory = if (clearStack) emptyList() else s.screenHistory + s.currentScreen
            s.copy(currentScreen = screen, screenHistory = newHistory.takeLast(12))
        }
        if (screen == AppScreen.SuperAdmin) {
            refreshAdminData(forceServer = true)
        }
    }

    fun navigateToSmartReorder() {
        _state.update { it.copy(openSmartReorder = true) }
        navigateTo(AppScreen.Purchases)
    }

    fun consumeSmartReorderFlag() {
        _state.update { it.copy(openSmartReorder = false) }
    }

    fun navigateBack(): Boolean {
        if (_state.value.isSuperAdmin) {
            return false
        }
        val hist = _state.value.screenHistory
        if (hist.isEmpty()) {
            if (_state.value.currentScreen != AppScreen.Home && _state.value.activeBusiness != null) {
                _state.update { it.copy(currentScreen = AppScreen.Home) }
                return true
            }
            return false
        }
        _state.update { it.copy(currentScreen = hist.last(), screenHistory = hist.dropLast(1)) }
        return true
    }

    // --- Onboarding ---
    fun createBusiness(
        name: String,
        businessType: String,
        phone: String,
        address: String,
        city: String,
        currency: String,
        taxEnabled: Boolean,
        taxRatePercent: Double,
        receiptFooter: String,
        referredByCode: String = ""
    ) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val trialDays = _state.value.platformConfig.trialDays.coerceIn(1L, 90L)
            val res = businessRepo.createBusiness(
                name, businessType, phone, address, city, currency, taxEnabled, taxRatePercent, receiptFooter, trialDays, referredByCode
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess { bizId ->
                showBanner("Business created! $trialDays-day free trial activated.")
                attachToBusiness(bizId)
                _state.update { it.copy(currentScreen = AppScreen.Home, screenHistory = emptyList()) }
            }.onFailure { err ->
                showBanner(friendlyErrorMessage(err, "Failed to create business."), true)
            }
        }
    }

    fun updateBusinessSettings(
        name: String,
        phone: String,
        address: String,
        city: String,
        taxEnabled: Boolean,
        taxRatePercent: Double,
        receiptFooter: String,
        allowNegativeStock: Boolean,
        businessType: String? = null
    ) {
        val biz = _state.value.activeBusiness ?: return
        val changedType = businessType?.takeIf { !it.equals(biz.businessType, ignoreCase = true) }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.updateBusinessSettings(
                biz.id, name, phone, address, city, taxEnabled, taxRatePercent, receiptFooter, allowNegativeStock, changedType
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                if (changedType != null) {
                    val newProfile = IndustryProfiles.forType(changedType)
                    _state.update { s ->
                        if (s.cart.isEmpty()) s.copy(cartWholesaleEnabled = newProfile.defaultWholesaleOn) else s
                    }
                }
                showBanner(
                    if (changedType != null) "Switched to $changedType mode & settings saved."
                    else "Business settings updated."
                )
            }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- Products & Stock ---
    fun saveProduct(
        existingId: String? = null,
        name: String,
        sku: String,
        barcode: String,
        category: String,
        unit: String,
        purchasePrice: Double,
        retailPrice: Double,
        wholesalePrice: Double,
        openingStock: Double,
        minStock: Double,
        variantInfo: String = "",
        batchNumber: String = "",
        expiryDate: String = "",
        imeiOrSerial: String = "",
        onDone: () -> Unit = {}
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = catalogRepo.saveProduct(
                business = biz,
                existingId = existingId,
                currentStockCount = _state.value.products.size,
                name = name,
                sku = sku,
                barcode = barcode,
                category = category,
                unit = unit,
                purchasePrice = purchasePrice,
                retailPrice = retailPrice,
                wholesalePrice = wholesalePrice,
                openingOrNewStock = openingStock,
                minStock = minStock,
                variantInfo = variantInfo,
                batchNumber = batchNumber,
                expiryDate = expiryDate,
                imeiOrSerial = imeiOrSerial
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                showBanner(if (existingId.isNullOrBlank()) "Product added." else "Product updated.")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun adjustStock(product: Product, movementType: String, qty: Double, reason: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = catalogRepo.adjustStock(biz, product, movementType, qty, reason)
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                showBanner("Stock updated & movement logged.")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- POS Cart Actions ---
    fun addToCart(
        product: Product,
        variantOverride: String? = null,
        imeiOverride: String? = null,
        warrantyMonthsOverride: Long = 0L,
        initialQty: Double = 1.0
    ): Boolean {
        val biz = _state.value.activeBusiness
        val allowNeg = biz?.allowNegativeStock ?: false
        val profile = IndustryProfiles.forBusiness(biz)
        val cleanVariant = (variantOverride ?: product.variantInfo).trim()
        val cleanImei = (imeiOverride ?: product.imeiOrSerial).trim()
        val addQty = initialQty.coerceAtLeast(0.01)

        // Prevent selling the exact same ACTIVE IMEI twice
        if (cleanImei.isNotBlank()) {
            val activeSold = _state.value.warrantyRecords.any {
                it.status.equals("ACTIVE", ignoreCase = true) &&
                    it.imeiOrSerial.trim().equals(cleanImei, ignoreCase = true)
            }
            if (activeSold) {
                showBanner("IMEI $cleanImei is already registered as ACTIVE (sold).", true)
                return false
            }
            val inCartDup = _state.value.cart.any {
                it.imeiOrSerial.trim().equals(cleanImei, ignoreCase = true)
            }
            if (inCartDup) {
                showBanner("IMEI $cleanImei is already in this bill.", true)
                return false
            }
        }

        val targetKey = listOf(product.id, cleanVariant.lowercase(), cleanImei.lowercase()).joinToString("|")
        var addedOk = false
        _state.update { s ->
            val currentTotalForProd = s.cart.filter { it.productId == product.id }.sumOf { it.qty }
            val idx = s.cart.indexOfFirst { it.cartKey == targetKey }
            val updated = s.cart.toMutableList()
            if (idx >= 0) {
                if (cleanImei.isNotBlank()) {
                    return@update s.copy(bannerMessage = "IMEI $cleanImei is already in this bill.", bannerIsError = true)
                }
                val cur = updated[idx]
                val nextQty = cur.qty + addQty
                if (currentTotalForProd + addQty > product.stockQty && !allowNeg) {
                    return@update s.copy(bannerMessage = "Only ${product.stockQty} ${product.unit} available.", bannerIsError = true)
                }
                updated[idx] = cur.copy(qty = nextQty, availableStock = product.stockQty)
            } else {
                if (currentTotalForProd + addQty > product.stockQty && !allowNeg) {
                    val msg = if (product.stockQty <= 0.0) "${product.name} is out of stock."
                    else "Only ${product.stockQty} ${product.unit} available."
                    return@update s.copy(bannerMessage = msg, bannerIsError = true)
                }
                val effectiveWholesale = (s.cartWholesaleEnabled || profile.defaultWholesaleOn) &&
                    profile.showWholesaleToggle && product.wholesalePrice > 0.0
                updated.add(
                    CartItem(
                        productId = product.id,
                        name = product.name,
                        unit = product.unit,
                        qty = addQty,
                        retailPrice = product.retailPrice,
                        wholesalePrice = product.wholesalePrice,
                        costPrice = product.purchasePrice,
                        availableStock = product.stockQty,
                        useWholesale = effectiveWholesale,
                        variantInfo = cleanVariant,
                        batchNumber = product.batchNumber.trim(),
                        expiryDate = product.expiryDate.trim(),
                        imeiOrSerial = cleanImei,
                        warrantyMonths = warrantyMonthsOverride.coerceAtLeast(0L)
                    )
                )
            }
            addedOk = true
            val labelSuffix = listOfNotNull(
                cleanVariant.takeIf { it.isNotBlank() }?.let { "($it)" },
                cleanImei.takeIf { it.isNotBlank() }?.let { "IMEI $it" }
            ).joinToString(" ")
            s.copy(
                cart = updated,
                bannerMessage = listOf(product.name, labelSuffix, "added").filter { it.isNotBlank() }.joinToString(" "),
                bannerIsError = false
            )
        }
        return addedOk
    }

    fun updateCartQty(cartKeyOrProductId: String, delta: Double) {
        val allowNeg = _state.value.activeBusiness?.allowNegativeStock ?: false
        _state.update { s ->
            var limitHitMessage: String? = null
            val targetItem = s.cart.firstOrNull { it.cartKey == cartKeyOrProductId }
                ?: s.cart.firstOrNull { it.productId == cartKeyOrProductId }
                ?: return@update s
            val otherQtyForProd = s.cart.filter { it.productId == targetItem.productId && it.cartKey != targetItem.cartKey }.sumOf { it.qty }
            val updated = s.cart.mapNotNull { item ->
                if (item.cartKey != targetItem.cartKey) return@mapNotNull item
                val nextQty = ((item.qty + delta) * 100.0).toLong() / 100.0
                when {
                    nextQty <= 0.0 -> null
                    item.imeiOrSerial.isNotBlank() && nextQty > 1.0 -> {
                        limitHitMessage = "Serialized IMEI item quantity must be 1."
                        item
                    }
                    otherQtyForProd + nextQty > item.availableStock && !allowNeg -> {
                        limitHitMessage = "Max available stock reached (${item.availableStock})."
                        item
                    }
                    else -> item.copy(qty = nextQty)
                }
            }
            if (limitHitMessage != null) {
                s.copy(cart = updated, bannerMessage = limitHitMessage, bannerIsError = true)
            } else {
                s.copy(cart = updated)
            }
        }
    }

    fun setCartItemQty(cartKeyOrProductId: String, exactQty: Double) {
        val allowNeg = _state.value.activeBusiness?.allowNegativeStock ?: false
        _state.update { s ->
            var limitHitMessage: String? = null
            val targetItem = s.cart.firstOrNull { it.cartKey == cartKeyOrProductId }
                ?: s.cart.firstOrNull { it.productId == cartKeyOrProductId }
                ?: return@update s
            val otherQtyForProd = s.cart.filter { it.productId == targetItem.productId && it.cartKey != targetItem.cartKey }.sumOf { it.qty }
            val maxAllowed = (targetItem.availableStock - otherQtyForProd).coerceAtLeast(0.0)
            val updated = s.cart.mapNotNull { item ->
                if (item.cartKey != targetItem.cartKey) return@mapNotNull item
                when {
                    exactQty <= 0.0 -> null
                    item.imeiOrSerial.isNotBlank() && exactQty > 1.0 -> {
                        limitHitMessage = "Serialized IMEI item quantity must be 1."
                        item.copy(qty = 1.0)
                    }
                    exactQty > maxAllowed && !allowNeg -> {
                        limitHitMessage = "Max available stock reached (${item.availableStock})."
                        item.copy(qty = maxAllowed)
                    }
                    else -> item.copy(qty = exactQty)
                }
            }
            if (limitHitMessage != null) {
                s.copy(cart = updated, bannerMessage = limitHitMessage, bannerIsError = true)
            } else {
                s.copy(cart = updated)
            }
        }
    }

    fun toggleCartWholesale(enabled: Boolean) {
        _state.update { s ->
            s.copy(
                cartWholesaleEnabled = enabled,
                cart = s.cart.map { it.copy(useWholesale = enabled && it.wholesalePrice > 0.0) }
            )
        }
    }

    fun toggleItemWholesale(cartKeyOrProductId: String) {
        _state.update { s ->
            val target = s.cart.firstOrNull { it.cartKey == cartKeyOrProductId }
                ?: s.cart.firstOrNull { it.productId == cartKeyOrProductId }
                ?: return@update s
            s.copy(cart = s.cart.map {
                if (it.cartKey == target.cartKey) it.copy(useWholesale = !it.useWholesale) else it
            })
        }
    }

    fun selectCartCustomer(customerId: String, customerName: String) {
        _state.update { it.copy(cartCustomerId = customerId, cartCustomerName = customerName) }
    }

    fun setCartCustomerTaxId(taxId: String) {
        _state.update { it.copy(cartCustomerTaxId = taxId) }
    }

    fun setCartOrderType(orderType: String) {
        _state.update { it.copy(cartOrderType = orderType) }
    }

    fun setCartTableNumber(tableNumber: String) {
        _state.update { it.copy(cartTableNumber = tableNumber) }
    }

    fun setCartKotNotes(notes: String) {
        _state.update { it.copy(cartKotNotes = notes) }
    }

    fun setCartDiscount(discount: Double) {
        _state.update { it.copy(cartDiscount = discount.coerceAtLeast(0.0)) }
    }

    fun clearCart() {
        val defaultWs = IndustryProfiles.forBusiness(_state.value.activeBusiness).defaultWholesaleOn
        _state.update {
            it.copy(
                cart = emptyList(),
                cartWholesaleEnabled = defaultWs,
                cartCustomerId = "",
                cartCustomerName = "Walk-in Customer",
                cartCustomerTaxId = "",
                cartDiscount = 0.0,
                cartNotes = "",
                cartKotNotes = "",
                cartIdempotencyKey = UUID.randomUUID().toString(),
                lastCompletedSale = null
            )
        }
    }

    fun dismissCompletedSale() {
        _state.update { it.copy(lastCompletedSale = null) }
    }

    fun holdCurrentBill(label: String) {
        val biz = _state.value.activeBusiness ?: return
        val s = _state.value
        if (s.cart.isEmpty()) return
        val profile = IndustryProfiles.forBusiness(biz)
        val orderType = if (profile.showTablesKot) s.cartOrderType else ""
        val tableNumber = if (profile.showTablesKot && s.cartOrderType.equals("Dine-In", true)) s.cartTableNumber else ""
        val kotNotes = if (profile.showTablesKot) s.cartKotNotes else ""
        val items = s.cart.map {
            SaleLineItem(
                productId = it.productId, name = it.name, unit = it.unit, qty = it.qty,
                unitPrice = it.activePrice, costPrice = it.costPrice,
                itemDiscount = it.itemDiscount, wholesaleRateUsed = it.useWholesale, lineTotal = it.lineTotal,
                variantInfo = it.variantInfo, batchNumber = it.batchNumber, expiryDate = it.expiryDate,
                imeiOrSerial = it.imeiOrSerial, warrantyMonths = it.warrantyMonths
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.holdBill(
                biz, label, s.cartCustomerId, s.cartCustomerName, items, s.cartWholesaleEnabled, s.cartDiscount,
                orderType = orderType, tableNumber = tableNumber, kotNotes = kotNotes
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                clearCart()
                showBanner(if (tableNumber.isNotBlank()) "Table $tableNumber saved." else "Bill held successfully.")
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun resumeHeldBill(bill: HeldBill) {
        val bizId = _state.value.activeBusiness?.id ?: return
        val productsMap = _state.value.products.associateBy { it.id }
        val restored = bill.items.map { item ->
            val p = productsMap[item.productId]
            CartItem(
                productId = item.productId,
                name = item.name,
                unit = item.unit,
                qty = item.qty,
                retailPrice = p?.retailPrice ?: item.unitPrice,
                wholesalePrice = p?.wholesalePrice ?: item.unitPrice,
                costPrice = p?.purchasePrice ?: item.costPrice,
                availableStock = p?.stockQty ?: 999.0,
                itemDiscount = item.itemDiscount,
                useWholesale = item.wholesaleRateUsed,
                variantInfo = item.variantInfo.ifBlank { p?.variantInfo.orEmpty() },
                batchNumber = item.batchNumber.ifBlank { p?.batchNumber.orEmpty() },
                expiryDate = item.expiryDate.ifBlank { p?.expiryDate.orEmpty() },
                imeiOrSerial = item.imeiOrSerial,
                warrantyMonths = item.warrantyMonths
            )
        }
        _state.update {
            it.copy(
                cart = restored,
                cartCustomerId = bill.customerId,
                cartCustomerName = bill.customerName.ifBlank { "Walk-in Customer" },
                cartWholesaleEnabled = bill.wholesaleApplied,
                cartDiscount = bill.discountAmount,
                cartOrderType = bill.orderType.ifBlank { it.cartOrderType },
                cartTableNumber = bill.tableNumber.ifBlank { it.cartTableNumber },
                cartKotNotes = bill.kotNotes.ifBlank { bill.notes },
                cartIdempotencyKey = UUID.randomUUID().toString()
            )
        }
        viewModelScope.launch {
            tradingRepo.deleteHeldBill(bizId, bill.id)
        }
        showBanner("Resumed held bill: ${bill.label}")
    }

    fun deleteHeldBill(bill: HeldBill) {
        val bizId = _state.value.activeBusiness?.id ?: return
        viewModelScope.launch {
            tradingRepo.deleteHeldBill(bizId, bill.id)
                .onSuccess { showBanner("Discarded held bill: ${bill.label}") }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not discard held bill."), true) }
        }
    }

    fun holdCurrentAndResumeBill(holdLabel: String, billToResume: HeldBill) {
        val biz = _state.value.activeBusiness ?: return
        val s = _state.value
        if (s.cart.isEmpty()) {
            resumeHeldBill(billToResume)
            return
        }
        val profile = IndustryProfiles.forBusiness(biz)
        val orderType = if (profile.showTablesKot) s.cartOrderType else ""
        val tableNumber = if (profile.showTablesKot && s.cartOrderType.equals("Dine-In", true)) s.cartTableNumber else ""
        val kotNotes = if (profile.showTablesKot) s.cartKotNotes else ""
        val items = s.cart.map {
            SaleLineItem(
                productId = it.productId, name = it.name, unit = it.unit, qty = it.qty,
                unitPrice = it.activePrice, costPrice = it.costPrice,
                itemDiscount = it.itemDiscount, wholesaleRateUsed = it.useWholesale, lineTotal = it.lineTotal,
                variantInfo = it.variantInfo, batchNumber = it.batchNumber, expiryDate = it.expiryDate,
                imeiOrSerial = it.imeiOrSerial, warrantyMonths = it.warrantyMonths
            )
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.holdBill(
                biz, holdLabel, s.cartCustomerId, s.cartCustomerName, items, s.cartWholesaleEnabled, s.cartDiscount,
                orderType = orderType, tableNumber = tableNumber, kotNotes = kotNotes
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                resumeHeldBill(billToResume)
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun completeSale(
        paymentMethod: String,
        amountReceived: Double,
        notes: String = "",
        customerTaxIdOverride: String? = null
    ) {
        val biz = _state.value.activeBusiness ?: return
        val s = _state.value
        if (s.cart.isEmpty()) {
            showBanner("Add at least one item to the bill.", true)
            return
        }
        if (paymentMethod == "CREDIT" && s.cartCustomerId.isBlank()) {
            showBanner("Please select a Khata customer for Credit / Udhaar sales.", true)
            return
        }
        val profile = IndustryProfiles.forBusiness(biz)
        val orderType = if (profile.showTablesKot) s.cartOrderType else ""
        val tableNumber = if (profile.showTablesKot && s.cartOrderType.equals("Dine-In", true)) s.cartTableNumber else ""
        val kotNotes = if (profile.showTablesKot) s.cartKotNotes else ""
        val customerTaxId = (customerTaxIdOverride ?: s.cartCustomerTaxId).trim()
        val items = s.cart.map {
            SaleLineItem(
                productId = it.productId, name = it.name, unit = it.unit, qty = it.qty,
                unitPrice = it.activePrice, costPrice = it.costPrice,
                itemDiscount = it.itemDiscount, wholesaleRateUsed = it.useWholesale, lineTotal = it.lineTotal,
                variantInfo = it.variantInfo, batchNumber = it.batchNumber, expiryDate = it.expiryDate,
                imeiOrSerial = it.imeiOrSerial, warrantyMonths = it.warrantyMonths
            )
        }
        val subtotal = items.sumOf { it.lineTotal }
        val taxable = (subtotal - s.cartDiscount).coerceAtLeast(0.0)
        val taxAmount = if (biz.taxEnabled) taxable * (biz.taxRatePercent / 100.0) else 0.0
        val grandTotal = taxable + taxAmount
        val received = if (paymentMethod != "CREDIT" && amountReceived <= 0.0) grandTotal else amountReceived

        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.completeSaleCheckout(
                business = biz,
                customerId = s.cartCustomerId,
                customerName = s.cartCustomerName,
                items = items,
                discountAmount = s.cartDiscount,
                taxAmount = taxAmount,
                paymentMethod = paymentMethod,
                amountReceivedInput = received,
                wholesaleApplied = s.cartWholesaleEnabled,
                notes = notes,
                idempotencyKey = s.cartIdempotencyKey,
                orderType = orderType,
                tableNumber = tableNumber,
                kotNotes = kotNotes,
                customerTaxId = customerTaxId
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess { sale ->
                val customerPhone = s.customers.firstOrNull { it.id == sale.customerId }?.phone.orEmpty()
                sale.items.filter { it.imeiOrSerial.isNotBlank() }.forEach { soldItem ->
                    viewModelScope.launch {
                        runCatching {
                            financeRepo.saveWarrantyRecord(
                                business = biz,
                                productName = soldItem.name,
                                imeiOrSerial = soldItem.imeiOrSerial,
                                customerName = sale.customerName.ifBlank { "Walk-in Customer" },
                                customerPhone = customerPhone,
                                invoiceNumber = sale.invoiceNumber,
                                warrantyMonths = soldItem.warrantyMonths,
                                notes = "Auto-logged from POS"
                            )
                        }
                    }
                }
                val defaultWs = profile.defaultWholesaleOn
                _state.update {
                    it.copy(
                        cart = emptyList(),
                        cartWholesaleEnabled = defaultWs,
                        cartCustomerId = "",
                        cartCustomerName = "Walk-in Customer",
                        cartCustomerTaxId = "",
                        cartDiscount = 0.0,
                        cartKotNotes = "",
                        cartIdempotencyKey = UUID.randomUUID().toString(),
                        lastCompletedSale = sale,
                        bannerMessage = "Sale ${sale.invoiceNumber} completed!",
                        bannerIsError = false
                    )
                }
            }.onFailure { err ->
                showBanner(friendlyErrorMessage(err, "Checkout failed."), true)
            }
        }
    }

    fun processSaleReturn(
        sale: Sale,
        returnAmount: Double,
        restock: Boolean,
        reason: String,
        refundMethod: String = "CASH",
        returnedItems: Map<String, Double> = emptyMap(),
        openExchangeInPos: Boolean = false
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.processSaleReturn(biz, sale, returnAmount, restock, reason, refundMethod, returnedItems)
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                if (openExchangeInPos) {
                    _state.update {
                        it.copy(
                            cart = emptyList(),
                            cartCustomerId = sale.customerId,
                            cartCustomerName = sale.customerName.ifBlank { "Walk-in Customer" },
                            cartDiscount = 0.0,
                            cartNotes = "Exchange for ${sale.invoiceNumber} (Credit ${formatPkr(returnAmount)})",
                            cartIdempotencyKey = UUID.randomUUID().toString(),
                            bannerMessage = "Return saved! Add exchange items for ${sale.customerName}.",
                            bannerIsError = false
                        )
                    }
                    navigateTo(AppScreen.Pos)
                } else {
                    showBanner("Return processed ($refundMethod).")
                }
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- Customers, Suppliers & Purchases ---
    fun addCustomer(name: String, phone: String, address: String, openingBalance: Double, creditLimit: Double, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.saveCustomer(biz, null, name, phone, address, openingBalance, creditLimit, "")
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Customer added."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun receiveCustomerPayment(customer: Customer, amount: Double, method: String, notes: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.receiveCustomerPayment(biz, customer, amount, method, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Payment received from ${customer.name}."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun addSupplier(name: String, company: String, phone: String, address: String, openingBalance: Double, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.saveSupplier(biz, name, company, phone, address, openingBalance, "")
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Supplier added."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun paySupplier(supplier: Supplier, amount: Double, method: String, notes: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.paySupplier(biz, supplier, amount, method, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Payment recorded for ${supplier.name}."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun recordPurchase(
        supplier: Supplier,
        items: List<PurchaseLineItem>,
        discount: Double,
        paidAmount: Double,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = tradingRepo.recordPurchase(biz, supplier, items, discount, paidAmount, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Purchase recorded & stock updated."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- Finance & Documents ---
    fun addExpense(title: String, category: String, amount: Double, accountType: String, notes: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.addExpense(biz, title, category, amount, accountType, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Expense recorded."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun openCashShift(openingCash: Double, notes: String = "") {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.openCashShift(biz, todayDayKey(), openingCash, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Register shift opened (${formatPkr(openingCash)}).") }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun recordCashClosing(
        openingCash: Double,
        cashSales: Double,
        cashKhataIn: Double = 0.0,
        cashOutflows: Double = 0.0,
        cashExpenses: Double,
        actualCash: Double,
        notes: String
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.recordCashClosing(
                biz, openingCash, cashSales, cashKhataIn, cashOutflows, cashExpenses, actualCash, notes
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Daily Z-Report closing saved.") }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun createDocument(docType: String, partyName: String, grandTotal: Double, notes: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.createDocument(biz, docType, partyName, grandTotal, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Document created."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- Recurring Bills (#9) ---
    fun saveRecurringBill(
        title: String,
        category: String,
        amount: Double,
        accountType: String,
        frequency: String,
        dueDay: Long,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.saveRecurringBill(biz, title, category, amount, accountType, frequency, dueDay, notes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Recurring bill saved."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not save recurring bill."), true) }
        }
    }

    fun payRecurringBill(bill: RecurringBill, periodKey: String) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.payRecurringBill(biz, bill, periodKey)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("${bill.title} marked paid & logged in expenses.") }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not pay bill."), true) }
        }
    }

    fun deleteRecurringBill(billId: String) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.deleteRecurringBill(biz.id, billId)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Recurring bill removed.") }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not remove bill."), true) }
        }
    }

    // --- Warranty & IMEI Tracker (#10) ---
    fun saveWarrantyRecord(
        productName: String,
        imeiOrSerial: String,
        customerName: String,
        customerPhone: String,
        invoiceNumber: String,
        warrantyMonths: Long,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.saveWarrantyRecord(
                biz, productName, imeiOrSerial, customerName, customerPhone, invoiceNumber, warrantyMonths, notes
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Warranty record saved."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not save warranty record."), true) }
        }
    }

    fun updateWarrantyStatus(recordId: String, status: String, claimNotes: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.updateWarrantyStatus(biz.id, recordId, status, claimNotes)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Warranty status updated to $status."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not update warranty status."), true) }
        }
    }

    fun deleteWarrantyRecord(recordId: String) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = financeRepo.deleteWarrantyRecord(biz.id, recordId)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Warranty record deleted.") }
                .onFailure { showBanner(friendlyErrorMessage(it, "Could not delete warranty record."), true) }
        }
    }

    // --- Staff, Branches, Subscription, Support ---
    fun addStaff(name: String, email: String, phone: String, role: String, permissions: List<String>, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.addStaff(biz, name, email, phone, role, permissions)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Staff member added."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun updateStaffPermissions(staff: StaffMember, permissions: List<String>) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.updateStaffPermissions(biz, staff.id, staff.name, permissions)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Updated access for ${staff.name}.") }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun addBranch(name: String, address: String, phone: String, manager: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.addBranch(biz, name, address, phone, manager)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Branch added."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun submitSubscriptionPayment(
        planId: String,
        cycle: String,
        amountPkr: Double,
        method: String,
        txnId: String,
        notes: String,
        originalAmountPkr: Double = amountPkr,
        discountAmountPkr: Double = 0.0,
        promoCode: String = "",
        proofImageBase64: String = "",
        onDone: () -> Unit = {}
    ) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.submitSubscriptionPayment(
                business = biz,
                planId = planId,
                billingCycle = cycle,
                amountPkr = amountPkr,
                paymentMethod = method,
                transactionId = txnId,
                notes = notes,
                originalAmountPkr = originalAmountPkr,
                discountAmountPkr = discountAmountPkr,
                promoCode = promoCode,
                proofImageBase64 = proofImageBase64
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                showBanner("Payment proof submitted! Pending verification.")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun validatePromoCoupon(code: String, onResult: (PromoCoupon?, String?) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.validatePromoCoupon(code)
            _state.update { it.copy(busy = false) }
            res.onSuccess { onResult(it, null) }
                .onFailure { onResult(null, it.message ?: "Invalid coupon code.") }
        }
    }

    fun dismissAnnouncement(key: String) {
        _state.update { it.copy(dismissedAnnouncementKey = key) }
    }

    fun createSupportTicket(subject: String, message: String, onDone: () -> Unit = {}) {
        val biz = _state.value.activeBusiness ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.createSupportTicket(biz, subject, message)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Support ticket submitted."); onDone() }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    // --- Super Admin ---
    fun refreshAdminData(forceServer: Boolean = true) {
        if (!_state.value.isSuperAdmin) return
        viewModelScope.launch {
            val bRes = businessRepo.adminFetchAllBusinesses(forceServer)
            val pRes = businessRepo.adminFetchAllPayments(forceServer)
            val tRes = businessRepo.adminFetchAllTickets(forceServer)
            val firstError = bRes.exceptionOrNull() ?: pRes.exceptionOrNull() ?: tRes.exceptionOrNull()
            _state.update { s ->
                s.copy(
                    adminBusinesses = bRes.getOrElse { s.adminBusinesses },
                    adminPayments = pRes.getOrElse { s.adminPayments },
                    adminTickets = tRes.getOrElse { s.adminTickets }
                )
            }
            if (firstError != null) {
                showBanner(friendlyErrorMessage(firstError, "Failed to refresh admin data."), true)
            }
        }
    }

    fun adminToggleBusinessStatus(businessId: String, targetStatus: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminUpdateBusinessStatus(businessId, targetStatus)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Business status set to $targetStatus."); refreshAdminData(forceServer = true) }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun adminReviewPayment(payment: SubscriptionPayment, status: String, note: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val bonusDays = _state.value.platformConfig.referralBonusDays.coerceIn(0L, 90L)
            val res = businessRepo.adminReviewPayment(payment, status, note, referralBonusDays = bonusDays)
            _state.update { it.copy(busy = false) }
            res.onSuccess { endDate ->
                val cleanNote = note.trim().take(300)
                _state.update { s ->
                    val updatedAdminPayments = s.adminPayments.map { p ->
                        if (p.id == payment.id) p.copy(status = status, adminNote = cleanNote) else p
                    }
                    val updatedOwnerPayments = s.subscriptionPayments.map { p ->
                        if (p.id == payment.id) p.copy(status = status, adminNote = cleanNote) else p
                    }
                    val updatedAdminBusinesses = if (status == "APPROVED") {
                        s.adminBusinesses.map { b ->
                            if (b.id == payment.businessId) {
                                b.copy(
                                    planId = payment.planId,
                                    subscriptionStatus = "ACTIVE",
                                    subscriptionEndsAt = endDate ?: b.subscriptionEndsAt
                                )
                            } else b
                        }
                    } else s.adminBusinesses
                    val updatedActiveBiz = if (status == "APPROVED" && s.activeBusiness?.id == payment.businessId) {
                        s.activeBusiness.copy(
                            planId = payment.planId,
                            subscriptionStatus = "ACTIVE",
                            subscriptionEndsAt = endDate ?: s.activeBusiness.subscriptionEndsAt
                        )
                    } else s.activeBusiness
                    s.copy(
                        adminPayments = updatedAdminPayments,
                        subscriptionPayments = updatedOwnerPayments,
                        adminBusinesses = updatedAdminBusinesses,
                        activeBusiness = updatedActiveBiz
                    )
                }
                showBanner(
                    if (status == "APPROVED") "Payment approved & ${payment.planId} plan activated."
                    else "Payment marked $status."
                )
                refreshAdminData(forceServer = true)
            }.onFailure {
                showBanner(friendlyErrorMessage(it, "Could not update payment status."), true)
            }
        }
    }

    fun adminUpdateBusinessSubscription(
        businessId: String,
        planId: String,
        subscriptionStatus: String,
        businessStatus: String,
        extendDays: Long? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminUpdateBusinessSubscription(
                businessId = businessId,
                planId = planId,
                subscriptionStatus = subscriptionStatus,
                businessStatus = businessStatus,
                extendDays = extendDays
            )
            _state.update { it.copy(busy = false) }
            res.onSuccess { newEnd ->
                _state.update { s ->
                    s.copy(
                        adminBusinesses = s.adminBusinesses.map { b ->
                            if (b.id == businessId) {
                                b.copy(
                                    planId = planId,
                                    subscriptionStatus = subscriptionStatus,
                                    businessStatus = businessStatus,
                                    subscriptionEndsAt = newEnd ?: b.subscriptionEndsAt
                                )
                            } else b
                        }
                    )
                }
                showBanner(
                    if (extendDays != null && extendDays > 0L) "Plan updated & extended +$extendDays days."
                    else "Business plan & status updated."
                )
                onDone()
            }.onFailure {
                showBanner(friendlyErrorMessage(it, "Could not update business subscription."), true)
            }
        }
    }

    fun adminReplyTicket(ticketId: String, status: String, reply: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminReplyTicket(ticketId, status, reply)
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                _state.update { s ->
                    s.copy(
                        adminTickets = s.adminTickets.map { t ->
                            if (t.id == ticketId) t.copy(status = status, adminReply = reply.trim().take(1000)) else t
                        }
                    )
                }
                showBanner("Ticket marked $status.")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun adminSavePlatformConfig(config: PlatformConfig, summary: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminSavePlatformConfig(config, summary)
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                _state.update { it.copy(platformConfig = config) }
                showBanner("Platform settings saved & synced live!")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it, "Could not save platform settings."), true) }
        }
    }

    fun adminSavePromoCoupon(
        code: String,
        description: String,
        discountType: String,
        discountValue: Double,
        maxUses: Long,
        expiresAtMillis: Long,
        active: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminSavePromoCoupon(code, description, discountType, discountValue, maxUses, expiresAtMillis, active)
            _state.update { it.copy(busy = false) }
            res.onSuccess {
                showBanner("Promo coupon ${code.trim().uppercase()} saved.")
                onDone()
            }.onFailure { showBanner(friendlyErrorMessage(it, "Could not save coupon."), true) }
        }
    }

    fun adminTogglePromoCoupon(coupon: PromoCoupon, active: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminTogglePromoCoupon(coupon, active)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Coupon ${coupon.code} ${if (active) "activated" else "paused"}.") }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    fun adminDeletePromoCoupon(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val res = businessRepo.adminDeletePromoCoupon(code)
            _state.update { it.copy(busy = false) }
            res.onSuccess { showBanner("Coupon $code deleted.") }
                .onFailure { showBanner(friendlyErrorMessage(it), true) }
        }
    }

    override fun onCleared() {
        stopListeners()
        super.onCleared()
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                AppViewModel(
                    businessRepo = BusinessRepository(db),
                    catalogRepo = CatalogRepository(db),
                    tradingRepo = TradingRepository(db),
                    financeRepo = FinanceRepository(db)
                )
            }
        }
    }
}
