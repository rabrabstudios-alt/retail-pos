package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.Business
import com.example.model.ImportedProductRow
import com.example.model.Invoice
import com.example.model.Product
import com.example.model.RetailDomainLogic
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin Office Open XML (.xlsx) workbook generator and parser plus CSV fallback,
 * enabling zero-permission Android SAF device storage and FileProvider sharing of SKC inventory & bills.
 */
object ExcelWorkbookService {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private sealed interface CellVal {
        data class Text(val value: String, val bold: Boolean = false) : CellVal
        data class Num(val value: Double, val bold: Boolean = false) : CellVal
    }

    fun buildXlsxBytes(
        business: Business?,
        products: List<Product>,
        invoices: List<Invoice>
    ): ByteArray {
        val productHeaders = listOf(
            "SKC Code", "SKU", "Barcode", "Product Name", "Category", "Unit",
            "Variant", "Cost Price", "Selling Price", "GST %", "Stock Qty",
            "Reserved Qty", "Reorder Level", "Bin Location", "Batch Number"
        )
        val productRows = buildList<List<CellVal>> {
            add(productHeaders.map { CellVal.Text(it, bold = true) })
            products.forEach { p ->
                val skc = p.skcCode.ifBlank {
                    RetailDomainLogic.generateSkcCode(p.category, p.barcode, p.sku)
                }
                add(
                    listOf(
                        CellVal.Text(skc),
                        CellVal.Text(p.sku),
                        CellVal.Text(p.barcode),
                        CellVal.Text(p.name),
                        CellVal.Text(p.category),
                        CellVal.Text(p.unit),
                        CellVal.Text(p.variantLabel),
                        CellVal.Num(p.costPrice),
                        CellVal.Num(p.sellingPrice),
                        CellVal.Num(p.gstPercent),
                        CellVal.Num(p.stockQty),
                        CellVal.Num(p.reservedQty),
                        CellVal.Num(p.reorderLevel),
                        CellVal.Text(p.binLocation),
                        CellVal.Text(p.batchNumber)
                    )
                )
            }
        }

        val invoiceHeaders = listOf(
            "Invoice No", "Doc Kind", "Status", "Counter", "Customer",
            "Payment Method", "Subtotal", "GST", "Discount", "Total", "Items Summary"
        )
        val invoiceRows = buildList<List<CellVal>> {
            add(invoiceHeaders.map { CellVal.Text(it, bold = true) })
            invoices.forEach { inv ->
                add(
                    listOf(
                        CellVal.Text(inv.invoiceNumber),
                        CellVal.Text(inv.docKind),
                        CellVal.Text(inv.status),
                        CellVal.Text(inv.counterName),
                        CellVal.Text(inv.customerName.ifBlank { "Walk-in" }),
                        CellVal.Text(inv.paymentMethod),
                        CellVal.Num(inv.subtotal),
                        CellVal.Num(inv.gstAmount),
                        CellVal.Num(inv.discountAmount),
                        CellVal.Num(inv.totalAmount),
                        CellVal.Text(inv.itemSummary)
                    )
                )
            }
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun putEntry(path: String, xml: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            putEntry("[Content_Types].xml", contentTypesXml())
            putEntry("_rels/.rels", rootRelsXml())
            putEntry("xl/workbook.xml", workbookXml(business?.name ?: "SANTRIX"))
            putEntry("xl/_rels/workbook.xml.rels", workbookRelsXml())
            putEntry("xl/styles.xml", stylesXml())
            putEntry("xl/worksheets/sheet1.xml", worksheetXml(productRows))
            putEntry("xl/worksheets/sheet2.xml", worksheetXml(invoiceRows))
        }
        return baos.toByteArray()
    }

    fun writeXlsxToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Unable to open destination file stream")
    }

    fun shareXlsxFile(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        chooserTitle: String
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_XLSX
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        file
    }

    fun defaultWorkbookFilename(businessName: String?): String {
        val safeBiz = (businessName ?: "santrix")
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(20)
            .ifBlank { "santrix" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "${safeBiz}_skc_inventory_$stamp.xlsx"
    }

    private fun hasZipSignature(bytes: ByteArray): Boolean =
        bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    fun parseSpreadsheetBytes(bytes: ByteArray, hintIsXlsx: Boolean = false): List<ImportedProductRow> {
        val isZip = if (bytes.isEmpty()) hintIsXlsx else hasZipSignature(bytes)
        return parseSpreadsheetRows(ByteArrayInputStream(bytes), isXlsx = isZip)
    }

    fun parseSpreadsheetRows(inputStream: InputStream, isXlsx: Boolean): List<ImportedProductRow> {
        val bytes = inputStream.readBytes()
        val detectedXlsx = if (bytes.size >= 2) hasZipSignature(bytes) else isXlsx
        val rawGrid: List<List<String>> = if (detectedXlsx) {
            parseXlsxGrid(ByteArrayInputStream(bytes))
        } else {
            parseCsvGrid(bytes.toString(Charsets.UTF_8))
        }
        if (rawGrid.isEmpty()) return emptyList()

        val headerRow = rawGrid.first().map { normalizeHeader(it) }
        val hasHeaders = headerRow.any {
            it.contains("name") || it.contains("product") || it.contains("barcode") ||
                it.contains("skc") || it.contains("sku")
        }
        val dataRows = if (hasHeaders) rawGrid.drop(1) else rawGrid

        fun findCol(vararg candidates: String): Int {
            if (!hasHeaders) return -1
            for (cand in candidates) {
                val exact = headerRow.indexOfFirst { it == cand }
                if (exact >= 0) return exact
            }
            for (cand in candidates) {
                val partial = headerRow.indexOfFirst { it.contains(cand) }
                if (partial >= 0) return partial
            }
            return -1
        }

        val skcIdx = findCol("skc code", "skccode", "skc")
        val skuIdx = findCol("sku", "item code")
        val barcodeIdx = findCol("barcode", "ean", "upc", "gtin")
        val nameIdx = findCol("product name", "name", "product", "title", "item")
        val catIdx = findCol("category", "dept", "group")
        val unitIdx = findCol("unit", "uom")
        val costIdx = findCol("cost price", "costprice", "cost", "purchase price")
        val sellIdx = findCol("selling price", "sellingprice", "price", "mrp", "rate")
        val gstIdx = findCol("gst %", "gst%", "gst", "tax", "tax%")
        val stockIdx = findCol("stock qty", "stockqty", "stock", "qty", "quantity")
        val reorderIdx = findCol("reorder level", "reorderlevel", "reorder", "min stock")
        val binIdx = findCol("bin location", "binlocation", "bin", "rack")
        val batchIdx = findCol("batch number", "batchnumber", "batch")

        return dataRows.mapIndexedNotNull { rowIndex, row ->
            fun cellAt(idx: Int, fallbackIdx: Int): String {
                val resolved = if (hasHeaders) idx else fallbackIdx
                return if (resolved in row.indices) row[resolved].trim() else ""
            }

            val name = cellAt(nameIdx, 3).ifBlank {
                if (!hasHeaders && row.isNotEmpty()) row[0].trim() else ""
            }
            if (name.isBlank()) return@mapIndexedNotNull null

            val category = cellAt(catIdx, 4).ifBlank { "General" }
            val rawBarcode = cellAt(barcodeIdx, 2)
            val rawSku = cellAt(skuIdx, 1)
            val barcode = rawBarcode.ifBlank {
                rawSku.ifBlank { "890${100000 + rowIndex}" }
            }.take(40)
            val sku = rawSku.ifBlank {
                "SKU-${barcode.takeLast(6).uppercase()}"
            }.take(40)
            val rawSkc = cellAt(skcIdx, 0)
            val skcCode = rawSkc.ifBlank {
                RetailDomainLogic.generateSkcCode(category, barcode, sku)
            }.take(60)
            val sell = parseCleanNumber(cellAt(sellIdx, 8))?.coerceAtLeast(0.0) ?: 0.0
            val cost = parseCleanNumber(cellAt(costIdx, 7))?.coerceAtLeast(0.0) ?: (sell * 0.78)
            val gst = parseCleanNumber(cellAt(gstIdx, 9))?.coerceIn(0.0, 40.0) ?: 5.0
            val stock = parseCleanNumber(cellAt(stockIdx, 10))?.coerceAtLeast(0.0) ?: 0.0
            val reorder = parseCleanNumber(cellAt(reorderIdx, 12))?.coerceAtLeast(0.0) ?: 10.0

            ImportedProductRow(
                name = name.take(120),
                sku = sku,
                barcode = barcode,
                skcCode = skcCode,
                category = category.take(50),
                unit = cellAt(unitIdx, 5).ifBlank { "pcs" }.take(20),
                costPrice = cost,
                sellingPrice = sell,
                gstPercent = gst,
                stockQty = stock,
                reorderLevel = reorder,
                binLocation = cellAt(binIdx, 13).take(40),
                batchNumber = cellAt(batchIdx, 14).take(40)
            )
        }
    }

    private fun parseCleanNumber(raw: String): Double? {
        val cleaned = raw.trim()
            .replace(Regex("[₹$€£,%\\s]"), "")
        return cleaned.toDoubleOrNull()
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")

    private fun parseXlsxGrid(inputStream: InputStream): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") }?.value
            ?: return emptyList()
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "t" -> inT = false
                        "si" -> {
                            result.add(current.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var cellColIdx = -1
        var cellType = ""
        var inValue = false
        var inInlineT = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            cellColIdx = if (ref != null) colIndexFromRef(ref) else (currentRow?.size ?: 0)
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            textBuf.clear()
                        }
                        "v" -> inValue = true
                        "t" -> inInlineT = true
                    }
                }
                XmlPullParser.TEXT -> if (inValue || inInlineT) textBuf.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "v" -> inValue = false
                        "t" -> inInlineT = false
                        "c" -> {
                            val row = currentRow
                            if (row != null && cellColIdx >= 0) {
                                while (row.size <= cellColIdx) row.add("")
                                val rawText = textBuf.toString()
                                val resolved = when (cellType) {
                                    "s" -> rawText.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                    else -> rawText
                                }
                                row[cellColIdx] = resolved
                            }
                            cellColIdx = -1
                        }
                        "row" -> {
                            val row = currentRow
                            if (row != null && row.any { it.isNotBlank() }) {
                                rows.add(row)
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colIndexFromRef(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun parseCsvGrid(text: String): List<List<String>> {
        val cleaned = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < cleaned.length && cleaned[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                }
                ch == '\r' -> Unit
                ch == '\n' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun worksheetXml(rows: List<List<CellVal>>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetData>")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            sb.append("<row r=\"").append(rowNum).append("\">")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colName(cIdx)}$rowNum"
                when (cell) {
                    is CellVal.Text -> {
                        val styleAttr = if (cell.bold) " s=\"1\"" else ""
                        sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"").append(styleAttr).append(">")
                        sb.append("<is><t xml:space=\"preserve\">").append(escapeXml(cell.value)).append("</t></is></c>")
                    }
                    is CellVal.Num -> {
                        val formatted = if (cell.value.isFinite()) cell.value.toString() else "0"
                        sb.append("<c r=\"").append(ref).append("\" t=\"n\"><v>").append(formatted).append("</v></c>")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> if (ch.code >= 0x20) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(businessName: String): String {
        val cleanSheetPrefix = businessName
            .replace(Regex("[\\\\/?*\\[\\]:]"), "")
            .trim()
            .take(18)
            .ifBlank { "SANTRIX" }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(cleanSheetPrefix)}_SKC_Stock" sheetId="1" r:id="rId1"/>
    <sheet name="Transactions_Invoices" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""
    }

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
}
