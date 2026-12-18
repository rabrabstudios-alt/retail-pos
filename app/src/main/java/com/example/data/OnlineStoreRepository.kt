package com.example.data

import android.util.Log
import com.example.model.AccountType
import com.example.model.AuditSeverity
import com.example.model.Business
import com.example.model.CustomerCartItem
import com.example.model.DEFAULT_UPI_ID
import com.example.model.DEFAULT_UPI_PAYEE
import com.example.model.DocKind
import com.example.model.EntryType
import com.example.model.FulfillmentStatus
import com.example.model.InvoiceLineItem
import com.example.model.InvoiceStatus
import com.example.model.MarketplaceListing
import com.example.model.MovementType
import com.example.model.OnlineOrder
import com.example.model.OnlineOrderPaymentStatus
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.PublicStorefront
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.StorefrontProduct
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

private const val STORE_REPO_TAG = "OnlineStoreRepository"

class OnlineStoreRepository(private val db: FirebaseFirestore) {

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    private fun requireUserEmail(): String =
        Firebase.auth.currentUser?.email.orEmpty().take(120)

    private inline fun <reified T> observeCollection(
        query: Query,
        crossinline sorter: (List<T>) -> List<T>
    ): Flow<List<T>> = callbackFlow {
        val reg: ListenerRegistration = query.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(STORE_REPO_TAG, "Listener error on query: ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { it.toObject(T::class.java) } ?: emptyList()
            trySend(sorter(list))
        }
        awaitClose { reg.remove() }
    }

    fun observePublicStorefronts(): Flow<List<PublicStorefront>> =
        observeCollection(
            db.collection("storefronts").whereEqualTo("onlineStoreEnabled", true)
        ) { list ->
            list.sortedWith(
                compareByDescending<PublicStorefront> { it.productCount }
                    .thenBy { it.storeName.lowercase() }
            )
        }

    fun observeStoreOnlineProducts(storeId: String): Flow<List<StorefrontProduct>> =
        observeCollection(
            db.collection("storefronts").document(storeId)
                .collection("onlineProducts")
                .whereEqualTo("publishedOnline", true)
        ) { list ->
            list.filter { it.active }
                .sortedWith(
                    compareBy<StorefrontProduct> { it.category.lowercase() }
                        .thenBy { it.name.lowercase() }
                )
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAllMarketplaceListings(): Flow<List<MarketplaceListing>> =
        observePublicStorefronts().flatMapLatest { stores ->
            if (stores.isEmpty()) {
                flowOf(emptyList())
            } else {
                val perStoreFlows = stores.map { store ->
                    observeStoreOnlineProducts(store.id)
                        .map { items -> items.map { prod -> MarketplaceListing(product = prod, store = store) } }
                        .catch { err ->
                            Log.w(STORE_REPO_TAG, "Skipping store ${store.id} listings: ${err.message}")
                            emit(emptyList())
                        }
                }
                combine(perStoreFlows) { arrays ->
                    arrays.flatMap { it }
                }
            }
        }

    fun observeCustomerOnlineOrders(customerUid: String): Flow<List<OnlineOrder>> =
        observeCollection(
            db.collection("onlineOrders").whereEqualTo("customerUid", customerUid)
        ) { list ->
            list.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }

    fun observeSellerOnlineOrders(ownerUid: String): Flow<List<OnlineOrder>> =
        observeCollection(
            db.collection("onlineOrders").whereEqualTo("ownerUid", ownerUid)
        ) { list ->
            list.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }

    suspend fun findOwnedStorefronts(ownerUid: String): List<PublicStorefront> = try {
        db.collection("storefronts")
            .whereEqualTo("ownerUid", ownerUid)
            .get()
            .await()
            .documents
            .mapNotNull { runCatching { it.toObject(PublicStorefront::class.java) }.getOrNull() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(STORE_REPO_TAG, "findOwnedStorefronts failed: ${e.message}")
        emptyList()
    }

    suspend fun updateStorefrontMetadataIfExists(business: Business): Result<Unit> {
        if (business.id.isBlank()) return Result.success(Unit)
        val storeRef = db.collection("storefronts").document(business.id)
        return try {
            val snap = storeRef.get().await()
            if (snap.exists()) {
                val count = snap.getLong("productCount") ?: 0L
                val enabled = snap.getBoolean("onlineStoreEnabled") ?: true
                storeRef.update(storefrontUpdatePayload(business, max(0L, count), enabled)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "updateStorefrontMetadataIfExists failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun storefrontCreatePayload(
        ownerUid: String,
        business: Business,
        productCount: Long,
        enabled: Boolean
    ): Map<String, Any> {
        val cleanName = business.name.trim().ifBlank { "SANTRIX Store" }.let {
            if (it.length < 2) "$it Store" else it
        }.take(100)
        return mapOf(
            "ownerUid" to ownerUid,
            "businessId" to business.id,
            "storeName" to cleanName,
            "storeCode" to RetailDomainLogic.generateStoreShareCode(cleanName, business.id),
            "businessType" to business.businessType.ifBlank { "SUPERMARKET" }.take(40),
            "address" to business.address.trim().take(200),
            "phone" to business.phone.trim().take(25),
            "currencySymbol" to business.currencySymbol.ifBlank { "₹" }.take(5),
            "upiId" to business.effectiveUpiId().take(120),
            "upiPayeeName" to business.effectiveUpiPayeeName().take(100),
            "onlineStoreEnabled" to enabled,
            "deliveryFee" to 0.0,
            "minOrderAmount" to 0.0,
            "productCount" to max(0L, productCount),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun storefrontUpdatePayload(
        business: Business,
        productCount: Long,
        enabled: Boolean
    ): Map<String, Any> {
        val cleanName = business.name.trim().ifBlank { "SANTRIX Store" }.let {
            if (it.length < 2) "$it Store" else it
        }.take(100)
        return mapOf(
            "storeName" to cleanName,
            "storeCode" to RetailDomainLogic.generateStoreShareCode(cleanName, business.id),
            "businessType" to business.businessType.ifBlank { "SUPERMARKET" }.take(40),
            "address" to business.address.trim().take(200),
            "phone" to business.phone.trim().take(25),
            "currencySymbol" to business.currencySymbol.ifBlank { "₹" }.take(5),
            "upiId" to business.effectiveUpiId().take(120),
            "upiPayeeName" to business.effectiveUpiPayeeName().take(100),
            "onlineStoreEnabled" to enabled,
            "deliveryFee" to 0.0,
            "minOrderAmount" to 0.0,
            "productCount" to max(0L, productCount),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun productCreatePayload(ownerUid: String, businessId: String, p: Product): Map<String, Any> {
        val cleanCat = p.category.trim().ifBlank { "General" }.take(50)
        val cleanSku = p.sku.trim().ifBlank { "SKU-${p.id.take(6)}" }.take(40)
        val cleanBarcode = p.barcode.trim().take(40)
        val cleanSkc = p.skcCode.trim().ifBlank {
            RetailDomainLogic.generateSkcCode(cleanCat, cleanBarcode, cleanSku)
        }.take(60)
        return mapOf(
            "ownerUid" to ownerUid,
            "storeId" to businessId,
            "businessId" to businessId,
            "productId" to p.id,
            "name" to p.name.trim().ifBlank { "Item" }.take(120),
            "sku" to cleanSku,
            "barcode" to cleanBarcode,
            "skcCode" to cleanSkc,
            "category" to cleanCat,
            "unit" to p.unit.trim().ifBlank { "pcs" }.take(20),
            "variantLabel" to p.variantLabel.trim().take(60),
            "sellingPrice" to max(0.0, p.sellingPrice),
            "gstPercent" to p.gstPercent.coerceIn(0.0, 40.0),
            "availableQty" to max(0.0, p.availableQty),
            "sizeAttr" to p.sizeAttr.trim().take(30),
            "colorAttr" to p.colorAttr.trim().take(30),
            "weightBased" to p.weightBased,
            "rxRequired" to p.rxRequired,
            "warrantyMonths" to p.warrantyMonths.coerceIn(0L, 240L),
            "publishedOnline" to (p.publishedOnline && p.active && !p.recalled),
            "active" to p.active,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun productUpdatePayload(p: Product): Map<String, Any> {
        val cleanCat = p.category.trim().ifBlank { "General" }.take(50)
        val cleanSku = p.sku.trim().ifBlank { "SKU-${p.id.take(6)}" }.take(40)
        val cleanBarcode = p.barcode.trim().take(40)
        val cleanSkc = p.skcCode.trim().ifBlank {
            RetailDomainLogic.generateSkcCode(cleanCat, cleanBarcode, cleanSku)
        }.take(60)
        return mapOf(
            "name" to p.name.trim().ifBlank { "Item" }.take(120),
            "sku" to cleanSku,
            "barcode" to cleanBarcode,
            "skcCode" to cleanSkc,
            "category" to cleanCat,
            "unit" to p.unit.trim().ifBlank { "pcs" }.take(20),
            "variantLabel" to p.variantLabel.trim().take(60),
            "sellingPrice" to max(0.0, p.sellingPrice),
            "gstPercent" to p.gstPercent.coerceIn(0.0, 40.0),
            "availableQty" to max(0.0, p.availableQty),
            "sizeAttr" to p.sizeAttr.trim().take(30),
            "colorAttr" to p.colorAttr.trim().take(30),
            "weightBased" to p.weightBased,
            "rxRequired" to p.rxRequired,
            "warrantyMonths" to p.warrantyMonths.coerceIn(0L, 240L),
            "publishedOnline" to (p.publishedOnline && p.active && !p.recalled),
            "active" to p.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun syncStorefrontAndCatalog(
        business: Business,
        products: List<Product>,
        onlineStoreEnabled: Boolean = true
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (business.id.isBlank()) return Result.failure(IllegalArgumentException("Select a business first."))
        val storeRef = db.collection("storefronts").document(business.id)
        val onlineCol = storeRef.collection("onlineProducts")
        val publishable = products.filter { it.publishedOnline && it.active && !it.recalled }

        return try {
            val storeSnap = storeRef.get().await()
            val existingOnlineSnap = onlineCol.get().await()
            val existingIds = existingOnlineSnap.documents.map { it.id }.toSet()
            val targetIds = publishable.map { it.id }.toSet()

            val headBatch = db.batch()
            if (storeSnap.exists()) {
                headBatch.update(storeRef, storefrontUpdatePayload(business, publishable.size.toLong(), onlineStoreEnabled))
            } else {
                headBatch.set(storeRef, storefrontCreatePayload(uid, business, publishable.size.toLong(), onlineStoreEnabled))
            }
            headBatch.commit().await()

            publishable.chunked(180).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { p ->
                    val pRef = onlineCol.document(p.id)
                    if (p.id in existingIds) {
                        batch.update(pRef, productUpdatePayload(p))
                    } else {
                        batch.set(pRef, productCreatePayload(uid, business.id, p))
                    }
                }
                batch.commit().await()
            }

            val toDelete = existingIds - targetIds
            toDelete.toList().chunked(180).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(onlineCol.document(id)) }
                batch.commit().await()
            }
            Result.success(publishable.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "syncStorefrontAndCatalog failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun syncSingleProductOnline(
        business: Business,
        product: Product,
        totalPublishedCount: Long? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (business.id.isBlank() || product.id.isBlank()) return Result.success(Unit)
        val storeRef = db.collection("storefronts").document(business.id)
        val prodRef = storeRef.collection("onlineProducts").document(product.id)

        return try {
            val storeSnap = storeRef.get().await()
            val prodSnap = prodRef.get().await()
            val batch = db.batch()
            if (storeSnap.exists()) {
                val count = totalPublishedCount ?: (storeSnap.getLong("productCount") ?: 0L)
                batch.update(storeRef, storefrontUpdatePayload(business, max(0L, count), true))
            } else {
                batch.set(storeRef, storefrontCreatePayload(uid, business, totalPublishedCount ?: 0L, true))
            }

            val shouldLive = product.publishedOnline && product.active && !product.recalled
            if (shouldLive) {
                if (prodSnap.exists()) {
                    batch.update(prodRef, productUpdatePayload(product))
                } else {
                    batch.set(prodRef, productCreatePayload(uid, business.id, product))
                }
            } else if (prodSnap.exists()) {
                batch.delete(prodRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "syncSingleProductOnline skipped/failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun placeCustomerOnlineOrder(
        store: PublicStorefront,
        cartItems: List<CustomerCartItem>,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String
    ): Result<OnlineOrder> {
        val customerUid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = customerName.trim().take(100)
        val cleanPhone = customerPhone.trim().take(25)
        val cleanAddress = deliveryAddress.trim().take(250)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Enter your full name."))
        if (cleanPhone.length < 4) return Result.failure(IllegalArgumentException("Enter a valid mobile number."))
        if (cleanAddress.length < 3) return Result.failure(IllegalArgumentException("Enter delivery address."))
        if (cartItems.isEmpty()) return Result.failure(IllegalArgumentException("Your cart is empty."))

        val totals = RetailDomainLogic.calculateOnlineOrderTotals(cartItems, store.deliveryFee)
        val orderNum = "ORD-${(System.currentTimeMillis() / 100L) % 1_000_000L}"
        val cleanRef = upiTransactionRef.trim().take(80)
        val payStatus = when {
            paymentMethod == PaymentMethod.UPI && cleanRef.isNotBlank() -> OnlineOrderPaymentStatus.PAID_UPI
            paymentMethod == PaymentMethod.UPI -> OnlineOrderPaymentStatus.PENDING_VERIFY
            else -> OnlineOrderPaymentStatus.PAY_ON_DELIVERY
        }
        val itemMaps = cartItems.map { item ->
            InvoiceLineItem(
                productId = item.product.productId.ifBlank { item.product.id },
                name = item.product.name,
                sku = item.product.sku,
                category = item.product.category,
                qty = item.qty,
                unitPrice = item.product.sellingPrice,
                discountAmount = 0.0,
                gstPercent = item.product.gstPercent,
                lineTotal = item.lineTotal
            ).toMap()
        }
        val summary = cartItems.joinToString(", ") {
            val qStr = if (it.qty % 1.0 == 0.0) "${it.qty.toInt()}x" else "${String.format(java.util.Locale.US, "%.2f", it.qty)}${it.product.unit}"
            "$qStr ${it.product.name}"
        }.take(1000)

        val orderRef = db.collection("onlineOrders").document()
        val email = requireUserEmail()
        val payload = mapOf(
            "customerUid" to customerUid,
            "customerEmail" to email,
            "ownerUid" to store.ownerUid,
            "storeId" to store.id,
            "businessId" to store.businessId.ifBlank { store.id },
            "storeName" to store.storeName.take(100),
            "storePhone" to store.phone.take(25),
            "upiId" to store.effectiveUpiId().take(120),
            "upiPayeeName" to store.effectiveUpiPayeeName().take(100),
            "orderNumber" to orderNum,
            "customerName" to cleanName,
            "customerPhone" to cleanPhone,
            "deliveryAddress" to cleanAddress,
            "paymentMethod" to paymentMethod.name,
            "paymentStatus" to payStatus.name,
            "upiTransactionRef" to cleanRef,
            "fulfillmentStatus" to FulfillmentStatus.PENDING.name,
            "items" to itemMaps,
            "itemSummary" to summary,
            "subtotal" to totals.subtotal,
            "gstAmount" to totals.gstAmount,
            "deliveryFee" to totals.deliveryFee,
            "totalAmount" to totals.totalAmount,
            "notes" to notes.trim().take(250),
            "syncedToSellerLedger" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            orderRef.set(payload).await()
            val created = OnlineOrder(
                id = orderRef.id,
                customerUid = customerUid,
                customerEmail = email,
                ownerUid = store.ownerUid,
                storeId = store.id,
                businessId = store.businessId.ifBlank { store.id },
                storeName = store.storeName,
                storePhone = store.phone,
                upiId = store.effectiveUpiId().ifBlank { DEFAULT_UPI_ID },
                upiPayeeName = store.effectiveUpiPayeeName().ifBlank { DEFAULT_UPI_PAYEE },
                orderNumber = orderNum,
                customerName = cleanName,
                customerPhone = cleanPhone,
                deliveryAddress = cleanAddress,
                paymentMethod = paymentMethod.name,
                paymentStatus = payStatus.name,
                upiTransactionRef = cleanRef,
                fulfillmentStatus = FulfillmentStatus.PENDING.name,
                items = itemMaps,
                itemSummary = summary,
                subtotal = totals.subtotal,
                gstAmount = totals.gstAmount,
                deliveryFee = totals.deliveryFee,
                totalAmount = totals.totalAmount,
                notes = notes.trim().take(250),
                syncedToSellerLedger = false
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "placeCustomerOnlineOrder failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun sellerUpdateOrderStatus(
        order: OnlineOrder,
        nextStatus: FulfillmentStatus,
        markPaymentVerified: Boolean = false,
        defaultBranchId: String,
        role: StaffRole
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (order.ownerUid != uid) {
            return Result.failure(SecurityException("Only the store owner can manage this online order."))
        }
        val orderRef = db.collection("onlineOrders").document(order.id)
        val shouldSyncInventoryAndLedger =
            !order.syncedToSellerLedger &&
                (nextStatus == FulfillmentStatus.PACKED ||
                    nextStatus == FulfillmentStatus.SHIPPED ||
                    nextStatus == FulfillmentStatus.DELIVERED)

        return try {
            val bizRef = db.collection("users").document(uid)
                .collection("businesses").document(order.businessId)
            val parsedItems = order.parsedItems()

            val payStatus = when {
                markPaymentVerified -> OnlineOrderPaymentStatus.PAID_UPI.name
                nextStatus == FulfillmentStatus.DELIVERED && order.paymentEnum() == PaymentMethod.UPI ->
                    OnlineOrderPaymentStatus.PAID_UPI.name
                else -> order.paymentStatus
            }

            val resolvedBranchId = defaultBranchId.ifBlank {
                runCatching {
                    bizRef.collection("branches").limit(1).get().await().documents.firstOrNull()?.id.orEmpty()
                }.getOrDefault("")
            }
            if (shouldSyncInventoryAndLedger && resolvedBranchId.isNotBlank()) {
                val prodSnapshots = parsedItems.mapNotNull { line ->
                    if (line.productId.isBlank()) null
                    else {
                        val pRef = bizRef.collection("products").document(line.productId)
                        val spRef = db.collection("storefronts").document(order.storeId)
                            .collection("onlineProducts").document(line.productId)
                        Triple(line, pRef to pRef.get().await(), spRef to spRef.get().await())
                    }
                }
                val batch = db.batch()
                prodSnapshots.forEach { (line, sellerPair, storePair) ->
                    val (pRef, pSnap) = sellerPair
                    if (pSnap.exists()) {
                        val cur = pSnap.getDouble("stockQty") ?: 0.0
                        val nextQty = max(0.0, cur - line.qty)
                        batch.update(
                            pRef,
                            mapOf(
                                "stockQty" to nextQty,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        batch.set(
                            bizRef.collection("stockMovements").document(),
                            mapOf(
                                "userId" to uid,
                                "businessId" to order.businessId,
                                "productId" to line.productId,
                                "productName" to line.name.take(120),
                                "fromBranchId" to resolvedBranchId,
                                "toBranchId" to "",
                                "movementType" to MovementType.SALE.name,
                                "deltaQty" to -line.qty,
                                "balanceAfter" to nextQty,
                                "referenceId" to order.orderNumber,
                                "note" to "Online order ${order.orderNumber} packed",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val (spRef, spSnap) = storePair
                        if (spSnap.exists()) {
                            batch.update(
                                spRef,
                                mapOf(
                                    "availableQty" to nextQty,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                val isUpi = order.paymentEnum() == PaymentMethod.UPI
                batch.set(
                    bizRef.collection("invoices").document(),
                    mapOf(
                        "userId" to uid,
                        "businessId" to order.businessId,
                        "branchId" to resolvedBranchId,
                        "counterName" to "Online Store",
                        "cashierName" to "Online App",
                        "invoiceNumber" to order.orderNumber.take(40),
                        "customerId" to "",
                        "customerName" to order.customerName.take(80),
                        "customerPhone" to order.customerPhone.take(25),
                        "status" to InvoiceStatus.PAID.name,
                        "paymentMethod" to order.paymentMethod,
                        "cashAmount" to if (!isUpi) order.totalAmount else 0.0,
                        "upiAmount" to if (isUpi) order.totalAmount else 0.0,
                        "cardAmount" to 0.0,
                        "subtotal" to order.subtotal,
                        "discountAmount" to 0.0,
                        "gstAmount" to order.gstAmount,
                        "totalAmount" to order.totalAmount,
                        "amountPaid" to order.totalAmount,
                        "balanceAmount" to 0.0,
                        "couponCode" to "ONLINE",
                        "loyaltyPointsEarned" to 0L,
                        "loyaltyPointsRedeemed" to 0L,
                        "notes" to "Delivery: ${order.deliveryAddress}".take(250),
                        "itemSummary" to order.itemSummary.take(1000),
                        "items" to order.items,
                        "docKind" to DocKind.ONLINE_ORDER.name,
                        "fulfillmentStatus" to nextStatus.name,
                        "offlineQueued" to false,
                        "approvalStatus" to "APPROVED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.set(
                    bizRef.collection("ledgerEntries").document(),
                    mapOf(
                        "userId" to uid,
                        "businessId" to order.businessId,
                        "branchId" to defaultBranchId,
                        "accountType" to if (isUpi) AccountType.UPI_CLEARING.name else AccountType.CASH.name,
                        "entryType" to EntryType.CREDIT.name,
                        "category" to "Online Storefront Sale",
                        "amount" to order.totalAmount,
                        "reference" to order.orderNumber.take(60),
                        "description" to "Online order ${order.orderNumber} by ${order.customerName}".take(200),
                        "contraAccount" to "ECOMMERCE",
                        "reconciled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.set(
                    bizRef.collection("auditLogs").document(),
                    mapOf(
                        "userId" to uid,
                        "businessId" to order.businessId,
                        "actorEmail" to requireUserEmail(),
                        "actorRole" to role.name,
                        "action" to "ONLINE_ORDER_${nextStatus.name}",
                        "module" to "ECOMMERCE",
                        "details" to "${order.orderNumber} • ${order.customerName} (${order.itemSummary})".take(300),
                        "severity" to AuditSeverity.INFO.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.update(
                    orderRef,
                    mapOf(
                        "fulfillmentStatus" to nextStatus.name,
                        "paymentStatus" to payStatus,
                        "syncedToSellerLedger" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                orderRef.update(
                    mapOf(
                        "fulfillmentStatus" to nextStatus.name,
                        "paymentStatus" to payStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "sellerUpdateOrderStatus failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun customerCancelPendingOrder(order: OnlineOrder, reason: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (order.customerUid != uid) {
            return Result.failure(SecurityException("You can only cancel your own orders."))
        }
        return try {
            val cleanNote = reason.trim().ifBlank { "Cancelled by customer" }.take(250)
            db.collection("onlineOrders").document(order.id).update(
                mapOf(
                    "fulfillmentStatus" to FulfillmentStatus.CANCELLED.name,
                    "notes" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORE_REPO_TAG, "customerCancelPendingOrder failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
