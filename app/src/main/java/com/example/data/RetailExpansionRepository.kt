package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AccountType
import com.example.model.AuditSeverity
import com.example.model.AutomationAction
import com.example.model.AutomationRule
import com.example.model.AutomationTrigger
import com.example.model.BarcodeType
import com.example.model.DocKind
import com.example.model.Employee
import com.example.model.EntryType
import com.example.model.FulfillmentStatus
import com.example.model.IndustryModuleType
import com.example.model.IndustryRecord
import com.example.model.IntegrationCategory
import com.example.model.IntegrationConnector
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.InvoiceStatus
import com.example.model.MovementType
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.ScheduledReport
import com.example.model.StaffRole
import com.example.model.WorkforceLog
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
import kotlin.math.max

class RetailExpansionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun actorEmail(): String = (auth.currentUser?.email ?: "").take(120)
    private fun bizDoc(uid: String, bizId: String) =
        db.collection("users").document(uid).collection("businesses").document(bizId)

    private fun <T> observeCol(
        query: Query,
        clazz: Class<T>,
        uid: String,
        path: String
    ): Flow<List<T>> = flow {
        emitAll(
            query.snapshots()
                .map { it.toObjects(clazz, ServerTimestampBehavior.ESTIMATE) }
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

    fun observeIndustryRecords(uid: String, bizId: String): Flow<List<IndustryRecord>> =
        observeCol(
            bizDoc(uid, bizId).collection("industryRecords").orderBy("createdAt", Query.Direction.DESCENDING).limit(200),
            IndustryRecord::class.java, uid, "users/$uid/businesses/$bizId/industryRecords"
        )

    fun observeAutomations(uid: String, bizId: String): Flow<List<AutomationRule>> =
        observeCol(
            bizDoc(uid, bizId).collection("automations").orderBy("createdAt", Query.Direction.DESCENDING),
            AutomationRule::class.java, uid, "users/$uid/businesses/$bizId/automations"
        )

    fun observeIntegrations(uid: String, bizId: String): Flow<List<IntegrationConnector>> =
        observeCol(
            bizDoc(uid, bizId).collection("integrations").orderBy("providerName", Query.Direction.ASCENDING),
            IntegrationConnector::class.java, uid, "users/$uid/businesses/$bizId/integrations"
        )

    fun observeScheduledReports(uid: String, bizId: String): Flow<List<ScheduledReport>> =
        observeCol(
            bizDoc(uid, bizId).collection("scheduledReports").orderBy("createdAt", Query.Direction.DESCENDING),
            ScheduledReport::class.java, uid, "users/$uid/businesses/$bizId/scheduledReports"
        )

    fun observeWorkforceLogs(uid: String, bizId: String): Flow<List<WorkforceLog>> =
        observeCol(
            bizDoc(uid, bizId).collection("workforceLogs").orderBy("createdAt", Query.Direction.DESCENDING).limit(150),
            WorkforceLog::class.java, uid, "users/$uid/businesses/$bizId/workforceLogs"
        )

    suspend fun updateProductExtendedAttrs(
        bizId: String,
        product: Product,
        binLocation: String,
        barcodeType: BarcodeType,
        weightBased: Boolean,
        publishedOnline: Boolean,
        recalled: Boolean,
        rxRequired: Boolean,
        warrantyMonths: Long,
        serialNumbers: String,
        sizeAttr: String,
        colorAttr: String,
        customAttributes: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("products").document(product.id)
        return try {
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "binLocation" to binLocation.trim().take(40),
                    "barcodeType" to barcodeType.name,
                    "weightBased" to weightBased,
                    "publishedOnline" to publishedOnline,
                    "recalled" to recalled,
                    "rxRequired" to rxRequired,
                    "warrantyMonths" to warrantyMonths.coerceIn(0L, 240L),
                    "serialNumbers" to serialNumbers.trim().take(500),
                    "sizeAttr" to sizeAttr.trim().take(30),
                    "colorAttr" to colorAttr.trim().take(30),
                    "customAttributes" to customAttributes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(
                    uid, bizId, role,
                    action = if (recalled) "PHARMACY_BATCH_RECALL" else "PRODUCT_ATTR_UPDATED",
                    module = "CATALOG",
                    details = "${product.name}: bin=$binLocation online=$publishedOnline recalled=$recalled",
                    severity = if (recalled) AuditSeverity.ALERT else AuditSeverity.INFO
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveIndustryRecord(
        bizId: String,
        branchId: String,
        moduleType: IndustryModuleType,
        title: String,
        code: String,
        status: String,
        primaryRef: String,
        secondaryRef: String,
        amount: Double,
        quantity: Double,
        notes: String,
        customData: String = "",
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Title is required."))
        val ref = bizDoc(uid, bizId).collection("industryRecords").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "businessId" to bizId,
                    "branchId" to branchId.take(128),
                    "moduleType" to moduleType.name,
                    "title" to cleanTitle,
                    "code" to code.trim().take(60),
                    "status" to status.trim().ifBlank { "OPEN" }.take(40),
                    "primaryRef" to primaryRef.trim().take(120),
                    "secondaryRef" to secondaryRef.trim().take(120),
                    "amount" to max(0.0, amount),
                    "quantity" to max(0.0, quantity),
                    "notes" to notes.trim().take(300),
                    "customData" to customData.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "MODULE_RECORD_CREATED", moduleType.group, "${moduleType.label}: $cleanTitle", AuditSeverity.INFO)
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

    suspend fun updateIndustryRecordStatus(
        bizId: String,
        record: IndustryRecord,
        newStatus: String,
        notes: String? = null,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("industryRecords").document(record.id)
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (notes != null) updates["notes"] = notes.trim().take(300)
            val batch = db.batch()
            batch.update(ref, updates)
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "MODULE_STATUS_UPDATED", record.moduleEnum().group, "${record.title} -> $newStatus", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun placeOnlineOrder(
        bizId: String,
        branchId: String,
        product: Product,
        qty: Double,
        customerName: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (qty <= 0.0) return Result.failure(IllegalArgumentException("Quantity must be positive."))
        val subtotal = product.sellingPrice * qty
        val gstAmt = subtotal * product.gstPercent / 100.0
        val total = subtotal + gstAmt
        val orderNum = "WEB-${(System.currentTimeMillis() / 1000L) % 1_000_000L}"
        val invRef = bizDoc(uid, bizId).collection("invoices").document()
        val prodRef = bizDoc(uid, bizId).collection("products").document(product.id)
        val itemMap = InvoiceLineItem(
            productId = product.id,
            name = product.name,
            sku = product.sku,
            category = product.category,
            qty = qty,
            unitPrice = product.sellingPrice,
            gstPercent = product.gstPercent,
            lineTotal = total
        ).toMap()

        return try {
            db.runTransaction { tx ->
                val pSnap = tx.get(prodRef)
                val cur = pSnap.getDouble("stockQty") ?: product.stockQty
                if (cur < qty) throw IllegalStateException("Insufficient online inventory for ${product.name}")
                val newBal = cur - qty

                tx.update(prodRef, mapOf("stockQty" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    invRef,
                    mapOf(
                        "userId" to uid, "businessId" to bizId, "branchId" to branchId.take(128),
                        "counterName" to "Storefront", "invoiceNumber" to orderNum,
                        "customerId" to "", "customerName" to customerName.trim().ifBlank { "Online Shopper" }.take(80),
                        "status" to InvoiceStatus.PAID.name, "paymentMethod" to paymentMethod.name,
                        "cashAmount" to 0.0, "upiAmount" to if (paymentMethod == PaymentMethod.UPI) total else 0.0,
                        "cardAmount" to if (paymentMethod != PaymentMethod.UPI) total else 0.0,
                        "walletAmount" to 0.0, "depositPaid" to total,
                        "docKind" to DocKind.ONLINE_ORDER.name,
                        "fulfillmentStatus" to FulfillmentStatus.PENDING.name,
                        "offlineQueued" to false, "approvalStatus" to "APPROVED",
                        "subtotal" to subtotal, "discountAmount" to 0.0, "gstAmount" to gstAmt, "totalAmount" to total,
                        "couponCode" to "ONLINE", "loyaltyPointsEarned" to 0L, "loyaltyPointsRedeemed" to 0L,
                        "notes" to deliveryAddress.trim().take(250),
                        "itemSummary" to "${qty.toInt()}x ${product.name}",
                        "items" to listOf(itemMap),
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    bizDoc(uid, bizId).collection("stockMovements").document(),
                    mapOf(
                        "userId" to uid, "businessId" to bizId, "productId" to product.id, "productName" to product.name,
                        "fromBranchId" to branchId, "toBranchId" to "", "movementType" to MovementType.SALE.name,
                        "deltaQty" to -qty, "balanceAfter" to newBal, "referenceId" to orderNum,
                        "note" to "E-Commerce order sync", "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    bizDoc(uid, bizId).collection("ledgerEntries").document(),
                    mapOf(
                        "userId" to uid, "businessId" to bizId, "branchId" to branchId,
                        "accountType" to AccountType.UPI_CLEARING.name, "entryType" to EntryType.CREDIT.name,
                        "category" to "Online Storefront", "amount" to total, "reference" to orderNum,
                        "description" to "Online order by $customerName", "contraAccount" to "ECOMMERCE",
                        "reconciled" to false, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditMap(uid, bizId, role, "ECOMMERCE_ORDER_PLACED", "ECOMMERCE", "$orderNum • ${product.name} x$qty", AuditSeverity.INFO)
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invRef.path)
            Result.failure(e)
        }
    }

    suspend fun advanceOnlineOrderStatus(
        bizId: String,
        invoice: Invoice,
        nextStatus: FulfillmentStatus,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val invRef = bizDoc(uid, bizId).collection("invoices").document(invoice.id)
        return try {
            val batch = db.batch()
            batch.update(
                invRef,
                mapOf(
                    "fulfillmentStatus" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "FULFILLMENT_${nextStatus.name}", "ECOMMERCE", "${invoice.invoiceNumber} -> ${nextStatus.label}", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAutomationRule(
        bizId: String,
        name: String,
        trigger: AutomationTrigger,
        threshold: Double,
        action: AutomationAction,
        targetLabel: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("automations").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid, "businessId" to bizId,
                    "name" to name.trim().take(100),
                    "triggerType" to trigger.name,
                    "thresholdValue" to max(0.0, threshold),
                    "actionType" to action.name,
                    "targetLabel" to targetLabel.trim().take(100),
                    "active" to true,
                    "runCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "AUTOMATION_CREATED", "AUTOMATION", "$name (${trigger.label} -> ${action.label})", AuditSeverity.INFO)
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

    suspend fun runOrToggleAutomationRule(
        bizId: String,
        rule: AutomationRule,
        toggleActive: Boolean?,
        triggerNow: Boolean,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("automations").document(rule.id)
        return try {
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "active" to (toggleActive ?: rule.active),
                    "runCount" to (rule.runCount + if (triggerNow) 1L else 0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (triggerNow) {
                batch.set(
                    bizDoc(uid, bizId).collection("auditLogs").document(),
                    auditMap(
                        uid, bizId, role, "AUTOMATION_EXECUTED", "AUTOMATION",
                        "Executed '${rule.name}': ${rule.actionEnum().label} -> ${rule.targetLabel}",
                        if (rule.actionEnum() == AutomationAction.AUDIT_ALERT) AuditSeverity.ALERT else AuditSeverity.INFO
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveIntegrationConnector(
        bizId: String,
        providerName: String,
        category: IntegrationCategory,
        endpointUrl: String,
        accountHint: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("integrations").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid, "businessId" to bizId,
                    "providerName" to providerName.trim().take(80),
                    "category" to category.name,
                    "endpointUrl" to endpointUrl.trim().take(200),
                    "accountHint" to accountHint.trim().take(80),
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "INTEGRATION_CONNECTED", "INTEGRATIONS", "$providerName (${category.label})", AuditSeverity.INFO)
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

    suspend fun toggleIntegrationConnector(bizId: String, connector: IntegrationConnector, role: StaffRole): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("integrations").document(connector.id)
        return try {
            val next = !connector.enabled
            val batch = db.batch()
            batch.update(ref, mapOf("enabled" to next, "updatedAt" to FieldValue.serverTimestamp()))
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "INTEGRATION_TOGGLED", "INTEGRATIONS", "${connector.providerName} enabled=$next", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveScheduledReport(
        bizId: String,
        name: String,
        reportType: String,
        exportFormat: String,
        frequency: String,
        recipientEmail: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = bizDoc(uid, bizId).collection("scheduledReports").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "userId" to uid, "businessId" to bizId,
                    "name" to name.trim().take(100),
                    "reportType" to reportType.take(40),
                    "exportFormat" to exportFormat.take(10),
                    "frequency" to frequency.take(20),
                    "recipientEmail" to recipientEmail.trim().take(120),
                    "lastRunEpochMs" to System.currentTimeMillis(),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "REPORT_SCHEDULED", "ANALYTICS", "$name ($frequency $exportFormat)", AuditSeverity.INFO)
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

    suspend fun clockInOutEmployee(
        bizId: String,
        employee: Employee,
        clockIn: Boolean,
        shiftName: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val empRef = bizDoc(uid, bizId).collection("employees").document(employee.id)
        val logRef = bizDoc(uid, bizId).collection("workforceLogs").document()
        val now = System.currentTimeMillis()
        val hours = if (!clockIn && employee.lastClockInEpochMs > 0L) {
            ((now - employee.lastClockInEpochMs) / 3_600_000.0).coerceIn(0.25, 16.0)
        } else 0.0
        return try {
            val batch = db.batch()
            batch.update(
                empRef,
                mapOf(
                    "attendanceStatus" to if (clockIn) "ON_DUTY" else "OFF_DUTY",
                    "shiftName" to shiftName.take(30),
                    "lastClockInEpochMs" to if (clockIn) now else employee.lastClockInEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid, "businessId" to bizId,
                    "employeeId" to employee.id, "employeeName" to employee.name,
                    "logType" to if (clockIn) "CLOCK_IN" else "CLOCK_OUT",
                    "status" to "LOGGED",
                    "hoursOrDays" to hours,
                    "note" to "Shift: $shiftName",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, if (clockIn) "STAFF_CLOCK_IN" else "STAFF_CLOCK_OUT", "WORKFORCE", "${employee.name} ($shiftName)", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, empRef.path)
            Result.failure(e)
        }
    }

    suspend fun requestOrDecideLeave(
        bizId: String,
        employee: Employee,
        existingLog: WorkforceLog?,
        days: Double,
        decisionStatus: String,
        note: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            if (existingLog == null) {
                val logRef = bizDoc(uid, bizId).collection("workforceLogs").document()
                batch.set(
                    logRef,
                    mapOf(
                        "userId" to uid, "businessId" to bizId,
                        "employeeId" to employee.id, "employeeName" to employee.name,
                        "logType" to "LEAVE_REQUEST",
                        "status" to "PENDING",
                        "hoursOrDays" to max(0.5, days),
                        "note" to note.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    bizDoc(uid, bizId).collection("employees").document(employee.id),
                    mapOf(
                        "pendingLeaveDays" to (employee.pendingLeaveDays + max(1L, days.toLong())),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    bizDoc(uid, bizId).collection("workforceLogs").document(existingLog.id),
                    mapOf(
                        "status" to decisionStatus,
                        "note" to note.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    bizDoc(uid, bizId).collection("employees").document(existingLog.employeeId),
                    mapOf(
                        "attendanceStatus" to if (decisionStatus == "APPROVED") "ON_LEAVE" else "OFF_DUTY",
                        "pendingLeaveDays" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                bizDoc(uid, bizId).collection("auditLogs").document(),
                auditMap(uid, bizId, role, "LEAVE_$decisionStatus", "WORKFORCE", "${employee.name}: $days days ($decisionStatus)", AuditSeverity.INFO)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workforceLogs")
            Result.failure(e)
        }
    }

    private fun auditMap(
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
}
