package com.example

import com.example.core.AppLocale
import com.example.core.CustomerMessagingService
import com.example.core.ExcelWorkbookService
import com.example.core.ReportExportService
import com.example.core.stringsForLocale
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import com.example.model.AccountType
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.CartEntry
import com.example.model.EntryType
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTemplate
import com.example.model.LedgerEntry
import com.example.model.LoyaltyTier
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.ThreeWayMatchStatus
import com.example.model.safeEnum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetailModelsUnitTest {

    @Test
    fun `cart entry computes subtotal gst and total accurately`() {
        val product = Product(
            id = "p1",
            name = "Basmati Rice 5kg",
            costPrice = 400.0,
            sellingPrice = 500.0,
            gstPercent = 5.0,
            stockQty = 20.0,
            reorderLevel = 5.0
        )
        val entry = CartEntry(product = product, quantity = 3.0)
        assertEquals(1500.0, entry.lineSubtotal, 0.001)
        assertEquals(75.0, entry.lineGst, 0.001)
        assertEquals(1575.0, entry.lineTotal, 0.001)
    }

    @Test
    fun `product low stock reserved availability and margin calculations work`() {
        val low = Product(costPrice = 80.0, sellingPrice = 100.0, stockQty = 10.0, reservedQty = 5.0, reorderLevel = 5.0)
        assertEquals(5.0, low.availableQty, 0.001)
        assertTrue(low.isLowStock)
        assertEquals(20.0, low.marginPercent, 0.001)

        val healthy = low.copy(stockQty = 20.0, reservedQty = 2.0)
        assertFalse(healthy.isLowStock)
    }

    @Test
    fun `safeEnum falls back gracefully on unknown values`() {
        val resolved = safeEnum("NON_EXISTENT_TYPE", BusinessType.SUPERMARKET)
        assertEquals(BusinessType.SUPERMARKET, resolved)
        assertEquals(StaffRole.CASHIER, safeEnum("UNKNOWN_ROLE", StaffRole.CASHIER))
    }

    @Test
    fun `invoice parses line item maps safely`() {
        val invoice = Invoice(
            id = "inv1",
            invoiceNumber = "INV-1001",
            items = listOf(
                mapOf(
                    "productId" to "p1",
                    "name" to "Milk 1L",
                    "sku" to "SK1",
                    "qty" to 2L,
                    "unitPrice" to 70.0,
                    "gstPercent" to 5.0,
                    "lineTotal" to 147.0
                )
            )
        )
        val parsed = invoice.parsedItems()
        assertEquals(1, parsed.size)
        assertEquals("Milk 1L", parsed[0].name)
        assertEquals(2.0, parsed[0].qty, 0.001)
        assertEquals(147.0, parsed[0].lineTotal, 0.001)
    }

    @Test
    fun `loyalty tier thresholds scale monotonically`() {
        val spend = 22500.0
        val tier = LoyaltyTier.entries.lastOrNull { spend >= it.minSpend } ?: LoyaltyTier.BRONZE
        assertEquals(LoyaltyTier.GOLD, tier)
    }

    @Test
    fun `accounting summary computes statements and trial balance`() {
        val ledger = listOf(
            LedgerEntry(accountType = AccountType.CASH.name, entryType = EntryType.CREDIT.name, amount = 1000.0),
            LedgerEntry(accountType = AccountType.TAX_GST.name, entryType = EntryType.CREDIT.name, amount = 180.0),
            LedgerEntry(accountType = AccountType.EXPENSE.name, entryType = EntryType.DEBIT.name, amount = 400.0),
            LedgerEntry(accountType = AccountType.BANK.name, entryType = EntryType.DEBIT.name, amount = 780.0)
        )
        val invoices = listOf(
            Invoice(status = InvoiceStatus.PAID.name, subtotal = 1000.0, gstAmount = 180.0, totalAmount = 1180.0)
        )
        val summary = RetailDomainLogic.computeAccountingSummary(ledger, invoices)
        assertEquals(1000.0, summary.cashBalance, 0.001)
        assertEquals(180.0, summary.gstLiability, 0.001)
        assertEquals(400.0, summary.totalExpenses, 0.001)
        assertEquals(600.0, summary.netProfit, 0.001)
        assertEquals(summary.totalCredits, summary.totalDebits, 0.001)
    }

    @Test
    fun `three way match and inventory ageing bucket evaluation work`() {
        assertEquals(ThreeWayMatchStatus.PENDING, RetailDomainLogic.evaluateThreeWayMatch(5000.0, false, 5000.0))
        assertEquals(ThreeWayMatchStatus.MATCHED, RetailDomainLogic.evaluateThreeWayMatch(5000.0, true, 5000.5))
        assertEquals(ThreeWayMatchStatus.VARIANCE, RetailDomainLogic.evaluateThreeWayMatch(5000.0, true, 5200.0))

        assertEquals("0-30d", RetailDomainLogic.computeAgeBucket(15L))
        assertEquals("31-60d", RetailDomainLogic.computeAgeBucket(45L))
        assertEquals("61-90d", RetailDomainLogic.computeAgeBucket(75L))
        assertEquals("90+d", RetailDomainLogic.computeAgeBucket(120L))
    }

    @Test
    fun `localization dictionaries and utf8 bom csv export work`() {
        val en = stringsForLocale(AppLocale.ENGLISH)
        val ta = stringsForLocale(AppLocale.TAMIL)
        val hi = stringsForLocale(AppLocale.HINDI)
        assertTrue(en.navHome.isNotBlank() && ta.navHome.isNotBlank() && hi.navHome.isNotBlank())
        assertTrue(ta.payAndBill != en.payAndBill && hi.payAndBill != en.payAndBill)

        val csv = ReportExportService.buildUtf8BomCsv(
            headers = listOf("SKU", "Name"),
            rows = listOf(listOf("SK-1", "Basmati \"Royal\", 5kg"))
        )
        assertTrue(csv.startsWith("\uFEFFSKU,Name\n"))
        assertTrue(csv.contains("\"Basmati \"\"Royal\"\", 5kg\""))
    }

    @Test
    fun `skc code generation and excel xlsx workbook export with csv import round trip work`() {
        val skc = RetailDomainLogic.generateSkcCode("Dairy", "8901234567890", "SKU-MLK")
        assertEquals("SKC-DAI-567890", skc)

        val prod = Product(
            id = "p1",
            name = "A2 Milk 1L",
            sku = "SKU-MLK",
            barcode = "8901234567890",
            skcCode = skc,
            category = "Dairy",
            unit = "pcs",
            costPrice = 55.0,
            sellingPrice = 72.0,
            gstPercent = 5.0,
            stockQty = 30.0,
            reorderLevel = 10.0
        )
        val inv = Invoice(
            id = "i1",
            invoiceNumber = "INV-2026-01",
            status = InvoiceStatus.PAID.name,
            totalAmount = 144.0
        )
        val xlsxBytes = ExcelWorkbookService.buildXlsxBytes(null, listOf(prod), listOf(inv))
        assertTrue(xlsxBytes.isNotEmpty())

        val entryContents = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                entryContents[e.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                e = zip.nextEntry
            }
        }
        assertTrue(entryContents.containsKey("[Content_Types].xml"))
        assertTrue(entryContents.containsKey("xl/workbook.xml"))
        val sheet1 = entryContents["xl/worksheets/sheet1.xml"].orEmpty()
        assertTrue(sheet1.contains("SKC-DAI-567890"))
        assertTrue(sheet1.contains("A2 Milk 1L"))
        val sheet2 = entryContents["xl/worksheets/sheet2.xml"].orEmpty()
        assertTrue(sheet2.contains("INV-2026-01"))

        val csvInput = "SKC Code,SKU,Barcode,Product Name,Category,Unit,Cost Price,Selling Price,GST %,Stock Qty\n" +
            ",SKU-TEA,8909998887776,Masala Tea 250g,Beverages,pack,110,145,5,25\n"
        val imported = ExcelWorkbookService.parseSpreadsheetRows(
            ByteArrayInputStream(csvInput.toByteArray(Charsets.UTF_8)),
            isXlsx = false
        )
        assertEquals(1, imported.size)
        assertEquals("Masala Tea 250g", imported[0].name)
        assertEquals("SKC-BEV-887776", imported[0].skcCode)
        assertEquals(145.0, imported[0].sellingPrice, 0.001)
    }

    @Test
    fun `excel workbook sanitizes invalid sheet characters and parses currency formatted numbers`() {
        val trickyBiz = Business(id = "b1", name = "A/B: Store* [1]?")
        val prod = Product(id = "p1", name = "Olive Oil", sku = "SKU-OIL", barcode = "8901112223334", skcCode = "SKC-GRO-223334", sellingPrice = 599.0)
        val xlsxBytes = ExcelWorkbookService.buildXlsxBytes(trickyBiz, listOf(prod), emptyList())

        var workbookXml = ""
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (e.name == "xl/workbook.xml") {
                    workbookXml = zip.readBytes().toString(Charsets.UTF_8)
                    break
                }
                zip.closeEntry()
                e = zip.nextEntry
            }
        }
        assertTrue(workbookXml.contains("name=\""))
        assertFalse(workbookXml.contains("[1]"))
        assertFalse(workbookXml.contains("Store*"))

        val formattedCsv = "SKC Code,SKU,Barcode,Product Name,Category,Unit,Cost Price,Selling Price,GST %,Stock Qty\n" +
            ",SKU-OIL,8901112223334,Olive Oil,Grocery,ltr,\"₹950.00\",\"₹1,299.50\",\"18%\",12\n"
        val parsed = ExcelWorkbookService.parseSpreadsheetBytes(
            formattedCsv.toByteArray(Charsets.UTF_8),
            hintIsXlsx = true // intentionally hint true; magic-byte detector should auto-fall back to CSV
        )
        assertEquals(1, parsed.size)
        assertEquals(950.0, parsed[0].costPrice, 0.001)
        assertEquals(1299.5, parsed[0].sellingPrice, 0.001)
        assertEquals(18.0, parsed[0].gstPercent, 0.001)
        assertEquals(12.0, parsed[0].stockQty, 0.001)
    }

    @Test
    fun `retail go bill breakdown calculates item discount overall discount gst loyalty and roundoff`() {
        val prod1 = Product(id = "p1", name = "Coffee", sellingPrice = 250.0, gstPercent = 5.0)
        val prod2 = Product(id = "p2", name = "Oil", sellingPrice = 301.20, gstPercent = 18.0)
        val cart = listOf(
            CartEntry(product = prod1, quantity = 2.0, itemDiscount = 50.0), // taxable 450, gst 22.5
            CartEntry(product = prod2, quantity = 1.0, itemDiscount = 0.0)   // taxable 301.20, gst 54.216
        )
        val breakdown = RetailDomainLogic.calculateBillBreakdown(
            cart = cart,
            overallDiscount = 20.0,
            redeemPoints = 10L,
            loyaltyPointValue = 1.0,
            roundOffEnabled = true
        )
        assertEquals(801.20, breakdown.subtotal, 0.01)
        assertEquals(50.0, breakdown.itemDiscountTotal, 0.01)
        assertEquals(20.0, breakdown.overallDiscount, 0.01)
        assertEquals(10.0, breakdown.loyaltyDiscount, 0.01)
        assertEquals(80.0, breakdown.totalDiscount, 0.01)
        assertEquals(76.716, breakdown.gstTotal, 0.01)
        assertEquals(798.0, breakdown.grandTotal, 0.01)
        assertEquals(0.084, breakdown.roundOffAmount, 0.01)
    }

    @Test
    fun `loyalty points earn rule and template legacy mapping work cleanly`() {
        assertEquals(0L, RetailDomainLogic.calculateEarnedLoyaltyPoints(1250.0, 100.0, hasCustomer = false))
        assertEquals(12L, RetailDomainLogic.calculateEarnedLoyaltyPoints(1250.0, 100.0, hasCustomer = true))
        assertEquals(25L, RetailDomainLogic.calculateEarnedLoyaltyPoints(1250.0, 50.0, hasCustomer = true))

        assertEquals(InvoiceTemplate.PREMIUM_GREEN_ORANGE, Business(invoiceTemplate = "CLASSIC").templateEnum())
        assertEquals(InvoiceTemplate.MODERN_MINIMAL, Business(invoiceTemplate = "MODERN_GST").templateEnum())
        assertEquals(InvoiceTemplate.THERMAL_COMPACT, Business(invoiceTemplate = "THERMAL_COMPACT").templateEnum())
    }

    @Test
    fun `whatsapp and sms templates substitute all customer bill and loyalty placeholders`() {
        val biz = Business(
            name = "SANTRIX Flagship",
            phone = "+91 9876543210"
        )
        val waText = CustomerMessagingService.buildWhatsAppBillMessage(
            business = biz,
            customerName = "Ananya",
            billNumber = "INV-9001",
            billDateEpochMs = 1766000000000L,
            totalAmount = 1250.0,
            paymentMethod = "UPI",
            pointsEarned = 12L,
            previousPoints = 80L,
            totalPoints = 92L
        )
        assertTrue(waText.contains("Dear Ananya"))
        assertTrue(waText.contains("SANTRIX Flagship"))
        assertTrue(waText.contains("INV-9001"))
        assertTrue(waText.contains("1250.00"))
        assertTrue(waText.contains("UPI"))
        assertTrue(waText.contains("12 Points"))
        assertTrue(waText.contains("80 Points"))
        assertTrue(waText.contains("92 Points"))
        assertTrue(waText.contains("+91 9876543210"))
        assertFalse(waText.contains("{{"))

        val smsText = CustomerMessagingService.buildSmsBillMessage(
            business = biz,
            customerName = "Ananya",
            billNumber = "INV-9001",
            billDateEpochMs = 1766000000000L,
            totalAmount = 1250.0,
            paymentMethod = "UPI",
            pointsEarned = 12L,
            previousPoints = 80L,
            totalPoints = 92L
        )
        assertTrue(smsText.contains("INV-9001"))
        assertTrue(smsText.contains("+12"))
        assertTrue(smsText.contains("Bal 92 pts"))
        assertFalse(smsText.contains("{{"))
    }

    @Test
    fun `business default upi qr and upi payment uri builder work accurately`() {
        val defaultBiz = Business(name = "SANTRIX")
        assertEquals("sivacreation6-3@oksbi", defaultBiz.effectiveUpiId())
        assertEquals("Siva Sakthi", defaultBiz.effectiveUpiPayeeName())

        val blankBiz = Business(upiId = "", upiPayeeName = "")
        assertEquals("sivacreation6-3@oksbi", blankBiz.effectiveUpiId())
        assertEquals("Siva Sakthi", blankBiz.effectiveUpiPayeeName())

        val customBiz = Business(upiId = "myshop@okaxis", upiPayeeName = "Fresh Mart")
        assertEquals("myshop@okaxis", customBiz.effectiveUpiId())
        assertEquals("Fresh Mart", customBiz.effectiveUpiPayeeName())

        val uri = RetailDomainLogic.buildUpiPaymentUri(
            upiId = defaultBiz.effectiveUpiId(),
            payeeName = defaultBiz.effectiveUpiPayeeName(),
            amount = 1250.5,
            note = "INV 9001"
        )
        assertTrue(uri.startsWith("upi://pay?"))
        assertTrue(uri.contains("pa=sivacreation6-3%40oksbi"))
        assertTrue(uri.contains("pn=Siva%20Sakthi"))
        assertTrue(uri.contains("cu=INR"))
        assertTrue(uri.contains("am=1250.50"))
        assertTrue(uri.contains("tn=INV%209001"))
    }

    @Test
    fun `online storefront code cart totals and fulfillment status progression work`() {
        val code = RetailDomainLogic.generateStoreShareCode("Fresh Mart", "biz_99ab")
        assertEquals("RG-FRES-99AB", code)

        val p1 = com.example.model.StorefrontProduct(
            id = "p1",
            name = "Basmati Rice 5kg",
            sellingPrice = 500.0,
            gstPercent = 5.0,
            availableQty = 10.0
        )
        val p2 = com.example.model.StorefrontProduct(
            id = "p2",
            name = "Earbuds",
            sellingPrice = 1000.0,
            gstPercent = 18.0,
            availableQty = 3.0
        )
        val cart = listOf(
            com.example.model.CustomerCartItem(p1, qty = 2.0), // 1000 + 50 GST = 1050
            com.example.model.CustomerCartItem(p2, qty = 1.0)  // 1000 + 180 GST = 1180
        )
        val totals = RetailDomainLogic.calculateOnlineOrderTotals(cart, deliveryFee = 40.0)
        assertEquals(2000.0, totals.subtotal, 0.001)
        assertEquals(230.0, totals.gstAmount, 0.001)
        assertEquals(40.0, totals.deliveryFee, 0.001)
        assertEquals(2270.0, totals.totalAmount, 0.001)

        assertEquals(com.example.model.FulfillmentStatus.PACKED, RetailDomainLogic.nextOnlineOrderStatus(com.example.model.FulfillmentStatus.PENDING))
        assertEquals(com.example.model.FulfillmentStatus.SHIPPED, RetailDomainLogic.nextOnlineOrderStatus(com.example.model.FulfillmentStatus.PACKED))
        assertEquals(com.example.model.FulfillmentStatus.DELIVERED, RetailDomainLogic.nextOnlineOrderStatus(com.example.model.FulfillmentStatus.SHIPPED))
        assertEquals(null, RetailDomainLogic.nextOnlineOrderStatus(com.example.model.FulfillmentStatus.DELIVERED))
    }

    @Test
    fun `marketplace filtering sorting and multi-store cart grouping work cleanly`() {
        val storeA = com.example.model.PublicStorefront(id = "sA", storeName = "Alpha Mart", storeCode = "RG-ALPH-01")
        val storeB = com.example.model.PublicStorefront(id = "sB", storeName = "Beta Electronics", storeCode = "RG-BETA-02")
        val p1 = com.example.model.StorefrontProduct(id = "p1", storeId = "sA", name = "Organic Apple 1kg", category = "Fruits", sellingPrice = 180.0, availableQty = 12.0)
        val p2 = com.example.model.StorefrontProduct(id = "p2", storeId = "sB", name = "USB-C Cable", category = "Electronics", sellingPrice = 299.0, availableQty = 0.0)
        val p3 = com.example.model.StorefrontProduct(id = "p3", storeId = "sB", name = "Wireless Mouse", category = "Electronics", sellingPrice = 699.0, availableQty = 5.0)

        val l1 = com.example.model.MarketplaceListing(p1, storeA)
        val l2 = com.example.model.MarketplaceListing(p2, storeB)
        val l3 = com.example.model.MarketplaceListing(p3, storeB)
        val all = listOf(l1, l2, l3)

        val filteredStoreB = RetailDomainLogic.filterMarketplaceListings(
            listings = all,
            selectedStoreId = "sB",
            selectedCategory = "All",
            searchQuery = "mouse"
        )
        assertEquals(1, filteredStoreB.size)
        assertEquals("Wireless Mouse", filteredStoreB[0].product.name)

        val wishFiltered = RetailDomainLogic.filterMarketplaceListings(
            listings = all,
            selectedStoreId = null,
            selectedCategory = "All",
            searchQuery = "",
            onlyWishlist = true,
            wishlistKeys = setOf(l1.uniqueKey)
        )
        assertEquals(listOf(l1), wishFiltered)

        val lowToHigh = RetailDomainLogic.sortMarketplaceListings(all, com.example.model.MarketplaceSort.PRICE_LOW_HIGH)
        assertEquals(listOf("Organic Apple 1kg", "USB-C Cable", "Wireless Mouse"), lowToHigh.map { it.product.name })

        val highToLow = RetailDomainLogic.sortMarketplaceListings(all, com.example.model.MarketplaceSort.PRICE_HIGH_LOW)
        assertEquals(listOf("Wireless Mouse", "USB-C Cable", "Organic Apple 1kg"), highToLow.map { it.product.name })

        val grouped = RetailDomainLogic.groupCartByStore(
            listOf(
                com.example.model.MarketplaceCartItem(storeA, p1, 2.0),
                com.example.model.MarketplaceCartItem(storeB, p3, 1.0)
            )
        )
        assertEquals(2, grouped.size)
        assertEquals("sA", grouped[0].first.id)
        assertEquals("sB", grouped[1].first.id)
    }

    @Test
    fun `fractional weight quantities and roundOff disabled calculations remain accurate`() {
        val saffron = Product(id = "p_saffron", name = "Basmati Loose", sellingPrice = 120.0, gstPercent = 5.0)
        val entry = CartEntry(product = saffron, quantity = 0.5, itemDiscount = 0.0)
        assertEquals(60.0, entry.lineSubtotal, 0.001)
        assertEquals(3.0, entry.lineGst, 0.001)
        assertEquals(63.0, entry.lineTotal, 0.001)

        val breakdown = RetailDomainLogic.calculateBillBreakdown(
            cart = listOf(entry),
            overallDiscount = 100.0, // exceeds subtotal 60.0; should clamp cleanly to avoid negative total
            redeemPoints = 50L,
            loyaltyPointValue = 1.0,
            roundOffEnabled = false
        )
        assertEquals(0.0, breakdown.grandTotal, 0.001)
        assertEquals(0.0, breakdown.roundOffAmount, 0.001)

        val sfProd = com.example.model.StorefrontProduct(
            id = "p_saffron",
            name = "Basmati Loose",
            sellingPrice = 120.0,
            gstPercent = 5.0,
            weightBased = true,
            availableQty = 0.75
        )
        val onlineTotals = RetailDomainLogic.calculateOnlineOrderTotals(
            items = listOf(com.example.model.CustomerCartItem(sfProd, qty = 0.5)),
            deliveryFee = 20.0
        )
        assertEquals(60.0, onlineTotals.subtotal, 0.001)
        assertEquals(3.0, onlineTotals.gstAmount, 0.001)
        assertEquals(83.0, onlineTotals.totalAmount, 0.001)
    }

    @Test
    fun `automatic sms gateway validates endpoints and order status messages`() {
        assertTrue(CustomerMessagingService.isValidRelayEndpoint("https://api.retailgo.app/sms/send"))
        assertTrue(CustomerMessagingService.isValidRelayEndpoint("http://10.0.2.2:8080/sms"))
        assertFalse(CustomerMessagingService.isValidRelayEndpoint(""))
        assertFalse(CustomerMessagingService.isValidRelayEndpoint("ftp://sms.example.com"))
        assertFalse(CustomerMessagingService.isValidRelayEndpoint("https://"))

        val failedHttp = CustomerMessagingService.parseRelayResponse(401, "Unauthorized")
        assertEquals(com.example.model.MessageDeliveryStatus.FAILED, failedHttp.status)

        val orderSms = CustomerMessagingService.buildOnlineOrderSmsMessage(
            business = Business(name = "Siva Supermarket", phone = "9876543210"),
            customerName = "Karthik",
            orderNumber = "ONL-204",
            statusLabel = "Shipped / Out for Delivery",
            totalAmount = 845.5,
            paymentMethodLabel = "UPI"
        )
        assertTrue(orderSms.contains("Karthik"))
        assertTrue(orderSms.contains("Siva Supermarket"))
        assertTrue(orderSms.contains("ONL-204"))
        assertTrue(orderSms.contains("845.50"))
        assertTrue(orderSms.contains("Shipped"))
    }

    @Test
    fun `live barcode matching bridges upc and ean codes, avoids partial serial hits, and enforces cooldown`() {
        val soda = Product(id = "p1", name = "Cola 500ml", sku = "SKU-COL", barcode = "0054490000099", skcCode = "SKC-BEV-000099")
        val phone = Product(id = "p2", name = "Phone X", sku = "SKU-PHX", barcode = "8901112223334", serialNumbers = "SN-1001, SN-2002;SN-3003")
        val catalog = listOf(soda, phone)

        // UPC-A (12 digits) matches EAN-13 with leading 0
        assertEquals("p1", RetailDomainLogic.matchProductByScannedCode(catalog, "054490000099")?.id)
        // Whitespace / newline stripped from Code-128 / QR scans
        assertEquals("p1", RetailDomainLogic.matchProductByScannedCode(catalog, "  skc-bev-000099\n")?.id)
        // Exact serial token matches, partial substring does NOT false-match
        assertEquals("p2", RetailDomainLogic.matchProductByScannedCode(catalog, "sn-2002")?.id)
        assertEquals(null, RetailDomainLogic.matchProductByScannedCode(catalog, "200"))

        // Continuous scan cooldown gate
        assertTrue(RetailDomainLogic.shouldAcceptContinuousScan("8901112223334", null, 0L, 1000L))
        assertFalse(RetailDomainLogic.shouldAcceptContinuousScan("8901112223334", "8901112223334", 1000L, 1800L))
        assertTrue(RetailDomainLogic.shouldAcceptContinuousScan("8901112223334", "8901112223334", 1000L, 2500L))
        // Different barcode switches rapidly after brief 350ms gap
        assertFalse(RetailDomainLogic.shouldAcceptContinuousScan("054490000099", "8901112223334", 1000L, 1200L))
        assertTrue(RetailDomainLogic.shouldAcceptContinuousScan("054490000099", "8901112223334", 1000L, 1400L))
    }
}




