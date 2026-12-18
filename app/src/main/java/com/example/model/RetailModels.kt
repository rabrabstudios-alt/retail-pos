package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.max

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SubscriptionTier(val label: String, val priceLabel: String, val maxBranches: Int) {
    STARTER("Starter", "Free", 1),
    GROWTH("Growth", "₹1,499/mo", 5),
    ENTERPRISE("Enterprise", "₹4,999/mo", 50)
}

enum class PlanStatus(val label: String) {
    TRIAL("Trial"),
    ACTIVE("Active"),
    PAST_DUE("Past Due")
}

enum class BusinessType(val label: String, val defaultGst: Double, val defaultModuleGroup: String) {
    GROCERY("Grocery & Kirana", 5.0, "CORE"),
    SUPERMARKET("Supermarket & Hypermarket", 12.0, "CORE"),
    DEPARTMENTAL("Departmental Store", 18.0, "CORE"),
    WHOLESALE("Wholesale & Distribution", 18.0, "CORE"),
    TEXTILE("Textile & Apparel", 12.0, "TEXTILE"),
    ELECTRONICS("Electronics & Hardware", 18.0, "ELECTRONICS"),
    PHARMACY("Pharmacy & Healthcare", 12.0, "PHARMACY"),
    BAKERY("Bakery & Food", 5.0, "RESTAURANT"),
    WAREHOUSE("Warehouse & Hub", 18.0, "CORE"),
    RESTAURANT("Restaurant & Cafe", 5.0, "RESTAURANT"),
    HOTEL("Hotel & Hospitality", 12.0, "HOTEL"),
    MANUFACTURING("Manufacturing & Factory", 18.0, "MANUFACTURING"),
    EDUCATION("Education & Institute", 0.0, "EDUCATION"),
    CLINIC("Clinic & Diagnostics", 0.0, "CLINIC"),
    SALON("Salon & Spa", 18.0, "SALON"),
    RENTAL("Rental & Leasing", 18.0, "RENTAL"),
    AGRICULTURE("Agriculture & Mandi", 0.0, "AGRICULTURE"),
    LOGISTICS("Logistics & Fleet", 18.0, "LOGISTICS")
}

enum class BranchType(val label: String) {
    RETAIL_STORE("Retail Store"),
    SUPERMARKET("Supermarket"),
    WAREHOUSE("Warehouse"),
    HUB("Distribution Hub")
}

enum class InvoiceStatus(val label: String) {
    PAID("Paid"),
    HELD("Held"),
    QUOTATION("Quotation"),
    DEPOSIT("Deposit"),
    RETURNED("Returned"),
    PARTIAL_RETURN("Partial Return"),
    CANCELLED("Cancelled")
}

enum class DocKind(val label: String) {
    INVOICE("GST Invoice"),
    QUOTATION("Quotation"),
    DEPOSIT("Advance Deposit"),
    ONLINE_ORDER("Online Order")
}

enum class FulfillmentStatus(val label: String) {
    NA("Counter Pickup"),
    PENDING("Pending Pack"),
    PACKED("Packed"),
    SHIPPED("Dispatched"),
    DELIVERED("Delivered"),
    RETURNED("Returned"),
    CANCELLED("Cancelled")
}

enum class AppUserMode(val label: String) {
    SELLER_ERP("Sell Products & POS"),
    CUSTOMER_SHOP("Buy Online")
}

enum class MarketplaceSort(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW_HIGH("Price: Low → High"),
    PRICE_HIGH_LOW("Price: High → Low"),
    IN_STOCK("In Stock First")
}

enum class OnlineOrderPaymentStatus(val label: String) {
    PAY_ON_DELIVERY("Cash on Delivery"),
    PAID_UPI("Paid via UPI"),
    PENDING_VERIFY("UPI Verification")
}

enum class InvoiceTemplate(val label: String, val subtitle: String) {
    PREMIUM_GREEN_ORANGE("Premium Invoice", "Elegant Green, White & Orange"),
    MODERN_MINIMAL("Modern Invoice", "Clean, Minimal & Professional"),
    THERMAL_COMPACT("Compact Invoice", "Thermal Printer-Friendly Receipt")
}

enum class PrintPaperSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 PDF", 595, 842),
    THERMAL_80MM("80mm Thermal", 226, 840),
    THERMAL_58MM("58mm Thermal", 164, 780)
}

enum class MessageChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    SMS("SMS")
}

enum class MessageTemplateKind(val label: String) {
    INVOICE("Invoice Alert"),
    LOYALTY("Loyalty Update"),
    PAYMENT("Payment Receipt"),
    PROMO("Promotional Offer")
}

enum class MessageDeliveryStatus(val label: String) {
    PENDING("Pending"),
    SENT("Sent"),
    FAILED("Failed"),
    MANUAL_SHARED("Shared Manually")
}

enum class LoyaltyTxType(val label: String) {
    EARN("Earned"),
    REDEEM("Redeemed"),
    REVERSAL("Reversed"),
    BONUS("Bonus")
}

enum class BarcodeType(val label: String) {
    BARCODE("Barcode"),
    QR("QR Code"),
    RFID("RFID Tag")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    CARD("Card"),
    WALLET("Wallet"),
    GIFT_CARD("Gift Card"),
    SPLIT("Split")
}

enum class MovementType(val label: String) {
    SALE("POS Sale"),
    PURCHASE_GRN("GRN Inward"),
    TRANSFER("Branch Transfer"),
    AUDIT_ADJUST("Stock Audit"),
    DAMAGED("Damaged"),
    EXPIRED("Expired"),
    RETURN("Sales Return")
}

enum class PoStatus(val label: String) {
    DRAFT("Draft"),
    ORDERED("Ordered"),
    RECEIVED_GRN("Received (GRN)"),
    CANCELLED("Cancelled")
}

enum class PoOrderKind(val label: String) {
    PO("Purchase Order"),
    RFQ("RFQ Quote"),
    CENTRAL_PO("Central Procurement")
}

enum class ThreeWayMatchStatus(val label: String) {
    PENDING("Pending Match"),
    MATCHED("3-Way Matched"),
    VARIANCE("Variance Alert")
}

enum class LoyaltyTier(val label: String, val minSpend: Double) {
    BRONZE("Bronze", 0.0),
    SILVER("Silver", 5000.0),
    GOLD("Gold", 20000.0),
    PLATINUM("Platinum", 50000.0)
}

enum class CustomerSegment(val label: String) {
    NEW("New"),
    REGULAR("Regular"),
    VIP("VIP"),
    AT_RISK("At-Risk"),
    WHOLESALE("Wholesale")
}

enum class MembershipPlan(val label: String, val discountPct: Double) {
    NONE("Standard", 0.0),
    SILVER_PASS("Silver Pass", 3.0),
    GOLD_PRIME("Gold Prime", 5.0),
    WHOLESALE_CLUB("Wholesale Club", 8.0)
}

enum class AccountType(val label: String, val group: String) {
    CASH("Cash Drawer", "Asset"),
    BANK("Bank Account", "Asset"),
    UPI_CLEARING("UPI Clearing", "Asset"),
    RECEIVABLE("Receivable", "Asset"),
    PAYABLE("Payable", "Liability"),
    EXPENSE("Operating Expense", "Expense"),
    PAYROLL("Staff Payroll", "Expense"),
    TAX_GST("GST Output Tax", "Liability")
}

enum class EntryType(val label: String) {
    CREDIT("Credit (+)"),
    DEBIT("Debit (-)")
}

enum class StaffRole(
    val label: String,
    val canAccessPos: Boolean,
    val canEditInventory: Boolean,
    val canManageProcurement: Boolean,
    val canViewAccounting: Boolean,
    val canManageSettings: Boolean
) {
    SUPER_ADMIN("Super Admin", true, true, true, true, true),
    OWNER("Business Owner", true, true, true, true, true),
    MANAGER("Store Manager", true, true, true, true, false),
    ACCOUNTANT("Accountant", false, false, false, true, false),
    CASHIER("POS Cashier", true, false, false, false, false),
    PURCHASE_MANAGER("Purchase Manager", false, true, true, false, false),
    INVENTORY_STAFF("Inventory Staff", false, true, false, false, false)
}

enum class AuditSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    ALERT("Alert")
}

enum class IndustryModuleType(val label: String, val group: String) {
    RESTAURANT_KOT("Kitchen Ticket (KDS)", "RESTAURANT"),
    RESTAURANT_TABLE("Dining Table", "RESTAURANT"),
    RESTAURANT_RECIPE("Recipe & Costing", "RESTAURANT"),
    HOTEL_ROOM("Room Inventory", "HOTEL"),
    HOTEL_BOOKING("Guest Reservation", "HOTEL"),
    HOTEL_HOUSEKEEPING("Housekeeping Task", "HOTEL"),
    PHARMACY_RX("Prescription (Rx)", "PHARMACY"),
    PHARMACY_RECALL("Batch Recall", "PHARMACY"),
    MFG_BOM("Bill of Materials", "MANUFACTURING"),
    MFG_WORK_ORDER("Production Order", "MANUFACTURING"),
    MFG_QC("Quality Control Check", "MANUFACTURING"),
    ECOMMERCE_ORDER("E-Commerce Order", "ECOMMERCE"),
    EDUCATION("Education Batch & Fee", "VERTICALS"),
    CLINIC("Clinic Visit & Rx", "VERTICALS"),
    SALON("Salon Appointment", "VERTICALS"),
    RENTAL("Equipment Rental", "VERTICALS"),
    AGRICULTURE("Agri Mandi Lot", "VERTICALS"),
    LOGISTICS("Logistics Waybill", "VERTICALS"),
    FRANCHISE("Franchise & Reseller", "FRANCHISE"),
    CAMPAIGN("CRM Campaign", "CRM"),
    BUDGET("Financial Budget", "ACCOUNTING")
}

enum class AutomationTrigger(val label: String) {
    LOW_STOCK("Stock Below Reorder"),
    EXPIRY_SOON("Expiry <= 30 Days"),
    HIGH_BILL("High Value Bill"),
    HIGH_DISCOUNT("Discount > Threshold"),
    NEW_ONLINE_ORDER("New E-Commerce Order"),
    PRESCRIPTION_RX("Rx Dispense Logged")
}

enum class AutomationAction(val label: String) {
    AUDIT_ALERT("Raise Security Alert"),
    RESTOCK_FLAG("Flag Central Restock"),
    LOYALTY_BONUS("Award Bonus Points"),
    APPROVAL_HOLD("Require Manager Approval")
}

enum class IntegrationCategory(val label: String) {
    PAYMENT("Payments"),
    MESSAGING("Messaging"),
    SHIPPING("Shipping"),
    ACCOUNTING("Accounting"),
    SKC_SYNC("SKC Control"),
    EXCEL_STORAGE("Excel Storage")
}

inline fun <reified T : Enum<T>> safeEnum(raw: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: fallback

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeBusinessId: String = "",
    val subscriptionTier: String = SubscriptionTier.GROWTH.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val DEFAULT_WHATSAPP_TEMPLATE =
    "Dear {{customer_name}},\n\n" +
        "Thank you for shopping with {{shop_name}}!\n\n" +
        "Your purchase details:\n\n" +
        "\uD83E\uDDFE Bill No: {{bill_number}}\n" +
        "\uD83D\uDCC5 Date: {{bill_date}}\n" +
        "\uD83D\uDCB0 Total Amount: \u20B9{{total_amount}}\n" +
        "\uD83D\uDCB3 Payment Mode: {{payment_method}}\n\n" +
        "\u2B50 Loyalty Points Summary:\n" +
        "\u2022 Earned Today: {{points_earned}} Points\n" +
        "\u2022 Previous Balance: {{previous_points}} Points\n" +
        "\u2022 Current Total Points: {{total_points}} Points\n\n" +
        "Your invoice PDF is ready. Feel free to reach out for any support.\n\n" +
        "Visit again!\n" +
        "Team {{shop_name}}\n" +
        "\uD83D\uDCDE {{shop_phone}}"

const val DEFAULT_SMS_TEMPLATE =
    "Dear {{customer_name}}, thank you for shopping at {{shop_name}}! Bill {{bill_number}} ({{bill_date}}): Rs.{{total_amount}} via {{payment_method}}. Points +{{points_earned}}, Bal {{total_points}} pts. Help: {{shop_phone}}"

const val DEFAULT_UPI_ID = "sivacreation6-3@oksbi"
const val DEFAULT_UPI_PAYEE = "Siva Sakthi"

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val businessType: String = BusinessType.SUPERMARKET.name,
    val gstin: String = "",
    val currencySymbol: String = "₹",
    val defaultTaxPercent: Double = 12.0,
    val address: String = "",
    val phone: String = "",
    val planName: String = SubscriptionTier.GROWTH.name,
    val planStatus: String = PlanStatus.ACTIVE.name,
    val schemaVersion: Long = 2L,
    val localeCode: String = "en",
    val invoiceTemplate: String = InvoiceTemplate.PREMIUM_GREEN_ORANGE.name,
    val approvalThreshold: Double = 2000.0,
    val enabledModules: List<String> = emptyList(),
    val customFieldLabels: String = "",
    val franchiseParentId: String = "",
    val loyaltyRupeesPerPoint: Double = 100.0,
    val loyaltyPointValue: Double = 1.0,
    val invoiceRoundOffEnabled: Boolean = true,
    val autoSendBillMessage: Boolean = false,
    val autoSendSmsMessage: Boolean = false,
    val whatsappApiRelayUrl: String = "",
    val smsGatewayRelayUrl: String = "",
    val smsSenderId: String = "",
    val whatsappTemplateText: String = DEFAULT_WHATSAPP_TEMPLATE,
    val smsTemplateText: String = DEFAULT_SMS_TEMPLATE,
    val upiId: String = DEFAULT_UPI_ID,
    val upiPayeeName: String = DEFAULT_UPI_PAYEE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): BusinessType = safeEnum(businessType, BusinessType.SUPERMARKET)
    fun planEnum(): SubscriptionTier = safeEnum(planName, SubscriptionTier.GROWTH)
    fun templateEnum(): InvoiceTemplate = when (invoiceTemplate) {
        "CLASSIC" -> InvoiceTemplate.PREMIUM_GREEN_ORANGE
        "MODERN_GST" -> InvoiceTemplate.MODERN_MINIMAL
        else -> safeEnum(invoiceTemplate, InvoiceTemplate.PREMIUM_GREEN_ORANGE)
    }
    fun effectiveUpiId(): String = upiId.ifBlank { DEFAULT_UPI_ID }
    fun effectiveUpiPayeeName(): String = upiPayeeName.ifBlank { DEFAULT_UPI_PAYEE }
}

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val branchType: String = BranchType.RETAIL_STORE.name,
    val city: String = "",
    val counterCount: Long = 2L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): BranchType = safeEnum(branchType, BranchType.RETAIL_STORE)
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val name: String = "",
    val sku: String = "",
    val barcode: String = "",
    val skcCode: String = "",
    val category: String = "",
    val unit: String = "pcs",
    val variantLabel: String = "",
    val costPrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstPercent: Double = 5.0,
    val stockQty: Double = 0.0,
    val reorderLevel: Double = 10.0,
    val damagedQty: Double = 0.0,
    val batchNumber: String = "",
    val expiryEpochMs: Long = 0L,
    val active: Boolean = true,
    val binLocation: String = "",
    val reservedQty: Double = 0.0,
    val barcodeType: String = BarcodeType.BARCODE.name,
    val weightBased: Boolean = false,
    val publishedOnline: Boolean = true,
    val recalled: Boolean = false,
    val rxRequired: Boolean = false,
    val warrantyMonths: Long = 0L,
    val serialNumbers: String = "",
    val sizeAttr: String = "",
    val colorAttr: String = "",
    val customAttributes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLowStock: Boolean get() = availableQty <= reorderLevel
    val availableQty: Double get() = max(0.0, stockQty - reservedQty)
    val marginPercent: Double
        get() = if (sellingPrice > 0.0) ((sellingPrice - costPrice) / sellingPrice) * 100.0 else 0.0
    fun barcodeTypeEnum(): BarcodeType = safeEnum(barcodeType, BarcodeType.BARCODE)
}

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val productId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val qty: Double = 1.0,
    val unitPrice: Double = 0.0,
    val discountAmount: Double = 0.0,
    val gstPercent: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "name" to name,
        "sku" to sku,
        "category" to category,
        "qty" to qty,
        "unitPrice" to unitPrice,
        "discountAmount" to discountAmount,
        "gstPercent" to gstPercent,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val counterName: String = "Counter 1",
    val cashierName: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerMembership: String = "",
    val status: String = InvoiceStatus.PAID.name,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val cashAmount: Double = 0.0,
    val upiAmount: Double = 0.0,
    val cardAmount: Double = 0.0,
    val subtotal: Double = 0.0,
    val itemDiscountTotal: Double = 0.0,
    val overallDiscountAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val roundOffAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val balanceAmount: Double = 0.0,
    val couponCode: String = "",
    val loyaltyPointsEarned: Long = 0L,
    val loyaltyPointsRedeemed: Long = 0L,
    val loyaltyPrevPoints: Long = 0L,
    val loyaltyNewPoints: Long = 0L,
    val templateStyle: String = "",
    val notes: String = "",
    val itemSummary: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val docKind: String = DocKind.INVOICE.name,
    val idempotencyKey: String = "",
    val walletAmount: Double = 0.0,
    val depositPaid: Double = 0.0,
    val fulfillmentStatus: String = FulfillmentStatus.NA.name,
    val offlineQueued: Boolean = false,
    val approvalStatus: String = "APPROVED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): InvoiceStatus = safeEnum(status, InvoiceStatus.PAID)
    fun paymentEnum(): PaymentMethod = safeEnum(paymentMethod, PaymentMethod.CASH)
    fun docKindEnum(): DocKind = safeEnum(docKind, DocKind.INVOICE)
    fun fulfillmentEnum(): FulfillmentStatus = safeEnum(fulfillmentStatus, FulfillmentStatus.NA)
    fun parsedItems(): List<InvoiceLineItem> = items.map { raw ->
        InvoiceLineItem(
            productId = raw["productId"] as? String ?: "",
            name = raw["name"] as? String ?: "",
            sku = raw["sku"] as? String ?: "",
            category = raw["category"] as? String ?: "",
            qty = (raw["qty"] as? Number)?.toDouble() ?: 0.0,
            unitPrice = (raw["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            discountAmount = (raw["discountAmount"] as? Number)?.toDouble() ?: 0.0,
            gstPercent = (raw["gstPercent"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (raw["lineTotal"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val productId: String = "",
    val productName: String = "",
    val fromBranchId: String = "",
    val toBranchId: String = "",
    val movementType: String = MovementType.SALE.name,
    val deltaQty: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val referenceId: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): MovementType = safeEnum(movementType, MovementType.SALE)
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val category: String = "",
    val balancePayable: Double = 0.0,
    val rating: Long = 5L,
    val onTimePercent: Long = 96L,
    val leadTimeDays: Long = 2L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val poNumber: String = "",
    val status: String = PoStatus.ORDERED.name,
    val totalAmount: Double = 0.0,
    val items: List<Map<String, Any>> = emptyList(),
    val notes: String = "",
    val orderKind: String = PoOrderKind.PO.name,
    val vendorQuoteAmount: Double = 0.0,
    val vendorBillAmount: Double = 0.0,
    val threeWayMatchStatus: String = ThreeWayMatchStatus.PENDING.name,
    val supplierRating: Long = 5L,
    val centralProcurement: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): PoStatus = safeEnum(status, PoStatus.ORDERED)
    fun orderKindEnum(): PoOrderKind = safeEnum(orderKind, PoOrderKind.PO)
    fun matchStatusEnum(): ThreeWayMatchStatus = safeEnum(threeWayMatchStatus, ThreeWayMatchStatus.PENDING)
    fun parsedItems(): List<InvoiceLineItem> = items.map { raw ->
        InvoiceLineItem(
            productId = raw["productId"] as? String ?: "",
            name = raw["name"] as? String ?: "",
            sku = raw["sku"] as? String ?: "",
            qty = (raw["qty"] as? Number)?.toDouble() ?: 0.0,
            unitPrice = (raw["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            gstPercent = (raw["gstPercent"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (raw["lineTotal"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val loyaltyPoints: Long = 0L,
    val totalSpent: Double = 0.0,
    val tier: String = LoyaltyTier.BRONZE.name,
    val segment: String = CustomerSegment.REGULAR.name,
    val walletBalance: Double = 0.0,
    val giftCardBalance: Double = 0.0,
    val membershipPlan: String = MembershipPlan.NONE.name,
    val referralCode: String = "",
    val referredBy: String = "",
    val purchaseCount: Long = 0L,
    val lastPurchaseEpochMs: Long = 0L,
    val whatsappOptIn: Boolean = true,
    val smsOptIn: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun tierEnum(): LoyaltyTier = safeEnum(tier, LoyaltyTier.BRONZE)
    fun segmentEnum(): CustomerSegment = safeEnum(segment, CustomerSegment.REGULAR)
    fun membershipEnum(): MembershipPlan = safeEnum(membershipPlan, MembershipPlan.NONE)
}

@Keep
@IgnoreExtraProperties
data class LoyaltyTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val txType: String = LoyaltyTxType.EARN.name,
    val pointsDelta: Long = 0L,
    val balanceAfter: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): LoyaltyTxType = safeEnum(txType, LoyaltyTxType.EARN)
}

@Keep
@IgnoreExtraProperties
data class CustomerMessageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val channel: String = MessageChannel.WHATSAPP.name,
    val templateKind: String = MessageTemplateKind.INVOICE.name,
    val status: String = MessageDeliveryStatus.PENDING.name,
    val messageBody: String = "",
    val providerMessageId: String = "",
    val errorMessage: String = "",
    val retryCount: Long = 0L,
    val consentVerified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun channelEnum(): MessageChannel = safeEnum(channel, MessageChannel.WHATSAPP)
    fun kindEnum(): MessageTemplateKind = safeEnum(templateKind, MessageTemplateKind.INVOICE)
    fun statusEnum(): MessageDeliveryStatus = safeEnum(status, MessageDeliveryStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val accountType: String = AccountType.CASH.name,
    val entryType: String = EntryType.CREDIT.name,
    val category: String = "",
    val amount: Double = 0.0,
    val reference: String = "",
    val description: String = "",
    val contraAccount: String = "",
    val reconciled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun accountEnum(): AccountType = safeEnum(accountType, AccountType.CASH)
    fun entryEnum(): EntryType = safeEnum(entryType, EntryType.CREDIT)
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val name: String = "",
    val role: String = StaffRole.CASHIER.name,
    val phone: String = "",
    val monthlySalary: Double = 0.0,
    val active: Boolean = true,
    val lastPaidMonth: String = "",
    val shiftName: String = "GENERAL",
    val commissionPercent: Double = 0.0,
    val attendanceStatus: String = "OFF_DUTY",
    val lastClockInEpochMs: Long = 0L,
    val pendingLeaveDays: Long = 0L,
    val performanceScore: Long = 90L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): StaffRole = safeEnum(role, StaffRole.CASHIER)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val actorEmail: String = "",
    val actorRole: String = StaffRole.OWNER.name,
    val action: String = "",
    val module: String = "",
    val details: String = "",
    val severity: String = AuditSeverity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun severityEnum(): AuditSeverity = safeEnum(severity, AuditSeverity.INFO)
}

@Keep
@IgnoreExtraProperties
data class IndustryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val moduleType: String = IndustryModuleType.RESTAURANT_KOT.name,
    val title: String = "",
    val code: String = "",
    val status: String = "OPEN",
    val primaryRef: String = "",
    val secondaryRef: String = "",
    val amount: Double = 0.0,
    val quantity: Double = 1.0,
    val notes: String = "",
    val customData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun moduleEnum(): IndustryModuleType = safeEnum(moduleType, IndustryModuleType.RESTAURANT_KOT)
}

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val triggerType: String = AutomationTrigger.LOW_STOCK.name,
    val thresholdValue: Double = 10.0,
    val actionType: String = AutomationAction.AUDIT_ALERT.name,
    val targetLabel: String = "",
    val active: Boolean = true,
    val runCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun triggerEnum(): AutomationTrigger = safeEnum(triggerType, AutomationTrigger.LOW_STOCK)
    fun actionEnum(): AutomationAction = safeEnum(actionType, AutomationAction.AUDIT_ALERT)
}

@Keep
@IgnoreExtraProperties
data class IntegrationConnector(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val providerName: String = "",
    val category: String = IntegrationCategory.PAYMENT.name,
    val endpointUrl: String = "",
    val accountHint: String = "",
    val enabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): IntegrationCategory = safeEnum(category, IntegrationCategory.PAYMENT)
}

@Keep
@IgnoreExtraProperties
data class ScheduledReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val name: String = "",
    val reportType: String = "FINANCIAL_PL",
    val exportFormat: String = "PDF",
    val frequency: String = "WEEKLY",
    val recipientEmail: String = "",
    val lastRunEpochMs: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkforceLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val logType: String = "CLOCK_IN",
    val status: String = "LOGGED",
    val hoursOrDays: Double = 1.0,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OfflineQueuedBill(
    val idempotencyKey: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val counterName: String = "Counter 1",
    val customerId: String = "",
    val customerName: String = "Walk-in Customer",
    val paymentMethod: String = PaymentMethod.CASH.name,
    val cashAmount: Double = 0.0,
    val upiAmount: Double = 0.0,
    val cardAmount: Double = 0.0,
    val walletAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val couponCode: String = "",
    val redeemPoints: Long = 0L,
    val notes: String = "",
    val totalAmount: Double = 0.0,
    val createdEpochMs: Long = 0L,
    val items: List<InvoiceLineItem> = emptyList(),
    val conflictMessage: String = ""
)

data class CartEntry(
    val product: Product,
    val quantity: Double = 1.0,
    val itemDiscount: Double = 0.0
) {
    val lineSubtotal: Double get() = product.sellingPrice * quantity
    val clampedItemDiscount: Double get() = itemDiscount.coerceIn(0.0, lineSubtotal)
    val lineTaxable: Double get() = (lineSubtotal - clampedItemDiscount).coerceAtLeast(0.0)
    val lineGst: Double get() = (lineTaxable * product.gstPercent) / 100.0
    val lineTotal: Double get() = lineTaxable + lineGst
}

data class BillBreakdown(
    val subtotal: Double,
    val itemDiscountTotal: Double,
    val overallDiscount: Double,
    val loyaltyDiscount: Double,
    val totalDiscount: Double,
    val gstTotal: Double,
    val preRoundTotal: Double,
    val roundOffAmount: Double,
    val grandTotal: Double
)

data class BillCompletionResult(
    val invoiceId: String,
    val invoiceNumber: String,
    val totalAmount: Double,
    val paymentMethod: PaymentMethod,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val whatsappOptIn: Boolean,
    val smsOptIn: Boolean,
    val pointsEarned: Long,
    val pointsRedeemed: Long,
    val previousPoints: Long,
    val newTotalPoints: Long,
    val docKind: DocKind,
    val isHeld: Boolean
)

data class AiIntelligenceReport(
    val executiveSummary: String = "",
    val salesForecast: String = "",
    val inventoryForecast: String = "",
    val expiryRisks: List<String> = emptyList(),
    val unusualAlerts: List<String> = emptyList(),
    val recommendedActions: List<String> = emptyList()
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

data class AccountingSummary(
    val cashBalance: Double,
    val bankAndUpiBalance: Double,
    val receivables: Double,
    val payables: Double,
    val gstLiability: Double,
    val totalRevenue: Double,
    val totalExpenses: Double,
    val netProfit: Double,
    val totalDebits: Double,
    val totalCredits: Double
)

object RetailDomainLogic {
    fun computeAccountingSummary(ledger: List<LedgerEntry>, invoices: List<Invoice>): AccountingSummary {
        fun net(type: AccountType): Double = ledger.filter { it.accountEnum() == type }
            .sumOf { if (it.entryEnum() == EntryType.CREDIT) it.amount else -it.amount }

        val cash = net(AccountType.CASH)
        val bankUpi = net(AccountType.BANK) + net(AccountType.UPI_CLEARING)
        val receivables = net(AccountType.RECEIVABLE)
        val payables = kotlin.math.abs(net(AccountType.PAYABLE))
        val gst = net(AccountType.TAX_GST)
        val expenses = ledger.filter { it.accountEnum() == AccountType.EXPENSE || it.accountEnum() == AccountType.PAYROLL }
            .sumOf { if (it.entryEnum() == EntryType.DEBIT) it.amount else -it.amount }
        val revenue = invoices.filter { it.statusEnum() == InvoiceStatus.PAID || it.statusEnum() == InvoiceStatus.DEPOSIT }
            .sumOf { it.subtotal }
        val credits = ledger.filter { it.entryEnum() == EntryType.CREDIT }.sumOf { it.amount }
        val debits = ledger.filter { it.entryEnum() == EntryType.DEBIT }.sumOf { it.amount }

        return AccountingSummary(
            cashBalance = cash,
            bankAndUpiBalance = bankUpi,
            receivables = receivables,
            payables = payables,
            gstLiability = gst,
            totalRevenue = revenue,
            totalExpenses = expenses,
            netProfit = revenue - expenses,
            totalDebits = debits,
            totalCredits = credits
        )
    }

    fun evaluateThreeWayMatch(poAmount: Double, grnReceived: Boolean, vendorBillAmount: Double): ThreeWayMatchStatus {
        if (!grnReceived || vendorBillAmount <= 0.0) return ThreeWayMatchStatus.PENDING
        return if (kotlin.math.abs(poAmount - vendorBillAmount) <= 1.0) ThreeWayMatchStatus.MATCHED
        else ThreeWayMatchStatus.VARIANCE
    }

    fun computeAgeBucket(ageDays: Long): String = when {
        ageDays <= 30L -> "0-30d"
        ageDays <= 60L -> "31-60d"
        ageDays <= 90L -> "61-90d"
        else -> "90+d"
    }

    fun generateSkcCode(category: String, barcode: String, sku: String): String {
        val catPart = category.uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(3)
            .ifBlank { "GEN" }
        val cleanBarcode = barcode.trim().replace(Regex("[^A-Za-z0-9]"), "")
        val tailPart = when {
            cleanBarcode.length >= 6 -> cleanBarcode.takeLast(6).uppercase()
            cleanBarcode.isNotEmpty() -> cleanBarcode.uppercase()
            else -> sku.uppercase().replace(Regex("[^A-Z0-9]"), "").takeLast(6).ifBlank { "0001" }
        }
        return "SKC-$catPart-$tailPart"
    }

    fun normalizeScanCode(raw: String): String =
        raw.trim()
            .replace("\r", "")
            .replace("\n", "")
            .replace("\t", "")
            .uppercase()

    /**
     * Generates normalized lookup keys for a scanned barcode, bridging
     * UPC-A (12 digits) and EAN-13 with leading zero (13 digits).
     */
    fun candidateBarcodeKeys(raw: String): List<String> {
        val clean = normalizeScanCode(raw)
        if (clean.isEmpty()) return emptyList()
        val keys = LinkedHashSet<String>()
        keys.add(clean)
        val digitsOnly = clean.filter { it.isDigit() }
        if (digitsOnly.length == clean.length) {
            if (digitsOnly.length == 12) {
                keys.add("0$digitsOnly")
            } else if (digitsOnly.length == 13 && digitsOnly.startsWith("0")) {
                keys.add(digitsOnly.drop(1))
            }
        }
        return keys.toList()
    }

    fun matchProductByScannedCode(products: List<Product>, rawCode: String): Product? {
        val candidates = candidateBarcodeKeys(rawCode).toSet()
        if (candidates.isEmpty()) return null
        val exactBarcode = products.firstOrNull { p ->
            p.barcode.isNotBlank() && candidateBarcodeKeys(p.barcode).any { it in candidates }
        }
        if (exactBarcode != null) return exactBarcode
        val exactSkuOrSkc = products.firstOrNull { p ->
            (p.sku.isNotBlank() && normalizeScanCode(p.sku) in candidates) ||
                (p.skcCode.isNotBlank() && normalizeScanCode(p.skcCode) in candidates)
        }
        if (exactSkuOrSkc != null) return exactSkuOrSkc
        return products.firstOrNull { p ->
            if (p.serialNumbers.isBlank()) false
            else p.serialNumbers
                .split(Regex("[,;\\s]+"))
                .any { token -> token.isNotBlank() && normalizeScanCode(token) in candidates }
        }
    }

    /**
     * Cooldown gate for continuous ML Kit camera scanning:
     * - Same barcode requires [sameCodeCooldownMs] before adding again.
     * - Different barcode only requires [switchCodeCooldownMs] for rapid basket scanning.
     */
    fun shouldAcceptContinuousScan(
        newCode: String,
        lastCode: String?,
        lastAcceptedAtMs: Long,
        nowMs: Long,
        sameCodeCooldownMs: Long = 1500L,
        switchCodeCooldownMs: Long = 350L
    ): Boolean {
        val clean = normalizeScanCode(newCode)
        if (clean.isEmpty()) return false
        val elapsed = (nowMs - lastAcceptedAtMs).coerceAtLeast(0L)
        if (lastCode == null || lastAcceptedAtMs <= 0L) return true
        val prev = normalizeScanCode(lastCode)
        return if (clean == prev) elapsed >= sameCodeCooldownMs else elapsed >= switchCodeCooldownMs
    }

    fun calculateBillBreakdown(
        cart: List<CartEntry>,
        overallDiscount: Double,
        redeemPoints: Long,
        loyaltyPointValue: Double = 1.0,
        roundOffEnabled: Boolean = true
    ): BillBreakdown {
        val subtotal = cart.sumOf { it.lineSubtotal }
        val itemDiscountTotal = cart.sumOf { it.clampedItemDiscount }
        val gstTotal = cart.sumOf { it.lineGst }
        val afterItems = (subtotal - itemDiscountTotal + gstTotal).coerceAtLeast(0.0)
        val safeOverallDiscount = overallDiscount.coerceIn(0.0, afterItems)
        val remainingAfterOverall = (afterItems - safeOverallDiscount).coerceAtLeast(0.0)
        val safeLoyaltyDiscount = (redeemPoints * loyaltyPointValue.coerceAtLeast(0.01))
            .coerceIn(0.0, remainingAfterOverall)
        val totalDiscount = itemDiscountTotal + safeOverallDiscount + safeLoyaltyDiscount
        val preRoundTotal = (afterItems - safeOverallDiscount - safeLoyaltyDiscount).coerceAtLeast(0.0)
        val roundedTotal = if (roundOffEnabled) kotlin.math.round(preRoundTotal) else preRoundTotal
        val roundOff = roundedTotal - preRoundTotal
        return BillBreakdown(
            subtotal = subtotal,
            itemDiscountTotal = itemDiscountTotal,
            overallDiscount = safeOverallDiscount,
            loyaltyDiscount = safeLoyaltyDiscount,
            totalDiscount = totalDiscount,
            gstTotal = gstTotal,
            preRoundTotal = preRoundTotal,
            roundOffAmount = roundOff,
            grandTotal = roundedTotal
        )
    }

    fun calculateEarnedLoyaltyPoints(
        netTotal: Double,
        rupeesPerPoint: Double = 100.0,
        hasCustomer: Boolean
    ): Long {
        if (!hasCustomer || netTotal <= 0.0) return 0L
        val rate = rupeesPerPoint.coerceAtLeast(1.0)
        return kotlin.math.floor(netTotal / rate).toLong().coerceAtLeast(0L)
    }

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amount: Double,
        note: String = ""
    ): String {
        val cleanId = upiId.trim().ifBlank { DEFAULT_UPI_ID }
        val cleanPayee = payeeName.trim().ifBlank { DEFAULT_UPI_PAYEE }
        val encode: (String) -> String = { raw ->
            java.net.URLEncoder.encode(raw, "UTF-8").replace("+", "%20")
        }
        val sb = StringBuilder("upi://pay?pa=")
            .append(encode(cleanId))
            .append("&pn=").append(encode(cleanPayee))
            .append("&cu=INR")
        if (amount > 0.0) {
            sb.append("&am=").append(String.format(java.util.Locale.US, "%.2f", amount))
        }
        if (note.isNotBlank()) {
            sb.append("&tn=").append(encode(note.trim()))
        }
        return sb.toString()
    }

    fun generateStoreShareCode(storeName: String, businessId: String): String {
        val prefix = storeName.uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(4)
            .ifBlank { "SHOP" }
        val suffix = businessId.uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .takeLast(4)
            .ifBlank { "01" }
        return "RG-$prefix-$suffix"
    }

    fun calculateOnlineOrderTotals(
        items: List<CustomerCartItem>,
        deliveryFee: Double = 0.0
    ): OnlineOrderTotals {
        val subtotal = items.sumOf { it.lineTaxable }
        val gstAmount = items.sumOf { it.lineGst }
        val safeDelivery = deliveryFee.coerceAtLeast(0.0)
        val totalAmount = subtotal + gstAmount + safeDelivery
        return OnlineOrderTotals(
            subtotal = subtotal,
            gstAmount = gstAmount,
            deliveryFee = safeDelivery,
            totalAmount = totalAmount
        )
    }

    fun nextOnlineOrderStatus(current: FulfillmentStatus): FulfillmentStatus? = when (current) {
        FulfillmentStatus.PENDING -> FulfillmentStatus.PACKED
        FulfillmentStatus.PACKED -> FulfillmentStatus.SHIPPED
        FulfillmentStatus.SHIPPED -> FulfillmentStatus.DELIVERED
        else -> null
    }

    fun filterMarketplaceListings(
        listings: List<MarketplaceListing>,
        selectedStoreId: String?,
        selectedCategory: String,
        searchQuery: String,
        onlyWishlist: Boolean = false,
        wishlistKeys: Set<String> = emptySet()
    ): List<MarketplaceListing> {
        val q = searchQuery.trim().lowercase()
        return listings.filter { item ->
            val matchStore = selectedStoreId.isNullOrBlank() || item.store.id == selectedStoreId
            val matchCat = selectedCategory == "All" ||
                item.product.category.equals(selectedCategory, ignoreCase = true)
            val matchWishlist = !onlyWishlist || item.uniqueKey in wishlistKeys || item.product.id in wishlistKeys
            val matchQuery = q.isBlank() ||
                item.product.name.lowercase().contains(q) ||
                item.product.category.lowercase().contains(q) ||
                item.product.sku.lowercase().contains(q) ||
                item.product.skcCode.lowercase().contains(q) ||
                item.product.variantLabel.lowercase().contains(q) ||
                item.store.storeName.lowercase().contains(q) ||
                item.store.storeCode.lowercase().contains(q)
            matchStore && matchCat && matchWishlist && matchQuery
        }
    }

    fun sortMarketplaceListings(
        listings: List<MarketplaceListing>,
        sort: MarketplaceSort
    ): List<MarketplaceListing> = when (sort) {
        MarketplaceSort.FEATURED -> listings.sortedWith(
            compareByDescending<MarketplaceListing> { it.product.availableQty >= 1.0 }
                .thenBy { it.store.storeName.lowercase() }
                .thenBy { it.product.name.lowercase() }
        )
        MarketplaceSort.PRICE_LOW_HIGH -> listings.sortedWith(
            compareBy<MarketplaceListing> { it.product.sellingPrice }
                .thenBy { it.product.name.lowercase() }
        )
        MarketplaceSort.PRICE_HIGH_LOW -> listings.sortedWith(
            compareByDescending<MarketplaceListing> { it.product.sellingPrice }
                .thenBy { it.product.name.lowercase() }
        )
        MarketplaceSort.IN_STOCK -> listings.sortedWith(
            compareByDescending<MarketplaceListing> { it.product.availableQty }
                .thenBy { it.product.name.lowercase() }
        )
    }

    fun groupCartByStore(
        cart: List<MarketplaceCartItem>
    ): List<Pair<PublicStorefront, List<MarketplaceCartItem>>> =
        cart.groupBy { it.store.id }
            .values
            .mapNotNull { items -> items.firstOrNull()?.store?.let { st -> st to items } }
}

@Keep
@IgnoreExtraProperties
data class PublicStorefront(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val businessId: String = "",
    val storeName: String = "",
    val storeCode: String = "",
    val businessType: String = BusinessType.SUPERMARKET.name,
    val address: String = "",
    val phone: String = "",
    val currencySymbol: String = "₹",
    val upiId: String = DEFAULT_UPI_ID,
    val upiPayeeName: String = DEFAULT_UPI_PAYEE,
    val onlineStoreEnabled: Boolean = true,
    val deliveryFee: Double = 0.0,
    val minOrderAmount: Double = 0.0,
    val productCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): BusinessType = safeEnum(businessType, BusinessType.SUPERMARKET)
    fun effectiveUpiId(): String = upiId.ifBlank { DEFAULT_UPI_ID }
    fun effectiveUpiPayeeName(): String = upiPayeeName.ifBlank { DEFAULT_UPI_PAYEE }
}

@Keep
@IgnoreExtraProperties
data class StorefrontProduct(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val storeId: String = "",
    val businessId: String = "",
    val productId: String = "",
    val name: String = "",
    val sku: String = "",
    val barcode: String = "",
    val skcCode: String = "",
    val category: String = "General",
    val unit: String = "pcs",
    val variantLabel: String = "",
    val sellingPrice: Double = 0.0,
    val gstPercent: Double = 5.0,
    val availableQty: Double = 0.0,
    val sizeAttr: String = "",
    val colorAttr: String = "",
    val weightBased: Boolean = false,
    val rxRequired: Boolean = false,
    val warrantyMonths: Long = 0L,
    val publishedOnline: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineOrder(
    @DocumentId val id: String = "",
    val customerUid: String = "",
    val customerEmail: String = "",
    val ownerUid: String = "",
    val storeId: String = "",
    val businessId: String = "",
    val storeName: String = "",
    val storePhone: String = "",
    val upiId: String = DEFAULT_UPI_ID,
    val upiPayeeName: String = DEFAULT_UPI_PAYEE,
    val orderNumber: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val paymentMethod: String = PaymentMethod.UPI.name,
    val paymentStatus: String = OnlineOrderPaymentStatus.PAID_UPI.name,
    val upiTransactionRef: String = "",
    val fulfillmentStatus: String = FulfillmentStatus.PENDING.name,
    val items: List<Map<String, Any>> = emptyList(),
    val itemSummary: String = "",
    val subtotal: Double = 0.0,
    val gstAmount: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val totalAmount: Double = 0.0,
    val notes: String = "",
    val syncedToSellerLedger: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun fulfillmentEnum(): FulfillmentStatus = safeEnum(fulfillmentStatus, FulfillmentStatus.PENDING)
    fun paymentEnum(): PaymentMethod = safeEnum(paymentMethod, PaymentMethod.UPI)
    fun paymentStatusEnum(): OnlineOrderPaymentStatus =
        safeEnum(paymentStatus, OnlineOrderPaymentStatus.PAID_UPI)

    fun effectiveUpiId(): String = upiId.ifBlank { DEFAULT_UPI_ID }
    fun effectiveUpiPayeeName(): String = upiPayeeName.ifBlank { DEFAULT_UPI_PAYEE }

    fun parsedItems(): List<InvoiceLineItem> = items.map { raw ->
        InvoiceLineItem(
            productId = raw["productId"] as? String ?: "",
            name = raw["name"] as? String ?: "",
            sku = raw["sku"] as? String ?: "",
            category = raw["category"] as? String ?: "",
            qty = (raw["qty"] as? Number)?.toDouble() ?: 0.0,
            unitPrice = (raw["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            discountAmount = (raw["discountAmount"] as? Number)?.toDouble() ?: 0.0,
            gstPercent = (raw["gstPercent"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (raw["lineTotal"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

data class CustomerCartItem(
    val product: StorefrontProduct,
    val qty: Double = 1.0
) {
    val lineTaxable: Double get() = product.sellingPrice * qty
    val lineGst: Double get() = (lineTaxable * product.gstPercent) / 100.0
    val lineTotal: Double get() = lineTaxable + lineGst
}

data class MarketplaceListing(
    val product: StorefrontProduct,
    val store: PublicStorefront
) {
    val uniqueKey: String get() = "${store.id}:${product.id}"
}

data class MarketplaceCartItem(
    val store: PublicStorefront,
    val product: StorefrontProduct,
    val qty: Double = 1.0
) {
    val uniqueKey: String get() = "${store.id}:${product.id}"
    val lineTaxable: Double get() = product.sellingPrice * qty
    val lineGst: Double get() = (lineTaxable * product.gstPercent) / 100.0
    val lineTotal: Double get() = lineTaxable + lineGst
    fun toCustomerCartItem(): CustomerCartItem = CustomerCartItem(product = product, qty = qty)
}

data class OnlineOrderTotals(
    val subtotal: Double,
    val gstAmount: Double,
    val deliveryFee: Double,
    val totalAmount: Double
)

data class BarcodeLookupResult(
    val barcode: String,
    val name: String = "",
    val sku: String = "",
    val skcCode: String = "",
    val category: String = "",
    val unit: String = "pcs",
    val variantLabel: String = "",
    val suggestedCost: Double = 0.0,
    val suggestedPrice: Double = 0.0,
    val gstPercent: Double = 5.0,
    val brand: String = "",
    val sourceLabel: String = "Manual",
    val alreadyInCatalog: Boolean = false
)

data class ImportedProductRow(
    val name: String,
    val sku: String,
    val barcode: String,
    val skcCode: String,
    val category: String,
    val unit: String,
    val costPrice: Double,
    val sellingPrice: Double,
    val gstPercent: Double,
    val stockQty: Double,
    val reorderLevel: Double,
    val binLocation: String,
    val batchNumber: String
)

