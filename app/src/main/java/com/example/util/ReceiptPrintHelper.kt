package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.InvoiceEntity
import com.example.data.InvoiceLineEntity
import com.example.data.InvoiceTypes
import com.example.data.PartyEntity
import com.example.data.PayTypes
import com.example.data.SettingsEntity
import com.example.data.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class PairedPrinter(val name: String, val address: String)

/**
 * Thermal receipt & ledger statement rendering/printing helper supporting:
 * 1) 58mm (384px) & 80mm (576px) Arabic-shaped Canvas Bitmaps (crystal clear, zero garbled text)
 * 2) Android PrintManager (system PDF / Wi-Fi / USB / print service plugins)
 * 3) Share as high-res PNG or plain Arabic text
 * 4) Direct Bluetooth SPP ESC/POS raster printing (GS v 0) with proper paper cut/stop feed
 */
object ReceiptPrintHelper {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun typeLabel(type: String): String = when (type) {
        InvoiceTypes.SALE -> "فاتورة بيع"
        InvoiceTypes.PURCHASE -> "فاتورة شراء"
        else -> "فاتورة حرة"
    }

    fun payLabel(payType: String): String = when (payType) {
        PayTypes.CASH -> "نقدي"
        PayTypes.CREDIT -> "آجل"
        else -> "دفعة جزئية"
    }

    fun buildPlainTextReceipt(
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: SettingsEntity
    ): String {
        val sb = StringBuilder()
        sb.appendLine(settings.storeName.ifBlank { "بقالة العزي" })
        if (settings.storePhone.isNotBlank()) sb.appendLine("هاتف: ${Formatters.toEnDigits(settings.storePhone)}")
        if (settings.storeAddress.isNotBlank()) sb.appendLine(settings.storeAddress)
        sb.appendLine("----------------------------")
        sb.appendLine("${typeLabel(inv.type)} #${Formatters.toEnDigits(inv.number)}")
        sb.appendLine("التاريخ: ${inv.date} | الدفع: ${payLabel(inv.payType)}")
        if (inv.partyName.isNotBlank()) sb.appendLine("الطرف: ${inv.partyName}")
        sb.appendLine("----------------------------")
        for (l in lines) {
            val unit = if (l.unitLabel.isNotBlank()) " (${l.unitLabel})" else ""
            sb.appendLine("${l.name}$unit")
            sb.appendLine("  ${Formatters.fmtQty(l.qty)} × ${Formatters.fmt(l.price)} = ${Formatters.fmt(l.total)}")
        }
        sb.appendLine("----------------------------")
        sb.appendLine("المجموع: ${Formatters.fmt(inv.subtotal)}")
        if (inv.discount > 0) sb.appendLine("الخصم: ${Formatters.fmt(inv.discount)}")
        sb.appendLine("الصافي: ${Formatters.fmt(inv.total)} ${settings.currency}")
        sb.appendLine("المدفوع: ${Formatters.fmt(inv.paid)} ${settings.currency}")
        if (inv.remaining > 0) sb.appendLine("المتبقي: ${Formatters.fmt(inv.remaining)} ${settings.currency}")
        if (settings.footerText.isNotBlank()) {
            sb.appendLine("----------------------------")
            sb.appendLine(settings.footerText)
        }
        return sb.toString()
    }

    data class StatementRow(val tx: TransactionEntity, val balanceAfter: Double)

    /**
     * Computes chronological running balances ending at the party's exact current balance.
     * Returns pair of (openingBalance, chronologicalRowsOldestFirst).
     */
    fun computeStatementRows(
        party: PartyEntity,
        txs: List<TransactionEntity>
    ): Pair<Double, List<StatementRow>> {
        val chronological = txs.sortedWith(compareBy<TransactionEntity> { it.date }.thenBy { it.createdAt })
        val txSum = chronological.sumOf { it.amount }
        val openingBalance = Formatters.round2(party.balance - txSum)
        var running = openingBalance
        val rows = chronological.map { tx ->
            running = Formatters.round2(running + tx.amount)
            StatementRow(tx = tx, balanceAfter = running)
        }
        return openingBalance to rows
    }

    fun buildStatementText(
        party: PartyEntity,
        txs: List<TransactionEntity>,
        settings: SettingsEntity
    ): String {
        val (opening, rows) = computeStatementRows(party, txs)
        val sb = StringBuilder()
        sb.appendLine(settings.storeName.ifBlank { "بقالة العزي" })
        sb.appendLine("كشف حساب: ${party.name}")
        if (party.phone.isNotBlank()) sb.appendLine("هاتف: ${Formatters.toEnDigits(party.phone)}")
        sb.appendLine("التاريخ: ${Formatters.todayDisplayAr()}")
        sb.appendLine("----------------------------")
        sb.appendLine("الرصيد الافتتاحي قبل الحركات: ${Formatters.fmt(opening)} ${settings.currency}")
        for (row in rows) {
            val t = row.tx
            val sign = if (t.amount >= 0) "+" else ""
            sb.appendLine("${t.date} | ${t.note}: $sign${Formatters.fmt(t.amount)} | الرصيد: ${Formatters.fmt(row.balanceAfter)}")
        }
        sb.appendLine("----------------------------")
        sb.appendLine("الرصيد الحالي: ${Formatters.fmt(party.balance)} ${settings.currency}")
        return sb.toString()
    }

    /** Renders a sharp Arabic-shaped thermal receipt bitmap at exact 58mm (384px) or 80mm (576px) width. */
    fun renderReceiptBitmap(
        context: Context,
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: SettingsEntity,
        paperWidth: String
    ): Bitmap {
        val widthPx = if (paperWidth == "58mm") 384 else 576
        val pad = if (paperWidth == "58mm") 8f else 12f
        val contentW = (widthPx - pad * 2).toInt()
        val scale = if (paperWidth == "58mm") 0.88f else 1.05f

        val arabicFont = ResourcesCompat.getFont(context, R.font.amiri) ?: Typeface.DEFAULT
        val numFont = ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; typeface = Typeface.create(arabicFont, Typeface.BOLD)
            textSize = 26f * scale
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; typeface = Typeface.create(arabicFont, Typeface.BOLD)
            textSize = 18f * scale
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; typeface = arabicFont
            textSize = 17f * scale
        }
        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; typeface = Typeface.create(numFont, Typeface.BOLD)
            textSize = 16f * scale
        }
        val linePaint = Paint().apply {
            color = Color.BLACK; strokeWidth = 2f; style = Paint.Style.STROKE
        }
        val dashedPaint = Paint().apply {
            color = Color.BLACK; strokeWidth = 1.5f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
        }

        // First pass: measure total required height dynamically so there is zero wasted paper feed
        var estimatedH = 60f
        fun measureTextH(text: String, paint: TextPaint, w: Int = contentW): Int {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, w.coerceAtLeast(20))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.05f)
                .build().height
        }
        estimatedH += measureTextH(settings.storeName.ifBlank { "بقالة العزي" }, titlePaint)
        if (settings.storePhone.isNotBlank()) estimatedH += measureTextH(settings.storePhone, numPaint)
        if (settings.storeAddress.isNotBlank()) estimatedH += measureTextH(settings.storeAddress, bodyPaint)
        estimatedH += 95f
        if (inv.partyName.isNotBlank()) estimatedH += 30f
        val nameColW = (contentW * 0.44f).toInt()
        for (l in lines) {
            val label = l.name + if (l.unitLabel.isNotBlank()) " (${l.unitLabel})" else ""
            estimatedH += measureTextH(label, bodyPaint, nameColW).coerceAtLeast(28) + 8f
        }
        estimatedH += 160f + if (inv.discount > 0) 30f else 0f + if (inv.remaining > 0) 32f else 0f
        if (settings.footerText.isNotBlank()) estimatedH += 50f

        val bmp = Bitmap.createBitmap(widthPx, estimatedH.toInt().coerceAtLeast(220), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        var y = pad

        fun drawRtl(text: String, paint: TextPaint, x: Float, w: Int, align: Layout.Alignment) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, w.coerceAtLeast(20))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.05f)
                .build()
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height.toFloat()
        }

        fun drawRow(rightText: String, leftText: String, rightP: TextPaint, leftP: TextPaint) {
            val halfW = contentW / 2
            val rL = StaticLayout.Builder.obtain(rightText, 0, rightText.length, rightP, halfW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL).build()
            val lL = StaticLayout.Builder.obtain(leftText, 0, leftText.length, leftP, halfW)
                .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
                .setTextDirection(TextDirectionHeuristics.LTR).build()
            canvas.save(); canvas.translate(pad + halfW, y); rL.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(pad, y); lL.draw(canvas); canvas.restore()
            y += maxOf(rL.height, lL.height).toFloat() + 3f
        }

        // Header
        drawRtl(settings.storeName.ifBlank { "بقالة العزي" }, titlePaint, pad, contentW, Layout.Alignment.ALIGN_CENTER)
        if (settings.storePhone.isNotBlank()) {
            drawRtl(Formatters.toEnDigits(settings.storePhone), numPaint, pad, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        if (settings.storeAddress.isNotBlank()) {
            drawRtl(settings.storeAddress, bodyPaint, pad, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        drawRtl("${typeLabel(inv.type)} # ${Formatters.toEnDigits(inv.number)}", boldPaint, pad, contentW, Layout.Alignment.ALIGN_CENTER)
        y += 4f
        canvas.drawLine(pad, y, widthPx - pad, y, dashedPaint); y += 6f

        drawRow("التاريخ: ${inv.date}", "الدفع: ${payLabel(inv.payType)}", bodyPaint, bodyPaint)
        if (inv.partyName.isNotBlank()) {
            drawRtl("الاسم: ${inv.partyName}", boldPaint, pad, contentW, Layout.Alignment.ALIGN_NORMAL)
        }
        y += 3f
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint); y += 4f

        // Table Header
        val qtyColW = (contentW * 0.14f).toInt()
        val priceColW = (contentW * 0.18f).toInt()
        val totalColW = contentW - nameColW - qtyColW - priceColW
        val totalX = pad
        val priceX = totalX + totalColW
        val qtyX = priceX + priceColW
        val nameX = qtyX + qtyColW

        fun drawCell(text: String, x: Float, w: Int, paint: TextPaint, align: Layout.Alignment, rtl: Boolean): Int {
            val l = StaticLayout.Builder.obtain(text, 0, text.length, paint, w.coerceAtLeast(16))
                .setAlignment(align)
                .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                .build()
            canvas.save(); canvas.translate(x, y); l.draw(canvas); canvas.restore()
            return l.height
        }

        val hH = maxOf(
            drawCell("الصنف", nameX, nameColW, boldPaint, Layout.Alignment.ALIGN_NORMAL, true),
            drawCell("ك", qtyX, qtyColW, boldPaint, Layout.Alignment.ALIGN_CENTER, true),
            drawCell("س", priceX, priceColW, boldPaint, Layout.Alignment.ALIGN_CENTER, true),
            drawCell("إجمالي", totalX, totalColW, boldPaint, Layout.Alignment.ALIGN_NORMAL, true)
        )
        y += hH + 4f
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint); y += 4f

        for (item in lines) {
            val label = item.name + if (item.unitLabel.isNotBlank()) " (${item.unitLabel})" else ""
            val rowH = maxOf(
                drawCell(label, nameX, nameColW, bodyPaint, Layout.Alignment.ALIGN_NORMAL, true),
                drawCell(Formatters.fmtQty(item.qty), qtyX, qtyColW, numPaint, Layout.Alignment.ALIGN_CENTER, false),
                drawCell(Formatters.fmt(item.price), priceX, priceColW, numPaint, Layout.Alignment.ALIGN_CENTER, false),
                drawCell(Formatters.fmt(item.total), totalX, totalColW, numPaint, Layout.Alignment.ALIGN_NORMAL, false)
            )
            y += rowH + 4f
            canvas.drawLine(pad, y, widthPx - pad, y, dashedPaint); y += 4f
        }

        // Totals
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint); y += 5f
        drawRow("المجموع:", Formatters.fmt(inv.subtotal), bodyPaint, numPaint)
        if (inv.discount > 0) {
            drawRow("الخصم:", Formatters.fmt(inv.discount), bodyPaint, numPaint)
        }
        drawRow("الصافي (${settings.currency}):", Formatters.fmt(inv.total), boldPaint, numPaint)
        drawRow("المدفوع:", Formatters.fmt(inv.paid), bodyPaint, numPaint)
        if (inv.remaining > 0) {
            drawRow("المتبقي:", Formatters.fmt(inv.remaining), boldPaint, numPaint)
        }
        if (settings.footerText.isNotBlank()) {
            y += 4f
            canvas.drawLine(pad, y, widthPx - pad, y, dashedPaint); y += 5f
            drawRtl(settings.footerText, bodyPaint, pad, contentW, Layout.Alignment.ALIGN_CENTER)
        }
        y += pad

        // Crop strictly to actual content height to stop excessive paper feed
        val finalH = y.toInt().coerceIn(100, bmp.height)
        return Bitmap.createBitmap(bmp, 0, 0, widthPx, finalH)
    }

    /** Saves rendered bitmap to cache and launches Android Share sheet. */
    fun shareBitmap(context: Context, bitmap: Bitmap, fileName: String, shareTitle: String) {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "$fileName.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, shareTitle))
    }

    fun sharePlainText(context: Context, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    /** Launches Android PrintManager with exact 58mm/80mm zero-margin thermal HTML formatting. */
    fun printViaSystem(
        context: Context,
        jobName: String,
        htmlBody: String,
        paperWidth: String
    ) {
        val webView = WebView(context)
        webView.settings.javaScriptEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val mediaSize = if (paperWidth == "58mm") {
                    PrintAttributes.MediaSize("ROLL_58", "58mm Thermal", 2283, 6000)
                } else {
                    PrintAttributes.MediaSize("ROLL_80", "80mm Thermal", 3150, 8000)
                }
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(mediaSize)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                    .build()
                printManager.print(jobName, adapter, attrs)
            }
        }
        val wrapped = """
            <!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"/>
            <style>
              @page { margin: 0; }
              body { margin: 0; padding: 2mm; width: $paperWidth; font-family: serif; font-size: 12px; color: #000; background: #fff; }
              .num { font-family: sans-serif; direction: ltr; display: inline-block; }
              table { width: 100%; border-collapse: collapse; font-size: 11px; }
              th, td { border-bottom: 1px dashed #000; padding: 2px 1px; }
            </style></head><body>$htmlBody</body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, wrapped, "text/html", "UTF-8", null)
    }

    /** Launches Android PrintManager with clean A4 RTL HTML (allows saving directly as PDF or printing). */
    fun printA4HtmlViaSystem(
        context: Context,
        jobName: String,
        htmlBody: String
    ) {
        val webView = WebView(context)
        webView.settings.javaScriptEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                    .setMinMargins(PrintAttributes.Margins(394, 394, 394, 394))
                    .build()
                printManager.print(jobName, adapter, attrs)
            }
        }
        val wrapped = """
            <!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"/>
            <style>
              @page { size: A4; margin: 12mm; }
              body { font-family: 'Amiri', Georgia, serif; color: #1A2233; background: #fff; font-size: 13px; margin: 0; }
              .header { background: #0F4C9C; color: #fff; padding: 12px 16px; border-radius: 8px; margin-bottom: 12px; display: flex; justify-content: space-between; align-items: center; }
              .title { font-size: 20px; font-weight: bold; }
              .sub { font-size: 12px; opacity: 0.92; }
              .summary-grid { display: flex; gap: 10px; margin-bottom: 12px; flex-wrap: wrap; }
              .card { flex: 1; min-width: 140px; border: 1px solid #DDE3EC; border-radius: 8px; padding: 8px 10px; background: #F5F7FA; }
              .card .lbl { font-size: 11px; color: #5F6B7A; }
              .card .val { font-size: 16px; font-weight: bold; margin-top: 2px; }
              .num { font-family: sans-serif; direction: ltr; display: inline-block; unicode-bidi: embed; }
              .green { color: #28A745; }
              .red { color: #DC3545; }
              .blue { color: #1E6FEB; }
              h3 { color: #0F4C9C; margin: 12px 0 6px; font-size: 14px; border-bottom: 2px solid #1E6FEB; padding-bottom: 3px; }
              table { width: 100%; border-collapse: collapse; margin-top: 4px; font-size: 12px; }
              th { background: #EEF3FA; color: #0F4C9C; padding: 6px 8px; border: 1px solid #DDE3EC; text-align: right; }
              td { padding: 5px 8px; border: 1px solid #E3E8F0; }
              tr:nth-child(even) td { background: #F9FBFD; }
              .footer { margin-top: 14px; text-align: center; font-size: 11px; color: #5F6B7A; border-top: 1px solid #DDE3EC; padding-top: 6px; }
            </style></head><body>$htmlBody</body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, wrapped, "text/html", "UTF-8", null)
    }

    private fun escapeHtml(s: String): String =
        Formatters.toEnDigits(s)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    fun buildStatementHtml(
        party: PartyEntity,
        txs: List<TransactionEntity>,
        settings: SettingsEntity
    ): String {
        val (opening, rows) = computeStatementRows(party, txs)
        val isSupplier = party.type == com.example.data.PartyTypes.SUPPLIER
        val balColor = if (party.balance > 0) (if (isSupplier) "red" else "green") else "blue"
        val tableRows = rows.joinToString("") { row ->
            val t = row.tx
            val sign = if (t.amount >= 0) "+" else ""
            val amtCls = if (t.amount >= 0) "red" else "green"
            """
            <tr>
              <td><span class="num">${escapeHtml(t.date)}</span></td>
              <td>${escapeHtml(t.note)}</td>
              <td style="text-align:left"><span class="num $amtCls" style="font-weight:bold">$sign${Formatters.fmt(t.amount)}</span></td>
              <td style="text-align:left"><span class="num" style="font-weight:bold">${Formatters.fmt(row.balanceAfter)}</span></td>
            </tr>
            """.trimIndent()
        }
        return """
            <div class="header">
              <div>
                <div class="title">${escapeHtml(settings.storeName.ifBlank { "بقالة العزي" })}</div>
                <div class="sub">كشف حساب تفصيلي: ${escapeHtml(party.name)} ${if (party.phone.isNotBlank()) " | هاتف: <span class='num'>${escapeHtml(party.phone)}</span>" else ""}</div>
              </div>
              <div class="sub"><span class="num">${Formatters.todayDisplayAr()}</span></div>
            </div>
            <div class="summary-grid">
              <div class="card"><div class="lbl">الرصيد الافتتاحي قبل الحركات</div><div class="val num">${Formatters.fmt(opening)} ${escapeHtml(settings.currency)}</div></div>
              <div class="card"><div class="lbl">عدد الحركات</div><div class="val num">${rows.size}</div></div>
              <div class="card"><div class="lbl">الرصيد الحالي</div><div class="val num $balColor">${Formatters.fmt(party.balance)} ${escapeHtml(settings.currency)}</div></div>
            </div>
            <table>
              <thead>
                <tr>
                  <th style="width:18%">التاريخ</th>
                  <th>البيان</th>
                  <th style="width:18%;text-align:left">المبلغ</th>
                  <th style="width:20%;text-align:left">الرصيد بعد الحركة</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td>-</td>
                  <td><strong>الرصيد الافتتاحي</strong></td>
                  <td style="text-align:left">-</td>
                  <td style="text-align:left"><span class="num" style="font-weight:bold">${Formatters.fmt(opening)}</span></td>
                </tr>
                $tableRows
              </tbody>
            </table>
            <div class="footer">${escapeHtml(settings.storeName.ifBlank { "بقالة العزي" })} — طُبع بواسطة النظام المحلي</div>
        """.trimIndent()
    }

    fun buildReportHtml(
        settings: SettingsEntity,
        periodLabel: String,
        rows: List<Triple<String, Double, String>>,
        topSelling: List<Triple<String, Double, Double>>,
        lowItems: List<com.example.data.ItemEntity>
    ): String {
        val finRows = rows.joinToString("") { (label, value, colorCls) ->
            """
            <tr>
              <td>${escapeHtml(label)}</td>
              <td style="text-align:left"><span class="num $colorCls" style="font-weight:bold">${Formatters.fmt(value)} ${escapeHtml(settings.currency)}</span></td>
            </tr>
            """.trimIndent()
        }
        val topRows = if (topSelling.isEmpty()) {
            """<tr><td colspan="3" style="text-align:center;color:#5F6B7A">لا توجد مبيعات في هذه الفترة</td></tr>"""
        } else {
            topSelling.joinToString("") { (name, qty, sum) ->
                """
                <tr>
                  <td>${escapeHtml(name)}</td>
                  <td style="text-align:center"><span class="num">${Formatters.fmtQty(qty)}</span></td>
                  <td style="text-align:left"><span class="num green" style="font-weight:bold">${Formatters.fmt(sum)}</span></td>
                </tr>
                """.trimIndent()
            }
        }
        val lowRows = if (lowItems.isEmpty()) {
            """<tr><td colspan="3" style="text-align:center;color:#28A745">لا توجد أصناف ناقصة حالياً</td></tr>"""
        } else {
            lowItems.joinToString("") { item ->
                """
                <tr>
                  <td>${escapeHtml(item.name)}</td>
                  <td style="text-align:center"><span class="num red" style="font-weight:bold">${Formatters.fmtQty(item.qty)}</span> ${escapeHtml(item.baseUnit)}</td>
                  <td style="text-align:center"><span class="num">${Formatters.fmtQty(item.minQty)}</span></td>
                </tr>
                """.trimIndent()
            }
        }
        return """
            <div class="header">
              <div>
                <div class="title">${escapeHtml(settings.storeName.ifBlank { "بقالة العزي" })}</div>
                <div class="sub">التقرير المالي والمخزني — ${escapeHtml(periodLabel)}</div>
              </div>
              <div class="sub"><span class="num">${Formatters.todayDisplayAr()}</span></div>
            </div>
            <h3>ملخص المؤشرات المالية</h3>
            <table>
              <thead><tr><th>البند المالي</th><th style="width:28%;text-align:left">المبلغ</th></tr></thead>
              <tbody>$finRows</tbody>
            </table>
            <h3>الأصناف الأكثر مبيعاً</h3>
            <table>
              <thead><tr><th>الصنف</th><th style="width:18%;text-align:center">الكمية</th><th style="width:24%;text-align:left">الإجمالي</th></tr></thead>
              <tbody>$topRows</tbody>
            </table>
            <h3>تنبيهات النواقص (${lowItems.size})</h3>
            <table>
              <thead><tr><th>الصنف</th><th style="width:22%;text-align:center">المتوفر</th><th style="width:18%;text-align:center">حد التنبيه</th></tr></thead>
              <tbody>$lowRows</tbody>
            </table>
            <div class="footer">${escapeHtml(settings.storeName.ifBlank { "بقالة العزي" })} — تقرير مُصدّر محلياً بدون إنترنت</div>
        """.trimIndent()
    }

    fun buildReceiptHtml(
        inv: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        settings: SettingsEntity
    ): String {
        val esc = { s: String ->
            Formatters.toEnDigits(s)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
        }
        val rows = lines.joinToString("") { it ->
            val u = if (it.unitLabel.isNotBlank()) " <small>(${esc(it.unitLabel)})</small>" else ""
            """
            <tr>
              <td style="text-align:right">${esc(it.name)}$u</td>
              <td style="text-align:center" class="num">${Formatters.fmtQty(it.qty)}</td>
              <td style="text-align:center" class="num">${Formatters.fmt(it.price)}</td>
              <td style="text-align:left" class="num">${Formatters.fmt(it.total)}</td>
            </tr>
            """.trimIndent()
        }
        val discRow = if (inv.discount > 0) {
            """<div style="display:flex;justify-content:space-between"><span>الخصم:</span><span class="num">${Formatters.fmt(inv.discount)}</span></div>"""
        } else ""
        val remRow = if (inv.remaining > 0) {
            """<div style="display:flex;justify-content:space-between;font-weight:700"><span>المتبقي:</span><span class="num">${Formatters.fmt(inv.remaining)}</span></div>"""
        } else ""
        return """
            <div style="text-align:center;border-bottom:1px dashed #000;padding-bottom:4px;margin-bottom:4px">
              <div style="font-size:15px;font-weight:700">${esc(settings.storeName.ifBlank { "بقالة العزي" })}</div>
              ${if (settings.storePhone.isNotBlank()) "<div class='num'>${esc(settings.storePhone)}</div>" else ""}
              ${if (settings.storeAddress.isNotBlank()) "<div>${esc(settings.storeAddress)}</div>" else ""}
              <div style="font-weight:700">${typeLabel(inv.type)} # <span class="num">${esc(inv.number)}</span></div>
            </div>
            <div style="display:flex;justify-content:space-between;font-size:10px">
              <span>التاريخ: <span class="num">${inv.date}</span></span>
              <span>الدفع: ${payLabel(inv.payType)}</span>
            </div>
            ${if (inv.partyName.isNotBlank()) "<div>الاسم: <strong>${esc(inv.partyName)}</strong></div>" else ""}
            <table><thead><tr><th style="text-align:right">الصنف</th><th>ك</th><th>س</th><th style="text-align:left">إجمالي</th></tr></thead><tbody>$rows</tbody></table>
            <div style="margin-top:4px;border-top:1px solid #000;padding-top:3px">
              <div style="display:flex;justify-content:space-between"><span>المجموع:</span><span class="num">${Formatters.fmt(inv.subtotal)}</span></div>
              $discRow
              <div style="display:flex;justify-content:space-between;font-weight:700;font-size:13px;border-top:1px dashed #000;padding-top:2px">
                <span>الصافي (${esc(settings.currency)}):</span><span class="num">${Formatters.fmt(inv.total)}</span>
              </div>
              <div style="display:flex;justify-content:space-between"><span>المدفوع:</span><span class="num">${Formatters.fmt(inv.paid)}</span></div>
              $remRow
            </div>
            ${if (settings.footerText.isNotBlank()) "<div style='text-align:center;margin-top:4px;border-top:1px dashed #000;padding-top:3px'>${esc(settings.footerText)}</div>" else ""}
        """.trimIndent()
    }

    /** Encodes a monochrome bitmap into standard ESC/POS raster bytes (GS v 0) + minimal feed. */
    fun bitmapToEscPos(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = (width + 7) / 8
        val out = ByteArrayOutputStream()

        // ESC @ (Initialize printer)
        out.write(byteArrayOf(0x1B, 0x40))
        // ESC a 1 (Center align)
        out.write(byteArrayOf(0x1B, 0x61, 0x01))
        // GS v 0 0 xL xH yL yH
        out.write(
            byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                (bytesPerRow and 0xFF).toByte(),
                ((bytesPerRow shr 8) and 0xFF).toByte(),
                (height and 0xFF).toByte(),
                ((height shr 8) and 0xFF).toByte()
            )
        )
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        for (y in 0 until height) {
            for (byteIdx in 0 until bytesPerRow) {
                var b = 0
                for (bit in 0 until 8) {
                    val x = byteIdx * 8 + bit
                    if (x < width) {
                        val c = pixels[y * width + x]
                        val r = Color.red(c)
                        val g = Color.green(c)
                        val bl = Color.blue(c)
                        val lum = (0.299 * r + 0.587 * g + 0.114 * bl)
                        if (lum < 165) {
                            b = b or (1 shl (7 - bit))
                        }
                    }
                }
                out.write(b)
            }
        }
        // Minimal 2-line feed to clear tear bar without wasting paper
        out.write(byteArrayOf(0x1B, 0x64, 0x02))
        return out.toByteArray()
    }

    @SuppressLint("MissingPermission")
    fun listPairedBluetoothPrinters(context: Context): List<PairedPrinter> {
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter = manager?.adapter ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices?.map {
                PairedPrinter(name = it.name ?: it.address, address = it.address)
            }.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printBitmapBluetooth(
        context: Context,
        printerAddress: String,
        bitmap: Bitmap
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (printerAddress.isBlank()) {
            return@withContext Result.failure(Exception("لم يتم اختيار طابعة بلوتوث من الإعدادات"))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: return@withContext Result.failure(Exception("الجهاز لا يدعم البلوتوث"))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(Exception("البلوتوث مغلق، يرجى تفعيله"))
        }
        val device = try {
            adapter.getRemoteDevice(printerAddress)
        } catch (e: Exception) {
            return@withContext Result.failure(Exception("عنوان الطابعة غير صالح"))
        }
        var socket: android.bluetooth.BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            val payload = bitmapToEscPos(bitmap)
            val os = socket.outputStream
            // Stream in 1KB chunks for stable low-memory Android 11 Bluetooth SPP buffers
            var offset = 0
            while (offset < payload.size) {
                val len = minOf(1024, payload.size - offset)
                os.write(payload, offset, len)
                offset += len
            }
            os.flush()
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(Exception("يرجى منح إذن البلوتوث للطباعة"))
        } catch (e: Exception) {
            Result.failure(Exception("تعذر الاتصال بالطابعة: ${e.message ?: "تحقق من تشغيلها"}"))
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }
}
