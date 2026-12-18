package com.example.data

import android.util.Log
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AccountType
import com.example.model.AuditLog
import com.example.model.AuditSeverity
import com.example.model.BarcodeType
import com.example.model.BillCompletionResult
import com.example.model.Branch
import com.example.model.BranchType
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.CartEntry
import com.example.model.Customer
import com.example.model.CustomerMessageLog
import com.example.model.CustomerSegment
import com.example.model.DEFAULT_SMS_TEMPLATE
import com.example.model.DEFAULT_UPI_ID
import com.example.model.DEFAULT_UPI_PAYEE
import com.example.model.DEFAULT_WHATSAPP_TEMPLATE
import com.example.model.DocKind
import com.example.model.Employee
import com.example.model.EntryType
import com.example.model.FulfillmentStatus
import com.example.model.ImportedProductRow
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTemplate
import com.example.model.LedgerEntry
import com.example.model.LoyaltyTier
import com.example.model.LoyaltyTransaction
import com.example.model.LoyaltyTxType
import com.example.model.MembershipPlan
import com.example.model.MessageChannel
import com.example.model.MessageDeliveryStatus
import com.example.model.MessageTemplateKind
import com.example.model.MovementType
import com.example.model.PaymentMethod
import com.example.model.PlanStatus
import com.example.model.PoOrderKind
import com.example.model.PoStatus
import com.example.model.Product
import com.example.model.PublicStorefront
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.StockMovement
import com.example.model.SubscriptionTier
import com.example.model.Supplier
import com.example.model.ThreeWayMatchStatus
import com.example.model.UserProfile
import com.example.model.safeEnum
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

class RetailRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun actorEmail(): String = (auth.currentUser?.email ?: "").take(120)

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun bizCollection(uid: String) = userDoc(uid).collection("businesses")
    private fun bizDoc(uid: String, bizId: String) = bizCollection(uid).document(bizId)

    private fun <T> observeSubcollection(
        query: Query,
        clazz: Class<T>,
        uid: String,
        path: String
    ): Flow<List<T>> = flow {
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(clazz, ServerTimestampBehavior.ESTIMATE)
                        }.onFailure { err ->
                            Log.w("RetailRepository", "Skipping malformed doc ${doc.id} in $path: ${err.message}")
                        }.getOrNull()
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    runCatching {
                        snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    }.onFailure { err ->
                        Log.w("RetailRepository", "User profile parse warning for $uid: ${err.message}")
                    }.getOrNull()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeBusinesses(uid: String): Flow<List<Business>> =
        observeSubcollection(
            bizCollection(uid),
            Business::class.java,
            uid,
            "users/$uid/businesses"
        ).map { list ->
            list.sortedWith(
                compareBy<Business> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.name.lowercase() }
            )
        }

    fun observeBranches(uid: String, bizId: String): Flow<List<Branch>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("branches"),
            Branch::class.java,
            uid,
            "users/$uid/businesses/$bizId/branches"
        ).map { list ->
            list.sortedWith(
                compareBy<Branch> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.name.lowercase() }
            )
        }

    fun observeProducts(uid: String, bizId: String): Flow<List<Product>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("products").orderBy("name", Query.Direction.ASCENDING),
            Product::class.java,
            uid,
            "users/$uid/businesses/$bizId/products"
        )

    fun observeInvoices(uid: String, bizId: String): Flow<List<Invoice>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("invoices").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            Invoice::class.java,
            uid,
            "users/$uid/businesses/$bizId/invoices"
        )

    fun observeStockMovements(uid: String, bizId: String): Flow<List<StockMovement>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("stockMovements").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            StockMovement::class.java,
            uid,
            "users/$uid/businesses/$bizId/stockMovements"
        )

    fun observeSuppliers(uid: String, bizId: String): Flow<List<Supplier>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("suppliers").orderBy("name", Query.Direction.ASCENDING),
            Supplier::class.java,
            uid,
            "users/$uid/businesses/$bizId/suppliers"
        )

    fun observePurchaseOrders(uid: String, bizId: String): Flow<List<PurchaseOrder>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("purchaseOrders").orderBy("createdAt", Query.Direction.DESCENDING).limit(100),
            PurchaseOrder::class.java,
            uid,
            "users/$uid/businesses/$bizId/purchaseOrders"
        )

    fun observeCustomers(uid: String, bizId: String): Flow<List<Customer>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("customers").orderBy("totalSpent", Query.Direction.DESCENDING),
            Customer::class.java,
            uid,
            "users/$uid/businesses/$bizId/customers"
        )

    fun observeLedgerEntries(uid: String, bizId: String): Flow<List<LedgerEntry>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("ledgerEntries").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            LedgerEntry::class.java,
            uid,
            "users/$uid/businesses/$bizId/ledgerEntries"
        )

    fun observeEmployees(uid: String, bizId: String): Flow<List<Employee>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("employees").orderBy("name", Query.Direction.ASCENDING),
            Employee::class.java,
            uid,
            "users/$uid/businesses/$bizId/employees"
        )

    fun observeAuditLogs(uid: String, bizId: String): Flow<List<AuditLog>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("auditLogs").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            AuditLog::class.java,
            uid,
            "users/$uid/businesses/$bizId/auditLogs"
        )

    fun observeLoyaltyTransactions(uid: String, bizId: String): Flow<List<LoyaltyTransaction>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("loyaltyTransactions").orderBy("createdAt", Query.Direction.DESCENDING).limit(200),
            LoyaltyTransaction::class.java,
            uid,
            "users/$uid/businesses/$bizId/loyaltyTransactions"
        )

    fun observeMessageHistory(uid: String, bizId: String): Flow<List<CustomerMessageLog>> =
        observeSubcollection(
            bizDoc(uid, bizId).collection("messageHistory").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            CustomerMessageLog::class.java,
            uid,
            "users/$uid/businesses/$bizId/messageHistory"
        )

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val snap = userDoc(uid).get().await()
            val displayName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "SANTRIX Owner").take(80)
            val email = actorEmail()
            if (!snap.exists()) {
                userDoc(uid).set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "email" to email,
                        "activeBusinessId" to "",
                        "subscriptionTier" to SubscriptionTier.GROWTH.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDoc(uid).update(
                    mapOf(
                        "displayName" to displayName,
                        "email" to email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createBusiness(
        name: String,
        businessType: BusinessType,
        gstin: String,
        currencySymbol: String,
        address: String,
        phone: String,
        branchName: String,
        city: String,
        loadStarterCatalog: Boolean,
        actorRole: StaffRole
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(100)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Business name must be at least 2 characters."))
        val bizRef = bizCollection(uid).document()
        val bizId = bizRef.id
        val branchRef = bizRef.collection("branches").document()
        val branchId = branchRef.id

        return try {
            val batch = db.batch()
            batch.set(
                bizRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "businessType" to businessType.name,
                    "gstin" to gstin.trim().take(20),
                    "currencySymbol" to currencySymbol.ifBlank { "₹" }.take(5),
                    "defaultTaxPercent" to businessType.defaultGst,
                    "address" to address.trim().take(200),
                    "phone" to phone.trim().take(25),
                    "planName" to SubscriptionTier.GROWTH.name,
                    "planStatus" to PlanStatus.ACTIVE.name,
                    "schemaVersion" to 2L,
                    "localeCode" to "en",
                    "invoiceTemplate" to InvoiceTemplate.PREMIUM_GREEN_ORANGE.name,
                    "approvalThreshold" to 2000.0,
                    "enabledModules" to listOf("CORE", "ECOMMERCE", businessType.defaultModuleGroup),
                    "customFieldLabels" to "",
                    "franchiseParentId" to "",
                    "loyaltyRupeesPerPoint" to 100.0,
                    "loyaltyPointValue" to 1.0,
                    "invoiceRoundOffEnabled" to true,
                    "autoSendBillMessage" to false,
                    "autoSendSmsMessage" to false,
                    "smsSenderId" to "",
                    "whatsappTemplateText" to DEFAULT_WHATSAPP_TEMPLATE,
                    "smsTemplateText" to DEFAULT_SMS_TEMPLATE,
                    "upiId" to DEFAULT_UPI_ID,
                    "upiPayeeName" to DEFAULT_UPI_PAYEE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                branchRef,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "name" to branchName.trim().ifBlank { "Main Store" }.take(80),
                    "branchType" to if (businessType == BusinessType.WAREHOUSE) BranchType.WAREHOUSE.name else BranchType.RETAIL_STORE.name,
                    "city" to city.trim().take(60),
                    "counterCount" to 3L,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "activeBusinessId" to bizId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val auditRef = bizRef.collection("auditLogs").document()
            batch.set(
                auditRef,
                auditPayload(
                    uid = uid,
                    bizId = bizId,
                    role = actorRole,
                    action = "BUSINESS_CREATED",
                    module = "TENANT",
                    details = "Registered $cleanName (${businessType.label})",
                    severity = AuditSeverity.INFO
                )
            )

            if (loadStarterCatalog) {
                val whRef = bizRef.collection("branches").document()
                batch.set(
                    whRef,
                    mapOf(
                        "userId" to uid,
                        "businessId" to bizId,
                        "name" to "Central Warehouse",
                        "branchType" to BranchType.WAREHOUSE.name,
                        "city" to city.trim().take(60),
                        "counterCount" to 1L,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val starterProducts = starterCatalogFor(businessType)
                val nowMs = System.currentTimeMillis()
                starterProducts.forEachIndexed { idx, spec ->
                    val prodRef = bizRef.collection("products").document()
                    val targetBranch = if (idx == starterProducts.lastIndex) whRef.id else branchId
                    val expiry = if (spec.daysToExpiry > 0) nowMs + spec.daysToExpiry * 86_400_000L else 0L
                    batch.set(
                        prodRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to bizId,
                            "branchId" to targetBranch,
                            "name" to spec.name,
                            "sku" to spec.sku,
                            "barcode" to spec.barcode,
                            "skcCode" to RetailDomainLogic.generateSkcCode(spec.category, spec.barcode, spec.sku),
                            "category" to spec.category,
                            "unit" to spec.unit,
                            "variantLabel" to spec.variant,
                            "costPrice" to spec.cost,
                            "sellingPrice" to spec.price,
                            "gstPercent" to spec.gst,
                            "stockQty" to spec.stock,
                            "reorderLevel" to spec.reorder,
                            "damagedQty" to 0.0,
                            "batchNumber" to "B26-${101 + idx}",
                            "expiryEpochMs" to expiry,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val supRef = bizRef.collection("suppliers").document()
                batch.set(
                    supRef,
                    mapOf(
                        "userId" to uid,
                        "businessId" to bizId,
                        "name" to "Apex National Distributors",
                        "phone" to "+91 98201 44110",
                        "email" to "orders@apexdist.in",
                        "gstin" to "27AABCA8912K1Z5",
                        "category" to businessType.label.take(60),
                        "balancePayable" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val custRef = bizRef.collection("customers").document()
                batch.set(
                    custRef,
                    mapOf(
                        "userId" to uid,
                        "businessId" to bizId,
                        "name" to "Ananya Sharma",
                        "phone" to "+91 98450 22319",
                        "email" to "ananya.s@example.com",
                        "loyaltyPoints" to 240L,
                        "totalSpent" to 8450.0,
                        "tier" to LoyaltyTier.SILVER.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val empRef = bizRef.collection("employees").document()
                batch.set(
                    empRef,
                    mapOf(
                        "userId" to uid,
                        "businessId" to bizId,
                        "branchId" to branchId,
                        "name" to "Rohan Verma",
                        "role" to StaffRole.CASHIER.name,
                        "phone" to "+91 99001 77412",
                        "monthlySalary" to 24000.0,
                        "active" to true,
                        "lastPaidMonth" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(bizId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/businesses/$bizId")
            Result.failure(e)
        }
    }

    suspend fun setActiveBusinessId(bizId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val displayName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "SANTRIX Owner").take(80)
                userDoc(uid).set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "email" to actorEmail(),
                        "activeBusinessId" to bizId.take(128),
                        "subscriptionTier" to SubscriptionTier.GROWTH.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDoc(uid).update(
                    mapOf(
                        "activeBusinessId" to bizId.take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateBusinessProfile(
        bizId: String,
        name: String,
        businessType: BusinessType,
        gstin: String,
        currencySymbol: String,
        address: String,
        phone: String,
        upiId: String,
        upiPayeeName: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(100)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Store name must be at least 2 characters."))
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId),
                mapOf(
                    "name" to cleanName,
                    "businessType" to businessType.name,
                    "gstin" to gstin.trim().take(20),
                    "currencySymbol" to currencySymbol.trim().ifBlank { "₹" }.take(5),
                    "defaultTaxPercent" to businessType.defaultGst,
                    "address" to address.trim().take(200),
                    "phone" to phone.trim().take(25),
                    "upiId" to upiId.trim().ifBlank { DEFAULT_UPI_ID }.take(120),
                    "upiPayeeName" to upiPayeeName.trim().ifBlank { DEFAULT_UPI_PAYEE }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid = uid,
                    bizId = bizId,
                    role = role,
                    action = "BUSINESS_PROFILE_UPDATED",
                    module = "TENANT",
                    details = "Updated store profile: $cleanName (${businessType.label})",
                    severity = AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/businesses/$bizId")
            Result.failure(e)
        }
    }

    suspend fun restoreBusinessFromStorefront(
        storefront: PublicStorefront,
        actorRole: StaffRole
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (storefront.ownerUid != uid) {
            return Result.failure(SecurityException("Storefront belongs to a different account."))
        }
        val bizId = storefront.businessId.ifBlank { storefront.id }.trim().take(128)
        if (bizId.isBlank()) return Result.failure(IllegalArgumentException("Invalid store id"))
        val bizRef = bizDoc(uid, bizId)
        return try {
            val existing = bizRef.get().await()
            if (existing.exists()) return Result.success(bizId)
            val cleanName = storefront.storeName.trim().ifBlank { "SANTRIX Store" }.let {
                if (it.length < 2) "$it Store" else it
            }.take(100)
            val typeEnum = safeEnum(storefront.businessType, BusinessType.SUPERMARKET)
            val branchRef = bizRef.collection("branches").document()
            val batch = db.batch()
            batch.set(
                bizRef,
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "businessType" to typeEnum.name,
                    "gstin" to "",
                    "currencySymbol" to storefront.currencySymbol.ifBlank { "₹" }.take(5),
                    "defaultTaxPercent" to typeEnum.defaultGst,
                    "address" to storefront.address.trim().take(200),
                    "phone" to storefront.phone.trim().take(25),
                    "planName" to SubscriptionTier.GROWTH.name,
                    "planStatus" to PlanStatus.ACTIVE.name,
                    "schemaVersion" to 2L,
                    "localeCode" to "en",
                    "invoiceTemplate" to InvoiceTemplate.PREMIUM_GREEN_ORANGE.name,
                    "approvalThreshold" to 2000.0,
                    "enabledModules" to listOf("CORE", "ECOMMERCE", typeEnum.defaultModuleGroup),
                    "customFieldLabels" to "",
                    "franchiseParentId" to "",
                    "loyaltyRupeesPerPoint" to 100.0,
                    "loyaltyPointValue" to 1.0,
                    "invoiceRoundOffEnabled" to true,
                    "autoSendBillMessage" to false,
                    "autoSendSmsMessage" to false,
                    "smsSenderId" to "",
                    "whatsappTemplateText" to DEFAULT_WHATSAPP_TEMPLATE,
                    "smsTemplateText" to DEFAULT_SMS_TEMPLATE,
                    "upiId" to storefront.effectiveUpiId(),
                    "upiPayeeName" to storefront.effectiveUpiPayeeName(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                branchRef,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "name" to "Main Store",
                    "branchType" to if (typeEnum == BusinessType.WAREHOUSE) BranchType.WAREHOUSE.name else BranchType.RETAIL_STORE.name,
                    "city" to "",
                    "counterCount" to 3L,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizRef.collection("auditLogs").document(),
                auditPayload(
                    uid = uid,
                    bizId = bizId,
                    role = actorRole,
                    action = "BUSINESS_RESTORED",
                    module = "TENANT",
                    details = "Recovered store profile $cleanName from published storefront",
                    severity = AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(bizId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, bizRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionPlan(bizId: String, tier: SubscriptionTier, role: StaffRole): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId),
                mapOf(
                    "planName" to tier.name,
                    "planStatus" to PlanStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "subscriptionTier" to tier.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val auditRef = bizDoc(uid, bizId).collection("auditLogs").document()
            batch.set(
                auditRef,
                auditPayload(uid, bizId, role, "PLAN_UPDATED", "SUBSCRIPTION", "Switched plan to ${tier.label}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/businesses/$bizId")
            Result.failure(e)
        }
    }

    suspend fun createBranch(
        bizId: String,
        name: String,
        branchType: BranchType,
        city: String,
        counterCount: Long,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(80)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Branch name must be at least 2 characters."))
        val safeCounters = counterCount.coerceIn(1L, 100L)
        val ref = bizDoc(uid, bizId).collection("branches").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "name" to cleanName,
                    "branchType" to branchType.name,
                    "city" to city.trim().take(60),
                    "counterCount" to safeCounters,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "BRANCH_ADDED", "BRANCHES", "Added ${branchType.label}: $cleanName", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        bizId: String,
        existingId: String?,
        branchId: String,
        name: String,
        sku: String,
        barcode: String,
        skcCode: String = "",
        category: String,
        unit: String,
        variantLabel: String,
        costPrice: Double,
        sellingPrice: Double,
        gstPercent: Double,
        stockQty: Double,
        reorderLevel: Double,
        batchNumber: String,
        expiryEpochMs: Long,
        role: StaffRole
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(120)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Product name is required."))
        val cleanSku = sku.trim().ifBlank { "SKU-${System.currentTimeMillis() % 100000}" }.take(40)
        val cleanBarcode = barcode.trim().ifBlank { "890${System.currentTimeMillis() % 1000000000L}" }.take(40)
        val cleanCategory = category.trim().ifBlank { "General" }.take(50)
        val cleanSkc = skcCode.trim().ifBlank {
            RetailDomainLogic.generateSkcCode(cleanCategory, cleanBarcode, cleanSku)
        }.take(60)
        val productsCol = bizDoc(uid, bizId).collection("products")
        val ref = if (existingId.isNullOrBlank()) productsCol.document() else productsCol.document(existingId)

        return try {
            val batch = db.batch()
            if (existingId.isNullOrBlank()) {
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to bizId,
                        "branchId" to branchId.take(128),
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "barcode" to cleanBarcode,
                        "skcCode" to cleanSkc,
                        "category" to cleanCategory,
                        "unit" to unit.trim().ifBlank { "pcs" }.take(20),
                        "variantLabel" to variantLabel.trim().take(60),
                        "costPrice" to max(0.0, costPrice),
                        "sellingPrice" to max(0.0, sellingPrice),
                        "gstPercent" to gstPercent.coerceIn(0.0, 40.0),
                        "stockQty" to max(0.0, stockQty),
                        "reorderLevel" to max(0.0, reorderLevel),
                        "damagedQty" to 0.0,
                        "batchNumber" to batchNumber.trim().take(40),
                        "expiryEpochMs" to max(0L, expiryEpochMs),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (stockQty > 0.0) {
                    batch.set(
                        bizDoc(uid, bizId).collection("stockMovements").document(),
                        stockMovementPayload(
                            uid = uid,
                            bizId = bizId,
                            productId = ref.id,
                            productName = cleanName,
                            fromBranchId = "",
                            toBranchId = branchId,
                            movementType = MovementType.AUDIT_ADJUST,
                            deltaQty = stockQty,
                            balanceAfter = stockQty,
                            referenceId = cleanSku,
                            note = "Initial catalog opening stock"
                        )
                    )
                }
            } else {
                batch.update(
                    ref,
                    mapOf(
                        "branchId" to branchId.take(128),
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "barcode" to cleanBarcode,
                        "skcCode" to cleanSkc,
                        "category" to cleanCategory,
                        "unit" to unit.trim().ifBlank { "pcs" }.take(20),
                        "variantLabel" to variantLabel.trim().take(60),
                        "costPrice" to max(0.0, costPrice),
                        "sellingPrice" to max(0.0, sellingPrice),
                        "gstPercent" to gstPercent.coerceIn(0.0, 40.0),
                        "stockQty" to max(0.0, stockQty),
                        "reorderLevel" to max(0.0, reorderLevel),
                        "batchNumber" to batchNumber.trim().take(40),
                        "expiryEpochMs" to max(0L, expiryEpochMs),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid, bizId, role,
                    action = if (existingId.isNullOrBlank()) "PRODUCT_CREATED" else "PRODUCT_UPDATED",
                    module = "INVENTORY",
                    details = "$cleanName ($cleanSku / $cleanSkc)",
                    severity = AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSingleProduct(
        bizId: String,
        productId: String,
        productName: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!role.canEditInventory) return Result.failure(SecurityException("Inventory permission required."))
        val ref = bizDoc(uid, bizId).collection("products").document(productId)
        return try {
            val batch = db.batch()
            batch.delete(ref)
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid = uid,
                    bizId = bizId,
                    role = role,
                    action = "PRODUCT_DELETED",
                    module = "INVENTORY",
                    details = "Deleted product ${productName.take(80)}",
                    severity = AuditSeverity.WARNING
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun resetProductList(
        bizId: String,
        role: StaffRole
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!role.canEditInventory) return Result.failure(SecurityException("Inventory permission required."))
        val productsCol = bizDoc(uid, bizId).collection("products")
        return try {
            val snap = productsCol.get().await()
            val docs = snap.documents
            docs.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { d -> batch.delete(d.reference) }
                batch.commit().await()
            }
            val auditBatch = db.batch()
            auditBatch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid = uid,
                    bizId = bizId,
                    role = role,
                    action = "PRODUCT_LIST_RESET",
                    module = "INVENTORY",
                    details = "Reset product list to 0 items (${docs.size} removed)",
                    severity = AuditSeverity.WARNING
                )
            )
            auditBatch.commit().await()
            Result.success(docs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, productsCol.path)
            Result.failure(e)
        }
    }

    suspend fun importProductsFromSpreadsheet(
        bizId: String,
        branchId: String,
        rows: List<ImportedProductRow>,
        existingProducts: List<Product>,
        role: StaffRole
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (rows.isEmpty()) return Result.failure(IllegalArgumentException("No valid product rows found in spreadsheet."))
        val productsCol = bizDoc(uid, bizId).collection("products")
        return try {
            var processed = 0
            rows.chunked(120).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { row ->
                    val existing = existingProducts.firstOrNull { p ->
                        (row.barcode.isNotBlank() && p.barcode.equals(row.barcode, ignoreCase = true)) ||
                            (row.sku.isNotBlank() && p.sku.equals(row.sku, ignoreCase = true)) ||
                            (row.skcCode.isNotBlank() && p.skcCode.equals(row.skcCode, ignoreCase = true))
                    }
                    val safeName = row.name.trim().ifBlank { "Imported Item" }.take(120)
                    val safeCat = row.category.trim().ifBlank { "General" }.take(50)
                    val safeSku = row.sku.trim().ifBlank { "SKU-${System.currentTimeMillis() % 100000}" }.take(40)
                    val safeBarcode = row.barcode.trim().ifBlank { "890${System.currentTimeMillis() % 1000000000L}" }.take(40)
                    val safeSkc = row.skcCode.trim().ifBlank {
                        RetailDomainLogic.generateSkcCode(safeCat, safeBarcode, safeSku)
                    }.take(60)
                    val safeUnit = row.unit.trim().ifBlank { "pcs" }.take(20)
                    if (existing != null) {
                        batch.update(
                            productsCol.document(existing.id),
                            mapOf(
                                "name" to safeName,
                                "sku" to safeSku,
                                "barcode" to safeBarcode,
                                "skcCode" to safeSkc,
                                "category" to safeCat,
                                "unit" to safeUnit,
                                "costPrice" to max(0.0, row.costPrice),
                                "sellingPrice" to max(0.0, row.sellingPrice),
                                "gstPercent" to row.gstPercent.coerceIn(0.0, 40.0),
                                "stockQty" to max(0.0, row.stockQty),
                                "reorderLevel" to max(0.0, row.reorderLevel),
                                "binLocation" to row.binLocation.trim().take(40),
                                "batchNumber" to row.batchNumber.trim().take(40),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val ref = productsCol.document()
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "businessId" to bizId,
                                "branchId" to branchId.ifBlank { "default" }.take(128),
                                "name" to safeName,
                                "sku" to safeSku,
                                "barcode" to safeBarcode,
                                "skcCode" to safeSkc,
                                "category" to safeCat,
                                "unit" to safeUnit,
                                "variantLabel" to "",
                                "costPrice" to max(0.0, row.costPrice),
                                "sellingPrice" to max(0.0, row.sellingPrice),
                                "gstPercent" to row.gstPercent.coerceIn(0.0, 40.0),
                                "stockQty" to max(0.0, row.stockQty),
                                "reorderLevel" to max(0.0, row.reorderLevel),
                                "damagedQty" to 0.0,
                                "binLocation" to row.binLocation.trim().take(40),
                                "batchNumber" to row.batchNumber.trim().take(40),
                                "expiryEpochMs" to 0L,
                                "active" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    processed++
                }
                batch.commit().await()
            }
            bizDoc(uid, bizId).collection("auditLogs").document().set(
                auditPayload(
                    uid, bizId, role,
                    action = "EXCEL_SKC_IMPORT",
                    module = "INVENTORY",
                    details = "Imported/updated $processed SKC products from Excel/CSV storage",
                    severity = AuditSeverity.INFO
                )
            ).await()
            Result.success(processed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, productsCol.path)
            Result.failure(e)
        }
    }

    suspend fun syncMissingSkcCodes(
        bizId: String,
        products: List<Product>,
        role: StaffRole
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val missing = products.filter { it.skcCode.isBlank() }
        if (missing.isEmpty()) return Result.success(0)
        val productsCol = bizDoc(uid, bizId).collection("products")
        return try {
            missing.chunked(120).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { p ->
                    val skc = RetailDomainLogic.generateSkcCode(p.category, p.barcode, p.sku)
                    batch.update(
                        productsCol.document(p.id),
                        mapOf(
                            "skcCode" to skc,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            bizDoc(uid, bizId).collection("auditLogs").document().set(
                auditPayload(
                    uid, bizId, role,
                    action = "SKC_CATALOG_SYNC",
                    module = "INVENTORY",
                    details = "Generated SKC codes for ${missing.size} products",
                    severity = AuditSeverity.INFO
                )
            ).await()
            Result.success(missing.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, productsCol.path)
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(
        bizId: String,
        role: StaffRole,
        action: String,
        module: String,
        details: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            bizDoc(uid, bizId).collection("auditLogs").document().set(
                auditPayload(uid, bizId, role, action, module, details, AuditSeverity.INFO)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adjustOrTransferStock(
        bizId: String,
        product: Product,
        movementType: MovementType,
        deltaQty: Double,
        targetBranchId: String,
        note: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val prodRef = bizDoc(uid, bizId).collection("products").document(product.id)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                val currentStock = (snap.getDouble("stockQty") ?: product.stockQty)
                val currentDamaged = (snap.getDouble("damagedQty") ?: product.damagedQty)
                val newStock = when (movementType) {
                    MovementType.AUDIT_ADJUST -> max(0.0, currentStock + deltaQty)
                    MovementType.DAMAGED, MovementType.EXPIRED -> {
                        require(currentStock >= kotlin.math.abs(deltaQty)) { "Insufficient stock to mark damaged/expired." }
                        currentStock - kotlin.math.abs(deltaQty)
                    }
                    MovementType.TRANSFER -> {
                        require(targetBranchId.isNotBlank()) { "Destination branch required." }
                        currentStock
                    }
                    else -> max(0.0, currentStock + deltaQty)
                }
                val newDamaged = if (movementType == MovementType.DAMAGED || movementType == MovementType.EXPIRED) {
                    currentDamaged + kotlin.math.abs(deltaQty)
                } else currentDamaged

                val updates = mutableMapOf<String, Any>(
                    "stockQty" to newStock,
                    "damagedQty" to newDamaged,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (movementType == MovementType.TRANSFER && targetBranchId.isNotBlank()) {
                    updates["branchId"] = targetBranchId.take(128)
                }
                tx.update(prodRef, updates)

                val movRef = bizDoc(uid, bizId).collection("stockMovements").document()
                tx.set(
                    movRef,
                    stockMovementPayload(
                        uid = uid,
                        bizId = bizId,
                        productId = product.id,
                        productName = product.name,
                        fromBranchId = product.branchId,
                        toBranchId = if (movementType == MovementType.TRANSFER) targetBranchId else "",
                        movementType = movementType,
                        deltaQty = if (movementType == MovementType.DAMAGED || movementType == MovementType.EXPIRED) -kotlin.math.abs(deltaQty) else deltaQty,
                        balanceAfter = newStock,
                        referenceId = product.sku,
                        note = note.ifBlank { movementType.label }
                    )
                )
                tx.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditPayload(
                        uid, bizId, role,
                        action = "STOCK_${movementType.name}",
                        module = "INVENTORY",
                        details = "${product.name}: delta $deltaQty -> bal $newStock",
                        severity = if (movementType == MovementType.DAMAGED || movementType == MovementType.EXPIRED) AuditSeverity.WARNING else AuditSeverity.INFO
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prodRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitPosBill(
        bizId: String,
        branchId: String,
        counterName: String,
        cashierName: String = "",
        heldInvoiceId: String?,
        cart: List<CartEntry>,
        customer: Customer?,
        paymentMethod: PaymentMethod,
        cashAmount: Double,
        upiAmount: Double,
        cardAmount: Double,
        walletAmount: Double = 0.0,
        discountAmount: Double,
        couponCode: String,
        redeemPoints: Long,
        loyaltyRupeesPerPoint: Double = 100.0,
        loyaltyPointValue: Double = 1.0,
        roundOffEnabled: Boolean = true,
        templateStyle: InvoiceTemplate = InvoiceTemplate.PREMIUM_GREEN_ORANGE,
        holdBill: Boolean,
        docKind: DocKind = DocKind.INVOICE,
        depositPaid: Double = 0.0,
        idempotencyKey: String = "",
        approvalThreshold: Double = 2000.0,
        notes: String,
        role: StaffRole
    ): Result<BillCompletionResult> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (cart.isEmpty()) return Result.failure(IllegalArgumentException("Cart is empty."))

        val breakdown = RetailDomainLogic.calculateBillBreakdown(
            cart = cart,
            overallDiscount = discountAmount,
            redeemPoints = redeemPoints,
            loyaltyPointValue = loyaltyPointValue,
            roundOffEnabled = roundOffEnabled
        )
        val subtotal = breakdown.subtotal
        val gstAmount = breakdown.gstTotal
        val effectiveDiscount = breakdown.totalDiscount
        val totalAmount = breakdown.grandTotal

        val isQuotation = docKind == DocKind.QUOTATION
        val isDeposit = docKind == DocKind.DEPOSIT
        val payableNow = if (isDeposit) depositPaid.coerceIn(0.0, totalAmount) else totalAmount
        val balanceAmount = max(0.0, totalAmount - payableNow)

        val (cashPaid, upiPaid, cardPaid, walletPaid) = when (paymentMethod) {
            PaymentMethod.CASH -> listOf(payableNow, 0.0, 0.0, 0.0)
            PaymentMethod.UPI -> listOf(0.0, payableNow, 0.0, 0.0)
            PaymentMethod.CARD -> listOf(0.0, 0.0, payableNow, 0.0)
            PaymentMethod.WALLET, PaymentMethod.GIFT_CARD -> listOf(0.0, 0.0, 0.0, payableNow)
            PaymentMethod.SPLIT -> listOf(
                max(0.0, cashAmount),
                max(0.0, upiAmount),
                max(0.0, cardAmount),
                max(0.0, walletAmount)
            )
        }
        if (!holdBill && !isQuotation && paymentMethod == PaymentMethod.SPLIT &&
            (cashPaid + upiPaid + cardPaid + walletPaid + 0.01) < payableNow
        ) {
            return Result.failure(IllegalArgumentException("Split payments must cover payable amount."))
        }
        if (!holdBill && !isQuotation && walletPaid > 0.0 && customer == null) {
            return Result.failure(IllegalArgumentException("Select a customer to pay with Wallet or Gift Card."))
        }
        if (!holdBill && !isQuotation && redeemPoints > 0L && (customer == null || customer.loyaltyPoints < redeemPoints)) {
            return Result.failure(IllegalArgumentException("Insufficient customer loyalty points to redeem $redeemPoints pts."))
        }

        val targetStatus = when {
            holdBill -> InvoiceStatus.HELD
            isQuotation -> InvoiceStatus.QUOTATION
            isDeposit -> InvoiceStatus.DEPOSIT
            else -> InvoiceStatus.PAID
        }
        val approvalStatus = if (effectiveDiscount > approvalThreshold && !holdBill) "PENDING_APPROVAL" else "APPROVED"
        val cleanIdemKey = idempotencyKey.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val resolvedCashier = cashierName.ifBlank {
            auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: role.label
        }.take(80)

        val invoiceCol = bizDoc(uid, bizId).collection("invoices")
        val invRef = if (heldInvoiceId.isNullOrBlank()) invoiceCol.document() else invoiceCol.document(heldInvoiceId)
        val invoiceNumber = when (docKind) {
            DocKind.QUOTATION -> "QT-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
            DocKind.DEPOSIT -> "DEP-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
            else -> "RG-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
        }
        val lineItemMaps = cart.take(50).map { entry ->
            InvoiceLineItem(
                productId = entry.product.id,
                name = entry.product.name.take(80),
                sku = entry.product.sku.take(40),
                category = entry.product.category.take(40),
                qty = entry.quantity,
                unitPrice = entry.product.sellingPrice,
                discountAmount = entry.clampedItemDiscount,
                gstPercent = entry.product.gstPercent,
                lineTotal = entry.lineTotal
            ).toMap()
        }
        val itemSummary = cart.joinToString(", ") {
            val qLabel = if (it.quantity % 1.0 == 0.0) "${it.quantity.toInt()}x" else "${String.format(java.util.Locale.US, "%.2f", it.quantity)}${it.product.unit}"
            "$qLabel ${it.product.name}"
        }.take(1000)

        val earnedPoints = if (targetStatus == InvoiceStatus.PAID && customer != null) {
            RetailDomainLogic.calculateEarnedLoyaltyPoints(
                netTotal = totalAmount,
                rupeesPerPoint = loyaltyRupeesPerPoint,
                hasCustomer = true
            )
        } else 0L

        val deductStock = targetStatus == InvoiceStatus.PAID
        val reserveOnly = targetStatus == InvoiceStatus.DEPOSIT
        var prevPointsSnapshot = customer?.loyaltyPoints ?: 0L
        var newPointsSnapshot = customer?.loyaltyPoints ?: 0L
        val nowMs = System.currentTimeMillis()

        return try {
            db.runTransaction { tx ->
                // Read phase first
                val lockRef = if (cleanIdemKey.isNotEmpty() && !holdBill) {
                    bizDoc(uid, bizId).collection("idempotencyLocks").document(cleanIdemKey)
                } else null
                val lockSnap = lockRef?.let { tx.get(it) }
                if (lockSnap != null && lockSnap.exists()) {
                    throw IllegalStateException("Duplicate invoice/payment prevented (key: $cleanIdemKey).")
                }

                val productSnaps = if (deductStock || reserveOnly) {
                    cart.map { entry ->
                        val ref = bizDoc(uid, bizId).collection("products").document(entry.product.id)
                        entry to tx.get(ref)
                    }
                } else emptyList()

                val customerSnap = if ((deductStock || reserveOnly) && customer != null) {
                    tx.get(bizDoc(uid, bizId).collection("customers").document(customer.id))
                } else null

                if (customer != null && customerSnap != null && customerSnap.exists()) {
                    val curPts = customerSnap.getLong("loyaltyPoints") ?: customer.loyaltyPoints
                    if (redeemPoints > curPts) {
                        throw IllegalStateException("Customer only has $curPts loyalty points.")
                    }
                    prevPointsSnapshot = curPts
                    newPointsSnapshot = max(0L, curPts - redeemPoints + earnedPoints)
                }

                val membershipLabel = customer?.let {
                    if (it.membershipEnum() != MembershipPlan.NONE) it.membershipEnum().label else "${it.tierEnum().label} Member"
                } ?: "Walk-in"

                val invoicePayload = mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "branchId" to branchId.take(128),
                    "counterName" to counterName.ifBlank { "Counter 1" }.take(40),
                    "cashierName" to resolvedCashier,
                    "invoiceNumber" to invoiceNumber,
                    "customerId" to (customer?.id ?: "").take(128),
                    "customerName" to (customer?.name ?: "Walk-in Customer").take(80),
                    "customerPhone" to (customer?.phone ?: "").take(25),
                    "customerMembership" to membershipLabel.take(40),
                    "status" to targetStatus.name,
                    "paymentMethod" to paymentMethod.name,
                    "cashAmount" to cashPaid,
                    "upiAmount" to upiPaid,
                    "cardAmount" to cardPaid,
                    "walletAmount" to walletPaid,
                    "depositPaid" to payableNow,
                    "docKind" to docKind.name,
                    "idempotencyKey" to cleanIdemKey,
                    "fulfillmentStatus" to FulfillmentStatus.NA.name,
                    "offlineQueued" to false,
                    "approvalStatus" to approvalStatus,
                    "subtotal" to subtotal,
                    "itemDiscountTotal" to breakdown.itemDiscountTotal,
                    "overallDiscountAmount" to (breakdown.overallDiscount + breakdown.loyaltyDiscount),
                    "discountAmount" to effectiveDiscount,
                    "gstAmount" to gstAmount,
                    "roundOffAmount" to breakdown.roundOffAmount,
                    "totalAmount" to totalAmount,
                    "amountPaid" to (if (holdBill || isQuotation) 0.0 else payableNow),
                    "balanceAmount" to (if (holdBill || isQuotation) totalAmount else balanceAmount),
                    "couponCode" to couponCode.trim().take(30),
                    "loyaltyPointsEarned" to earnedPoints,
                    "loyaltyPointsRedeemed" to redeemPoints,
                    "loyaltyPrevPoints" to prevPointsSnapshot,
                    "loyaltyNewPoints" to newPointsSnapshot,
                    "templateStyle" to templateStyle.name,
                    "notes" to notes.trim().take(250),
                    "itemSummary" to itemSummary,
                    "items" to lineItemMaps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                if (heldInvoiceId.isNullOrBlank()) {
                    tx.set(invRef, invoicePayload + ("createdAt" to FieldValue.serverTimestamp()))
                } else {
                    tx.update(invRef, invoicePayload - "userId" - "businessId" - "branchId" - "counterName" - "invoiceNumber" - "idempotencyKey" - "offlineQueued")
                }

                if (lockRef != null) {
                    tx.set(
                        lockRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to bizId,
                            "invoiceId" to invRef.id,
                            "amount" to payableNow,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (deductStock) {
                    for ((entry, snap) in productSnaps) {
                        val currentStock = snap.getDouble("stockQty") ?: entry.product.stockQty
                        if (currentStock < entry.quantity) {
                            throw IllegalStateException("Insufficient stock for ${entry.product.name} (available: $currentStock)")
                        }
                        val newBal = currentStock - entry.quantity
                        tx.update(
                            snap.reference,
                            mapOf("stockQty" to newBal, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        tx.set(
                            bizDoc(uid, bizId).collection("stockMovements").document(),
                            stockMovementPayload(
                                uid = uid,
                                bizId = bizId,
                                productId = entry.product.id,
                                productName = entry.product.name,
                                fromBranchId = branchId,
                                toBranchId = "",
                                movementType = MovementType.SALE,
                                deltaQty = -entry.quantity,
                                balanceAfter = newBal,
                                referenceId = invoiceNumber,
                                note = "POS $counterName ($resolvedCashier)"
                            )
                        )
                    }
                } else if (reserveOnly) {
                    for ((entry, snap) in productSnaps) {
                        val curReserved = snap.getDouble("reservedQty") ?: entry.product.reservedQty
                        val curStock = snap.getDouble("stockQty") ?: entry.product.stockQty
                        if (curStock - curReserved < entry.quantity) {
                            throw IllegalStateException("Insufficient unreserved stock for ${entry.product.name}")
                        }
                        tx.update(
                            snap.reference,
                            mapOf(
                                "reservedQty" to (curReserved + entry.quantity),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                if (deductStock || reserveOnly) {
                    if (cashPaid > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, branchId, AccountType.CASH, EntryType.CREDIT, "POS Sales", cashPaid, invoiceNumber, "Cash $docKind at $counterName")
                        )
                    }
                    if (upiPaid > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, branchId, AccountType.UPI_CLEARING, EntryType.CREDIT, "POS Sales", upiPaid, invoiceNumber, "UPI $docKind at $counterName")
                        )
                    }
                    if (cardPaid > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, branchId, AccountType.BANK, EntryType.CREDIT, "POS Sales", cardPaid, invoiceNumber, "Card $docKind at $counterName")
                        )
                    }
                    if (isDeposit && totalAmount > payableNow) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, branchId, AccountType.RECEIVABLE, EntryType.CREDIT, "Deposit Balance Due", totalAmount - payableNow, invoiceNumber, "Balance receivable on $invoiceNumber")
                        )
                    }
                    if (deductStock && gstAmount > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, branchId, AccountType.TAX_GST, EntryType.CREDIT, "GST Output", gstAmount, invoiceNumber, "GST collected on $invoiceNumber")
                        )
                    }

                    if (customer != null && customerSnap != null && customerSnap.exists()) {
                        val prevSpent = customerSnap.getDouble("totalSpent") ?: customer.totalSpent
                        val prevPurchases = customerSnap.getLong("purchaseCount") ?: customer.purchaseCount
                        var prevWallet = customerSnap.getDouble("walletBalance") ?: customer.walletBalance
                        var prevGift = customerSnap.getDouble("giftCardBalance") ?: customer.giftCardBalance

                        if (walletPaid > 0.0) {
                            if (paymentMethod == PaymentMethod.GIFT_CARD) {
                                if (prevGift + 0.01 < walletPaid) throw IllegalStateException("Insufficient gift card balance.")
                                prevGift = max(0.0, prevGift - walletPaid)
                            } else {
                                if (prevWallet + 0.01 < walletPaid) throw IllegalStateException("Insufficient customer wallet balance.")
                                prevWallet = max(0.0, prevWallet - walletPaid)
                            }
                        }
                        val updatedSpent = prevSpent + payableNow
                        val newTier = LoyaltyTier.entries.lastOrNull { updatedSpent >= it.minSpend } ?: LoyaltyTier.BRONZE
                        val newSeg = if (updatedSpent >= 20000.0) CustomerSegment.VIP.name else CustomerSegment.REGULAR.name
                        tx.update(
                            customerSnap.reference,
                            mapOf(
                                "loyaltyPoints" to newPointsSnapshot,
                                "totalSpent" to updatedSpent,
                                "tier" to newTier.name,
                                "segment" to newSeg,
                                "walletBalance" to prevWallet,
                                "giftCardBalance" to prevGift,
                                "purchaseCount" to (prevPurchases + 1L),
                                "lastPurchaseEpochMs" to nowMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (redeemPoints > 0L) {
                            tx.set(
                                bizDoc(uid, bizId).collection("loyaltyTransactions").document(),
                                mapOf(
                                    "userId" to uid,
                                    "businessId" to bizId,
                                    "customerId" to customer.id,
                                    "customerName" to customer.name.take(100),
                                    "invoiceId" to invRef.id,
                                    "invoiceNumber" to invoiceNumber,
                                    "txType" to LoyaltyTxType.REDEEM.name,
                                    "pointsDelta" to -redeemPoints,
                                    "balanceAfter" to max(0L, prevPointsSnapshot - redeemPoints),
                                    "note" to "Redeemed on $invoiceNumber",
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        if (earnedPoints > 0L) {
                            tx.set(
                                bizDoc(uid, bizId).collection("loyaltyTransactions").document(),
                                mapOf(
                                    "userId" to uid,
                                    "businessId" to bizId,
                                    "customerId" to customer.id,
                                    "customerName" to customer.name.take(100),
                                    "invoiceId" to invRef.id,
                                    "invoiceNumber" to invoiceNumber,
                                    "txType" to LoyaltyTxType.EARN.name,
                                    "pointsDelta" to earnedPoints,
                                    "balanceAfter" to newPointsSnapshot,
                                    "note" to "Earned on $invoiceNumber (₹$totalAmount)",
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }

                    tx.set(
                        bizDoc(uid, bizId).collection("auditLogs").document(),
                        auditPayload(
                            uid, bizId, role,
                            action = "POS_${docKind.name}",
                            module = "POS",
                            details = "$invoiceNumber • $counterName • ${payableNow.roundToLong()} (${paymentMethod.name}) [$approvalStatus]",
                            severity = if (approvalStatus != "APPROVED" || totalAmount >= 25000.0) AuditSeverity.ALERT else AuditSeverity.INFO
                        )
                    )
                }
            }.await()
            Result.success(
                BillCompletionResult(
                    invoiceId = invRef.id,
                    invoiceNumber = invoiceNumber,
                    totalAmount = payableNow,
                    paymentMethod = paymentMethod,
                    customerId = customer?.id.orEmpty(),
                    customerName = customer?.name ?: "Walk-in Customer",
                    customerPhone = customer?.phone.orEmpty(),
                    whatsappOptIn = customer?.whatsappOptIn ?: true,
                    smsOptIn = customer?.smsOptIn ?: true,
                    pointsEarned = earnedPoints,
                    pointsRedeemed = redeemPoints,
                    previousPoints = prevPointsSnapshot,
                    newTotalPoints = newPointsSnapshot,
                    docKind = docKind,
                    isHeld = holdBill
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invRef.path)
            Result.failure(e)
        }
    }

    suspend fun processSalesReturn(
        bizId: String,
        invoice: Invoice,
        reason: String,
        role: StaffRole,
        markAsCancelled: Boolean = false
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (invoice.statusEnum() == InvoiceStatus.RETURNED || invoice.statusEnum() == InvoiceStatus.CANCELLED) {
            return Result.failure(IllegalStateException("Invoice is already ${invoice.statusEnum().label.lowercase()}."))
        }
        val targetStatus = if (markAsCancelled) InvoiceStatus.CANCELLED else InvoiceStatus.RETURNED
        val invRef = bizDoc(uid, bizId).collection("invoices").document(invoice.id)
        return try {
            db.runTransaction { tx ->
                val freshInv = tx.get(invRef)
                val curStatus = freshInv.getString("status") ?: invoice.status
                if (curStatus == InvoiceStatus.RETURNED.name || curStatus == InvoiceStatus.CANCELLED.name) {
                    throw IllegalStateException("Invoice already returned/cancelled.")
                }

                val items = invoice.parsedItems()
                val prodSnaps = items.mapNotNull { item ->
                    if (item.productId.isBlank()) null
                    else item to tx.get(bizDoc(uid, bizId).collection("products").document(item.productId))
                }
                val custSnap = if (invoice.customerId.isNotBlank()) {
                    tx.get(bizDoc(uid, bizId).collection("customers").document(invoice.customerId))
                } else null

                tx.update(
                    invRef,
                    mapOf(
                        "status" to targetStatus.name,
                        "notes" to reason.trim().ifBlank {
                            if (markAsCancelled) "Bill cancelled & loyalty reversed" else "Full sales return & refund"
                        }.take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                for ((item, snap) in prodSnaps) {
                    if (snap.exists()) {
                        val cur = snap.getDouble("stockQty") ?: 0.0
                        val newBal = cur + item.qty
                        tx.update(
                            snap.reference,
                            mapOf("stockQty" to newBal, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        tx.set(
                            bizDoc(uid, bizId).collection("stockMovements").document(),
                            stockMovementPayload(
                                uid, bizId, item.productId, item.name,
                                fromBranchId = "", toBranchId = invoice.branchId,
                                movementType = MovementType.RETURN,
                                deltaQty = item.qty,
                                balanceAfter = newBal,
                                referenceId = invoice.invoiceNumber,
                                note = reason.ifBlank { targetStatus.label }
                            )
                        )
                    }
                }
                if (custSnap != null && custSnap.exists()) {
                    val curPts = custSnap.getLong("loyaltyPoints") ?: 0L
                    val curSpent = custSnap.getDouble("totalSpent") ?: 0.0
                    val curPurchases = custSnap.getLong("purchaseCount") ?: 0L
                    val netPtsDelta = invoice.loyaltyPointsRedeemed - invoice.loyaltyPointsEarned
                    val reversedPts = max(0L, curPts + netPtsDelta)
                    val reversedSpent = max(0.0, curSpent - invoice.totalAmount)
                    val newTier = LoyaltyTier.entries.lastOrNull { reversedSpent >= it.minSpend } ?: LoyaltyTier.BRONZE
                    tx.update(
                        custSnap.reference,
                        mapOf(
                            "loyaltyPoints" to reversedPts,
                            "totalSpent" to reversedSpent,
                            "purchaseCount" to max(0L, curPurchases - 1L),
                            "tier" to newTier.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (invoice.loyaltyPointsEarned > 0L || invoice.loyaltyPointsRedeemed > 0L) {
                        tx.set(
                            bizDoc(uid, bizId).collection("loyaltyTransactions").document(),
                            mapOf(
                                "userId" to uid,
                                "businessId" to bizId,
                                "customerId" to invoice.customerId,
                                "customerName" to invoice.customerName.take(100),
                                "invoiceId" to invoice.id,
                                "invoiceNumber" to invoice.invoiceNumber,
                                "txType" to LoyaltyTxType.REVERSAL.name,
                                "pointsDelta" to netPtsDelta,
                                "balanceAfter" to reversedPts,
                                "note" to "Reversed on ${targetStatus.label} (${invoice.invoiceNumber})",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                val refundDesc = "${targetStatus.label} for ${invoice.invoiceNumber}: ${reason.take(80)}"
                val hasSplitAmounts = invoice.cashAmount > 0.0 || invoice.upiAmount > 0.0 || invoice.cardAmount > 0.0
                if (hasSplitAmounts) {
                    if (invoice.cashAmount > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, invoice.branchId, AccountType.CASH, EntryType.DEBIT, "Sales Refund", invoice.cashAmount, invoice.invoiceNumber, refundDesc)
                        )
                    }
                    if (invoice.upiAmount > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, invoice.branchId, AccountType.UPI_CLEARING, EntryType.DEBIT, "Sales Refund", invoice.upiAmount, invoice.invoiceNumber, refundDesc)
                        )
                    }
                    if (invoice.cardAmount > 0.0) {
                        tx.set(
                            bizDoc(uid, bizId).collection("ledgerEntries").document(),
                            ledgerPayload(uid, bizId, invoice.branchId, AccountType.BANK, EntryType.DEBIT, "Sales Refund", invoice.cardAmount, invoice.invoiceNumber, refundDesc)
                        )
                    }
                } else {
                    val refundAccount = when (invoice.paymentEnum()) {
                        PaymentMethod.UPI -> AccountType.UPI_CLEARING
                        PaymentMethod.CARD -> AccountType.BANK
                        else -> AccountType.CASH
                    }
                    tx.set(
                        bizDoc(uid, bizId).collection("ledgerEntries").document(),
                        ledgerPayload(uid, bizId, invoice.branchId, refundAccount, EntryType.DEBIT, "Sales Refund", invoice.totalAmount, invoice.invoiceNumber, refundDesc)
                    )
                }
                tx.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditPayload(
                        uid, bizId, role,
                        action = if (markAsCancelled) "INVOICE_CANCELLED" else "SALES_RETURN",
                        module = "POS",
                        details = "${targetStatus.label} ${invoice.invoiceNumber} (${invoice.totalAmount})",
                        severity = AuditSeverity.WARNING
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteHeldInvoice(bizId: String, invoiceId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("invoices").document(invoiceId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createSupplier(
        bizId: String,
        name: String,
        phone: String,
        email: String,
        gstin: String,
        category: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(100)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Supplier name must be at least 2 characters."))
        val ref = bizDoc(uid, bizId).collection("suppliers").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "name" to cleanName,
                    "phone" to phone.trim().take(25),
                    "email" to email.trim().take(100),
                    "gstin" to gstin.trim().take(20),
                    "category" to category.trim().take(60),
                    "balancePayable" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "SUPPLIER_ADDED", "PROCUREMENT", "Added supplier $cleanName", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createPurchaseOrder(
        bizId: String,
        branchId: String,
        supplier: Supplier,
        product: Product,
        qty: Double,
        unitCost: Double,
        notes: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (qty <= 0.0) return Result.failure(IllegalArgumentException("Order quantity must be positive."))
        val poRef = bizDoc(uid, bizId).collection("purchaseOrders").document()
        val poNum = "PO-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
        val total = qty * max(0.0, unitCost)
        val itemMap = InvoiceLineItem(
            productId = product.id,
            name = product.name.take(80),
            sku = product.sku.take(40),
            qty = qty,
            unitPrice = max(0.0, unitCost),
            gstPercent = product.gstPercent,
            lineTotal = total
        ).toMap()

        return try {
            val batch = db.batch()
            batch.set(
                poRef,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "branchId" to branchId.take(128),
                    "supplierId" to supplier.id.take(128),
                    "supplierName" to supplier.name.take(100),
                    "poNumber" to poNum,
                    "status" to PoStatus.ORDERED.name,
                    "totalAmount" to total,
                    "items" to listOf(itemMap),
                    "notes" to notes.trim().take(250),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "PO_CREATED", "PROCUREMENT", "Created $poNum for ${supplier.name}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, poRef.path)
            Result.failure(e)
        }
    }

    suspend fun receiveGrn(bizId: String, po: PurchaseOrder, role: StaffRole): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (po.statusEnum() == PoStatus.RECEIVED_GRN || po.statusEnum() == PoStatus.CANCELLED) {
            return Result.failure(IllegalStateException("PO is already closed."))
        }
        val poRef = bizDoc(uid, bizId).collection("purchaseOrders").document(po.id)
        return try {
            db.runTransaction { tx ->
                val items = po.parsedItems()
                val prodSnaps = items.mapNotNull { item ->
                    if (item.productId.isBlank()) null
                    else item to tx.get(bizDoc(uid, bizId).collection("products").document(item.productId))
                }
                val supRef = bizDoc(uid, bizId).collection("suppliers").document(po.supplierId)
                val supSnap = tx.get(supRef)

                tx.update(
                    poRef,
                    mapOf(
                        "status" to PoStatus.RECEIVED_GRN.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                for ((item, snap) in prodSnaps) {
                    if (snap.exists()) {
                        val cur = snap.getDouble("stockQty") ?: 0.0
                        val newBal = cur + item.qty
                        tx.update(
                            snap.reference,
                            mapOf(
                                "stockQty" to newBal,
                                "costPrice" to item.unitPrice,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            bizDoc(uid, bizId).collection("stockMovements").document(),
                            stockMovementPayload(
                                uid, bizId, item.productId, item.name,
                                fromBranchId = "", toBranchId = po.branchId,
                                movementType = MovementType.PURCHASE_GRN,
                                deltaQty = item.qty,
                                balanceAfter = newBal,
                                referenceId = po.poNumber,
                                note = "GRN from ${po.supplierName}"
                            )
                        )
                    }
                }
                if (supSnap.exists()) {
                    val prevBal = supSnap.getDouble("balancePayable") ?: 0.0
                    tx.update(
                        supRef,
                        mapOf(
                            "balancePayable" to (prevBal + po.totalAmount),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    bizDoc(uid, bizId).collection("ledgerEntries").document(),
                    ledgerPayload(
                        uid, bizId, po.branchId,
                        AccountType.PAYABLE, EntryType.DEBIT, "Purchase GRN",
                        po.totalAmount, po.poNumber,
                        "GRN received from ${po.supplierName}"
                    )
                )
                tx.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditPayload(uid, bizId, role, "GRN_RECEIVED", "PROCUREMENT", "Received ${po.poNumber} (${po.totalAmount})", AuditSeverity.INFO)
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, poRef.path)
            Result.failure(e)
        }
    }

    suspend fun createCustomer(
        bizId: String,
        name: String,
        phone: String,
        email: String,
        role: StaffRole
    ): Result<Customer> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(100)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Customer name is required."))
        val cleanPhone = phone.trim().take(25)
        val cleanEmail = email.trim().take(100)
        val ref = bizDoc(uid, bizId).collection("customers").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "loyaltyPoints" to 50L,
                    "totalSpent" to 0.0,
                    "tier" to LoyaltyTier.BRONZE.name,
                    "purchaseCount" to 0L,
                    "lastPurchaseEpochMs" to 0L,
                    "whatsappOptIn" to true,
                    "smsOptIn" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("loyaltyTransactions").document(),
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "customerId" to ref.id,
                    "customerName" to cleanName,
                    "invoiceId" to "",
                    "invoiceNumber" to "",
                    "txType" to LoyaltyTxType.BONUS.name,
                    "pointsDelta" to 50L,
                    "balanceAfter" to 50L,
                    "note" to "Welcome bonus on registration",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "CUSTOMER_ADDED", "CRM", "Added customer $cleanName", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(
                Customer(
                    id = ref.id,
                    userId = uid,
                    businessId = bizId,
                    name = cleanName,
                    phone = cleanPhone,
                    email = cleanEmail,
                    loyaltyPoints = 50L,
                    whatsappOptIn = true,
                    smsOptIn = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerConsent(
        bizId: String,
        customerId: String,
        whatsappOptIn: Boolean,
        smsOptIn: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("customers").document(customerId)
        return try {
            ref.update(
                mapOf(
                    "whatsappOptIn" to whatsappOptIn,
                    "smsOptIn" to smsOptIn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessMessagingAndLoyalty(
        bizId: String,
        invoiceTemplate: InvoiceTemplate,
        loyaltyRupeesPerPoint: Double,
        loyaltyPointValue: Double,
        invoiceRoundOffEnabled: Boolean,
        autoSendBillMessage: Boolean,
        autoSendSmsMessage: Boolean,
        whatsappApiRelayUrl: String,
        smsGatewayRelayUrl: String,
        smsSenderId: String,
        whatsappTemplateText: String,
        smsTemplateText: String,
        upiId: String,
        upiPayeeName: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId),
                mapOf(
                    "invoiceTemplate" to invoiceTemplate.name,
                    "loyaltyRupeesPerPoint" to loyaltyRupeesPerPoint.coerceAtLeast(1.0),
                    "loyaltyPointValue" to loyaltyPointValue.coerceAtLeast(0.1),
                    "invoiceRoundOffEnabled" to invoiceRoundOffEnabled,
                    "autoSendBillMessage" to autoSendBillMessage,
                    "autoSendSmsMessage" to autoSendSmsMessage,
                    "whatsappApiRelayUrl" to whatsappApiRelayUrl.trim().take(200),
                    "smsGatewayRelayUrl" to smsGatewayRelayUrl.trim().take(200),
                    "smsSenderId" to smsSenderId.trim().uppercase().take(20),
                    "whatsappTemplateText" to whatsappTemplateText.trim().take(1000),
                    "smsTemplateText" to smsTemplateText.trim().take(500),
                    "upiId" to upiId.trim().ifBlank { DEFAULT_UPI_ID }.take(120),
                    "upiPayeeName" to upiPayeeName.trim().ifBlank { DEFAULT_UPI_PAYEE }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid, bizId, role,
                    action = "RETAIL_GO_SETTINGS_UPDATED",
                    module = "SETTINGS",
                    details = "Updated template=${invoiceTemplate.name}, ₹$loyaltyRupeesPerPoint/pt, autoWa=$autoSendBillMessage, autoSms=$autoSendSmsMessage",
                    severity = AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bizDoc(uid, bizId).path)
            Result.failure(e)
        }
    }

    suspend fun createCustomerMessageLog(
        bizId: String,
        customerId: String,
        customerName: String,
        customerPhone: String,
        invoiceId: String,
        invoiceNumber: String,
        channel: MessageChannel,
        templateKind: MessageTemplateKind,
        status: MessageDeliveryStatus,
        messageBody: String,
        providerMessageId: String,
        errorMessage: String,
        consentVerified: Boolean
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("messageHistory").document()
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "customerId" to customerId.take(128),
                    "customerName" to customerName.take(100),
                    "customerPhone" to customerPhone.take(25),
                    "invoiceId" to invoiceId.take(128),
                    "invoiceNumber" to invoiceNumber.take(40),
                    "channel" to channel.name,
                    "templateKind" to templateKind.name,
                    "status" to status.name,
                    "messageBody" to messageBody.take(1200),
                    "providerMessageId" to providerMessageId.take(120),
                    "errorMessage" to errorMessage.take(300),
                    "retryCount" to 0L,
                    "consentVerified" to consentVerified,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageLogRetryResult(
        bizId: String,
        logId: String,
        status: MessageDeliveryStatus,
        providerMessageId: String,
        errorMessage: String,
        retryCount: Long
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("messageHistory").document(logId)
        return try {
            ref.update(
                mapOf(
                    "status" to status.name,
                    "providerMessageId" to providerMessageId.take(120),
                    "errorMessage" to errorMessage.take(300),
                    "retryCount" to retryCount.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addLedgerEntry(
        bizId: String,
        branchId: String,
        accountType: AccountType,
        entryType: EntryType,
        category: String,
        amount: Double,
        reference: String,
        description: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        val ref = bizDoc(uid, bizId).collection("ledgerEntries").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                ledgerPayload(
                    uid, bizId, branchId, accountType, entryType,
                    category.ifBlank { accountType.label }, amount, reference, description
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "LEDGER_POSTED", "ACCOUNTING", "${entryType.name} $amount in ${accountType.label}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createEmployee(
        bizId: String,
        branchId: String,
        name: String,
        staffRole: StaffRole,
        phone: String,
        monthlySalary: Double,
        actorRole: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(80)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Employee name must be at least 2 characters."))
        val ref = bizDoc(uid, bizId).collection("employees").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "branchId" to branchId.take(128),
                    "name" to cleanName,
                    "role" to staffRole.name,
                    "phone" to phone.trim().take(25),
                    "monthlySalary" to max(0.0, monthlySalary),
                    "active" to true,
                    "lastPaidMonth" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, actorRole, "EMPLOYEE_ADDED", "HR_PAYROLL", "Onboarded $cleanName as ${staffRole.label}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun runPayrollForEmployee(
        bizId: String,
        employee: Employee,
        monthLabel: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val empRef = bizDoc(uid, bizId).collection("employees").document(employee.id)
        return try {
            val batch = db.batch()
            batch.update(
                empRef,
                mapOf(
                    "lastPaidMonth" to monthLabel.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("ledgerEntries").document(),
                ledgerPayload(
                    uid, bizId, employee.branchId,
                    AccountType.PAYROLL, EntryType.DEBIT,
                    "Salary Payout", employee.monthlySalary,
                    "PAY-${monthLabel.take(10)}",
                    "Monthly salary for ${employee.name} ($monthLabel)"
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, actorRole, "PAYROLL_RUN", "HR_PAYROLL", "Paid ${employee.name} for $monthLabel", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, empRef.path)
            Result.failure(e)
        }
    }

    suspend fun generateBackupSnapshot(
        business: Business,
        branches: List<Branch>,
        products: List<Product>,
        invoices: List<Invoice>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        ledger: List<LedgerEntry>,
        role: StaffRole
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val backupJson = JSONObject().apply {
                put("backupVersion", "1.0")
                put("exportedAtEpochMs", System.currentTimeMillis())
                put("business", JSONObject().apply {
                    put("id", business.id)
                    put("name", business.name)
                    put("type", business.businessType)
                    put("gstin", business.gstin)
                    put("plan", business.planName)
                })
                put("counts", JSONObject().apply {
                    put("branches", branches.size)
                    put("products", products.size)
                    put("invoices", invoices.size)
                    put("customers", customers.size)
                    put("suppliers", suppliers.size)
                    put("ledgerEntries", ledger.size)
                })
                put("products", JSONArray(products.map {
                    JSONObject().apply {
                        put("sku", it.sku)
                        put("name", it.name)
                        put("stockQty", it.stockQty)
                        put("sellingPrice", it.sellingPrice)
                    }
                }))
            }.toString(2)

            bizDoc(uid, business.id).collection("auditLogs").document().set(
                auditPayload(
                    uid, business.id, role,
                    action = "BACKUP_EXPORTED",
                    module = "BACKUP",
                    details = "Exported snapshot (${products.size} SKUs, ${invoices.size} invoices)",
                    severity = AuditSeverity.INFO
                )
            ).await()
            Result.success(backupJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/businesses/${business.id}/auditLogs")
            Result.failure(e)
        }
    }

    private fun stockMovementPayload(
        uid: String,
        bizId: String,
        productId: String,
        productName: String,
        fromBranchId: String,
        toBranchId: String,
        movementType: MovementType,
        deltaQty: Double,
        balanceAfter: Double,
        referenceId: String,
        note: String
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "businessId" to bizId,
        "productId" to productId.take(128),
        "productName" to productName.take(120),
        "fromBranchId" to fromBranchId.take(128),
        "toBranchId" to toBranchId.take(128),
        "movementType" to movementType.name,
        "deltaQty" to deltaQty,
        "balanceAfter" to max(0.0, balanceAfter),
        "referenceId" to referenceId.take(128),
        "note" to note.take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun ledgerPayload(
        uid: String,
        bizId: String,
        branchId: String,
        accountType: AccountType,
        entryType: EntryType,
        category: String,
        amount: Double,
        reference: String,
        description: String
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "businessId" to bizId,
        "branchId" to branchId.take(128),
        "accountType" to accountType.name,
        "entryType" to entryType.name,
        "category" to category.take(60),
        "amount" to max(0.0, amount),
        "reference" to reference.take(80),
        "description" to description.take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun auditPayload(
        uid: String,
        bizId: String,
        role: StaffRole,
        action: String,
        module: String,
        details: String,
        severity: AuditSeverity
    ): Map<String, Any> = mapOf(
        "userId" to uid,
        "businessId" to bizId,
        "actorEmail" to actorEmail(),
        "actorRole" to role.name,
        "action" to action.take(80),
        "module" to module.take(40),
        "details" to details.take(300),
        "severity" to severity.name,
        "createdAt" to FieldValue.serverTimestamp()
    )

    suspend fun migrateBusinessSchemaIfNeeded(business: Business, role: StaffRole): Result<Unit> {
        if (business.schemaVersion >= 2L && business.enabledModules.isNotEmpty()) {
            return Result.success(Unit)
        }
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val defaultModules = (business.enabledModules + listOf("CORE", "ECOMMERCE", business.typeEnum().defaultModuleGroup))
            .distinct().take(30)
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, business.id),
                mapOf(
                    "schemaVersion" to 2L,
                    "enabledModules" to defaultModules,
                    "localeCode" to business.localeCode.ifBlank { "en" }.take(10),
                    "invoiceTemplate" to business.templateEnum().name.take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, business.id).collection("auditLogs").document(),
                auditPayload(uid, business.id, role, "SCHEMA_MIGRATION_V2", "SYSTEM", "Non-destructive migration to schema v2", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bizDoc(uid, business.id).path)
            Result.failure(e)
        }
    }

    suspend fun updateBusinessGovernance(
        bizId: String,
        localeCode: String,
        invoiceTemplate: InvoiceTemplate,
        approvalThreshold: Double,
        enabledModules: List<String>,
        customFieldLabels: String,
        franchiseParentId: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId),
                mapOf(
                    "localeCode" to localeCode.take(10),
                    "invoiceTemplate" to invoiceTemplate.name,
                    "approvalThreshold" to max(0.0, approvalThreshold),
                    "enabledModules" to enabledModules.distinct().take(30),
                    "customFieldLabels" to customFieldLabels.trim().take(300),
                    "franchiseParentId" to franchiseParentId.trim().take(128),
                    "schemaVersion" to 2L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "GOVERNANCE_UPDATED", "ADMIN", "Updated template=${invoiceTemplate.name}, threshold=$approvalThreshold", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bizDoc(uid, bizId).path)
            Result.failure(e)
        }
    }

    suspend fun reserveOrReconcileStock(
        bizId: String,
        product: Product,
        newReservedQty: Double?,
        physicalCountQty: Double?,
        binLocation: String?,
        note: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val prodRef = bizDoc(uid, bizId).collection("products").document(product.id)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                val curStock = snap.getDouble("stockQty") ?: product.stockQty
                val curReserved = snap.getDouble("reservedQty") ?: product.reservedQty
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (binLocation != null) {
                    updates["binLocation"] = binLocation.trim().take(40)
                }
                if (newReservedQty != null) {
                    val safeRes = newReservedQty.coerceIn(0.0, curStock)
                    updates["reservedQty"] = safeRes
                }
                if (physicalCountQty != null) {
                    val target = max(0.0, physicalCountQty)
                    val delta = target - curStock
                    updates["stockQty"] = target
                    tx.set(
                        bizDoc(uid, bizId).collection("stockMovements").document(),
                        stockMovementPayload(
                            uid, bizId, product.id, product.name,
                            fromBranchId = product.branchId, toBranchId = "",
                            movementType = MovementType.AUDIT_ADJUST,
                            deltaQty = delta, balanceAfter = target,
                            referenceId = "STOCKTAKE",
                            note = note.ifBlank { "Physical stocktake reconciliation (prev $curStock)" }
                        )
                    )
                }
                tx.update(prodRef, updates)
                tx.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditPayload(uid, bizId, role, "WAREHOUSE_RECONCILE", "WAREHOUSE", "${product.name}: $note", AuditSeverity.INFO)
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prodRef.path)
            Result.failure(e)
        }
    }

    suspend fun createPurchaseOrderAdvanced(
        bizId: String,
        branchId: String,
        supplier: Supplier,
        product: Product,
        qty: Double,
        unitCost: Double,
        orderKind: PoOrderKind,
        vendorQuoteAmount: Double,
        centralProcurement: Boolean,
        notes: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (qty <= 0.0) return Result.failure(IllegalArgumentException("Order quantity must be positive."))
        val poRef = bizDoc(uid, bizId).collection("purchaseOrders").document()
        val prefix = when (orderKind) {
            PoOrderKind.RFQ -> "RFQ"
            PoOrderKind.CENTRAL_PO -> "CPO"
            PoOrderKind.PO -> "PO"
        }
        val poNum = "$prefix-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
        val total = qty * max(0.0, unitCost)
        val itemMap = InvoiceLineItem(
            productId = product.id, name = product.name.take(80), sku = product.sku.take(40),
            qty = qty, unitPrice = max(0.0, unitCost), gstPercent = product.gstPercent, lineTotal = total
        ).toMap()
        return try {
            val batch = db.batch()
            batch.set(
                poRef,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "branchId" to branchId.take(128),
                    "supplierId" to supplier.id.take(128),
                    "supplierName" to supplier.name.take(100),
                    "poNumber" to poNum,
                    "status" to if (orderKind == PoOrderKind.RFQ) PoStatus.DRAFT.name else PoStatus.ORDERED.name,
                    "totalAmount" to total,
                    "items" to listOf(itemMap),
                    "notes" to notes.trim().take(250),
                    "orderKind" to orderKind.name,
                    "vendorQuoteAmount" to max(0.0, vendorQuoteAmount),
                    "vendorBillAmount" to 0.0,
                    "threeWayMatchStatus" to ThreeWayMatchStatus.PENDING.name,
                    "supplierRating" to supplier.rating,
                    "centralProcurement" to centralProcurement,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "${orderKind.name}_CREATED", "PROCUREMENT", "Issued $poNum to ${supplier.name}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, poRef.path)
            Result.failure(e)
        }
    }

    suspend fun performThreeWayMatch(
        bizId: String,
        po: PurchaseOrder,
        vendorBillAmount: Double,
        rating: Long,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val status = RetailDomainLogic.evaluateThreeWayMatch(
            poAmount = po.totalAmount,
            grnReceived = po.statusEnum() == PoStatus.RECEIVED_GRN,
            vendorBillAmount = vendorBillAmount
        )
        val safeRating = rating.coerceIn(1L, 5L)
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId).collection("purchaseOrders").document(po.id),
                mapOf(
                    "vendorBillAmount" to max(0.0, vendorBillAmount),
                    "threeWayMatchStatus" to status.name,
                    "supplierRating" to safeRating,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (po.supplierId.isNotBlank()) {
                batch.update(
                    bizDoc(uid, bizId).collection("suppliers").document(po.supplierId),
                    mapOf("rating" to safeRating, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(
                    uid, bizId, role, "THREE_WAY_MATCH", "PROCUREMENT",
                    "${po.poNumber}: PO ${po.totalAmount} vs Bill $vendorBillAmount -> ${status.label}",
                    if (status == ThreeWayMatchStatus.VARIANCE) AuditSeverity.WARNING else AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "purchaseOrders/${po.id}")
            Result.failure(e)
        }
    }

    suspend fun convertRfqToPo(bizId: String, po: PurchaseOrder, role: StaffRole): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId).collection("purchaseOrders").document(po.id),
                mapOf(
                    "status" to PoStatus.ORDERED.name,
                    "orderKind" to PoOrderKind.PO.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "RFQ_CONVERTED_TO_PO", "PROCUREMENT", "Approved ${po.poNumber}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "purchaseOrders/${po.id}")
            Result.failure(e)
        }
    }

    suspend fun updateCustomerCrmExtensions(
        bizId: String,
        customer: Customer,
        walletDelta: Double,
        giftCardDelta: Double,
        membershipPlan: MembershipPlan,
        segment: CustomerSegment,
        referredBy: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val refCode = customer.referralCode.ifBlank { "RF-${customer.name.take(3).uppercase()}${(customer.id.hashCode() and 0xFF)}" }
        val bonusPts = if (referredBy.isNotBlank() && customer.referredBy.isBlank()) 100L else 0L
        return try {
            val batch = db.batch()
            batch.update(
                bizDoc(uid, bizId).collection("customers").document(customer.id),
                mapOf(
                    "walletBalance" to max(0.0, customer.walletBalance + walletDelta),
                    "giftCardBalance" to max(0.0, customer.giftCardBalance + giftCardDelta),
                    "membershipPlan" to membershipPlan.name,
                    "segment" to segment.name,
                    "referralCode" to refCode.take(30),
                    "referredBy" to referredBy.trim().take(30),
                    "loyaltyPoints" to (customer.loyaltyPoints + bonusPts),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "CRM_WALLET_MEMBERSHIP", "CRM", "${customer.name}: wallet+$walletDelta, gift+$giftCardDelta, plan=${membershipPlan.label}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "customers/${customer.id}")
            Result.failure(e)
        }
    }

    suspend fun postDoubleEntryVoucher(
        bizId: String,
        branchId: String,
        debitAccount: AccountType,
        creditAccount: AccountType,
        category: String,
        amount: Double,
        reference: String,
        description: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be positive."))
        val col = bizDoc(uid, bizId).collection("ledgerEntries")
        return try {
            val batch = db.batch()
            batch.set(
                col.document(),
                mapOf(
                    "userId" to uid, "businessId" to bizId, "branchId" to branchId.take(128),
                    "accountType" to debitAccount.name, "entryType" to EntryType.DEBIT.name,
                    "category" to category.ifBlank { "Double-Entry" }.take(60),
                    "amount" to amount, "reference" to reference.take(80),
                    "description" to description.take(200),
                    "contraAccount" to creditAccount.name, "reconciled" to false,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                col.document(),
                mapOf(
                    "userId" to uid, "businessId" to bizId, "branchId" to branchId.take(128),
                    "accountType" to creditAccount.name, "entryType" to EntryType.CREDIT.name,
                    "category" to category.ifBlank { "Double-Entry" }.take(60),
                    "amount" to amount, "reference" to reference.take(80),
                    "description" to description.take(200),
                    "contraAccount" to debitAccount.name, "reconciled" to false,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditPayload(uid, bizId, role, "DOUBLE_ENTRY_POSTED", "ACCOUNTING", "Dr ${debitAccount.label} / Cr ${creditAccount.label} = $amount", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, col.path)
            Result.failure(e)
        }
    }

    private data class StarterSpec(
        val name: String,
        val sku: String,
        val barcode: String,
        val category: String,
        val unit: String,
        val variant: String,
        val cost: Double,
        val price: Double,
        val gst: Double,
        val stock: Double,
        val reorder: Double,
        val daysToExpiry: Int
    )

    private fun starterCatalogFor(type: BusinessType): List<StarterSpec> = when (type) {
        BusinessType.PHARMACY -> listOf(
            StarterSpec("Paracetamol 650mg Strip", "PH-PCM-650", "8901100112201", "Analgesics", "strip", "15 Tabs", 22.0, 34.0, 12.0, 84.0, 20.0, 14),
            StarterSpec("Azithromycin 500mg Pack", "PH-AZM-500", "8901100112202", "Antibiotics", "box", "5 Tabs", 68.0, 118.0, 12.0, 12.0, 15.0, 45),
            StarterSpec("Vitamin D3 Oral Drops", "PH-VD3-030", "8901100112203", "Supplements", "bottle", "30 ml", 95.0, 145.0, 12.0, 40.0, 10.0, 180),
            StarterSpec("Digital Infrared Thermometer", "PH-THM-001", "8901100112204", "Devices", "pcs", "1 Unit", 690.0, 1199.0, 18.0, 18.0, 5.0, 0)
        )
        BusinessType.TEXTILE -> listOf(
            StarterSpec("Linen Mandarin Collar Shirt", "TX-SHRT-L", "8902200113301", "Menswear", "pcs", "Size L / Olive", 540.0, 1299.0, 12.0, 32.0, 10.0, 0),
            StarterSpec("Selvedge Slim Denim", "TX-DNM-32", "8902200113302", "Denim", "pcs", "32 Waist", 780.0, 1899.0, 12.0, 8.0, 12.0, 0),
            StarterSpec("Handloom Cotton Kurta", "TX-KRT-M", "8902200113303", "Ethnic", "pcs", "Size M / Ivory", 420.0, 999.0, 5.0, 45.0, 10.0, 0),
            StarterSpec("Merino Wool Shawl", "TX-SHWL-01", "8902200113304", "Winterwear", "pcs", "Free Size", 1100.0, 2499.0, 12.0, 14.0, 6.0, 0)
        )
        BusinessType.ELECTRONICS -> listOf(
            StarterSpec("USB-C 65W GaN Fast Charger", "EL-GAN-65", "8903300114401", "Accessories", "pcs", "Dual Port", 850.0, 1699.0, 18.0, 26.0, 8.0, 0),
            StarterSpec("Mechanical Wireless Keyboard", "EL-KBD-75", "8903300114402", "Peripherals", "pcs", "Tactile Switch", 2400.0, 3999.0, 18.0, 5.0, 6.0, 0),
            StarterSpec("NVMe Gen4 SSD 1TB", "EL-SSD-1T", "8903300114403", "Storage", "pcs", "1TB M.2", 4100.0, 5899.0, 18.0, 14.0, 4.0, 0),
            StarterSpec("Smart Surge Strip 6-Socket", "EL-SRG-06", "8903300114404", "Power", "pcs", "2m Cord", 420.0, 799.0, 18.0, 40.0, 10.0, 0)
        )
        BusinessType.BAKERY -> listOf(
            StarterSpec("Artisan Sourdough Loaf", "BK-SRD-450", "8904400115501", "Breads", "pcs", "450g", 65.0, 140.0, 5.0, 22.0, 8.0, 3),
            StarterSpec("Belgian Dark Truffle Pastry", "BK-TRF-001", "8904400115502", "Pastries", "pcs", "140g", 58.0, 135.0, 5.0, 9.0, 12.0, 2),
            StarterSpec("Almond Butter Croissant", "BK-CRS-090", "8904400115503", "Viennoiserie", "pcs", "90g", 45.0, 110.0, 5.0, 30.0, 10.0, 2),
            StarterSpec("Cold Brew Arabica Bottle", "BK-CLD-250", "8904400115504", "Beverages", "bottle", "250ml", 52.0, 125.0, 12.0, 36.0, 10.0, 10)
        )
        else -> listOf(
            StarterSpec("A2 Farm Fresh Milk 1L", "GR-MLK-1L", "8905500116601", "Dairy", "pcs", "1L Tetra", 56.0, 74.0, 5.0, 48.0, 15.0, 5),
            StarterSpec("Aged Basmati Rice 5kg", "GR-RCE-5K", "8905500116602", "Staples", "bag", "5 kg", 410.0, 545.0, 5.0, 11.0, 14.0, 180),
            StarterSpec("Cold-Pressed Groundnut Oil", "GR-OIL-1L", "8905500116603", "Oils", "bottle", "1L", 168.0, 225.0, 5.0, 34.0, 10.0, 120),
            StarterSpec("Single-Origin Filter Coffee", "GR-COF-250", "8905500116604", "Beverages", "pack", "250g", 135.0, 210.0, 18.0, 28.0, 8.0, 90)
        )
    }
}
