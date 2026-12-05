package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.CashbookEntry
import com.example.data.model.KuriDraw
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.PaymentTransaction
import com.example.data.model.TempleAppConfig
import com.example.data.preferences.AppLanguage
import com.example.domain.KuriFinancialEngine
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val inrFormat = NumberFormat.getNumberInstance(
        Locale.Builder().setLanguage("en").setRegion("IN").build()
    )

    fun rupee(amount: Long): String = "₹${inrFormat.format(amount)}"

    fun dateTime(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
    }

    fun shortDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
    }
}

object ReceiptAndReportExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun generateReceiptPdf(
        context: Context,
        payment: PaymentTransaction,
        language: AppLanguage,
        config: TempleAppConfig = TempleAppConfig()
    ): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.parseColor("#112B5E") }
        val goldPaint = Paint().apply {
            color = Color.parseColor("#C8962E")
            strokeWidth = 3f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subTitlePaint = Paint().apply {
            color = Color.parseColor("#E8C15A")
            textSize = 12f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#5A6275")
            textSize = 11.5f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#1A1F2C")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val amountPaint = Paint().apply {
            color = Color.parseColor("#1B6B3A")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#E3D8BF")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        // Top temple header band
        canvas.drawRect(0f, 0f, 595f, 130f, headerPaint)
        canvas.drawLine(0f, 132f, 595f, 132f, goldPaint)

        // Draw temple emblem bitmap
        runCatching {
            val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.temple_emblem)
            if (bmp != null) {
                val dest = Rect(30, 22, 114, 106)
                canvas.drawBitmap(bmp, null, dest, null)
            }
        }

        val headerTitle = if (language == AppLanguage.ML) config.receiptHeaderMl.take(44) else config.receiptHeaderEn.take(44)
        canvas.drawText(headerTitle, 130f, 50f, titlePaint)
        canvas.drawText(config.templeNameMl.take(46), 130f, 75f, subTitlePaint)
        canvas.drawText(
            if (language == AppLanguage.ML) "ഔദ്യോഗിക പേയ്‌മെന്റ് രസീത് • Official QR Receipt" else "Official Chitty Receipt • QR Verified",
            130f,
            100f,
            subTitlePaint
        )

        // Receipt details card
        canvas.drawRect(36f, 155f, 559f, 675f, borderPaint)

        var y = 192f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 56f, y, labelPaint)
            canvas.drawText(value.take(36), 245f, y, valuePaint)
            y += 30f
        }

        drawRow("Receipt No / രസീത് നം.", payment.receiptNumber)
        drawRow("Date / തീയതി", Formatters.dateTime(payment.paidAt))
        drawRow("Kuri Group / കുറി ഗ്രൂപ്പ്", "${payment.groupName} (${payment.groupNameMl})")
        drawRow("Member / അംഗം", "${payment.memberName} ${if (payment.memberNameMl.isNotBlank()) "/ ${payment.memberNameMl}" else ""}")
        drawRow("Member ID / അംഗത്വ നം.", payment.membershipId)
        drawRow("Token No / ടോക്കൺ നം.", "#${payment.tokenNumber}")
        drawRow("Installment / തവണ മാസം", "Month ${payment.monthNumber}")
        drawRow("Payment Mode / രീതി", payment.paymentMode)
        if (payment.paymentRef.isNotBlank()) {
            drawRow("Reference / റഫറൻസ്", payment.paymentRef)
        }
        if (payment.penaltyAmount > 0L) {
            drawRow("Late Fee / പിഴ", Formatters.rupee(payment.penaltyAmount))
        }
        drawRow("Status / സ്ഥിതി", payment.verificationStatus.uppercase())
        drawRow("Recorded By / കൈപ്പറ്റിയത്", payment.recordedByName)

        canvas.drawLine(56f, y + 6f, 535f, y + 6f, goldPaint)
        canvas.drawText("AMOUNT RECEIVED / സ്വീകരിച്ച തുക", 56f, y + 36f, labelPaint)
        canvas.drawText(Formatters.rupee(payment.amount), 56f, y + 70f, amountPaint)

        if (config.showQrOnReceipt) {
            val qrText = payment.qrPayload.ifBlank {
                KuriFinancialEngine.buildReceiptQrPayload(
                    payment.receiptNumber,
                    payment.groupId,
                    payment.tokenNumber,
                    payment.amount,
                    payment.membershipId,
                    payment.verificationStatus
                )
            }
            QrCodeHelper.generateQrBitmap(qrText, 120)?.let { qrBmp ->
                val qrRect = Rect(415, (y + 16f).toInt(), 535, (y + 136f).toInt())
                canvas.drawBitmap(qrBmp, null, qrRect, null)
                canvas.drawText("Scan to Verify", 435f, y + 150f, labelPaint)
            }
        }

        val footerNote = payment.receiptFooterSnapshot.ifBlank {
            if (language == AppLanguage.ML) config.receiptFooterMl else config.receiptFooterEn
        }
        canvas.drawText(footerNote.take(88), 40f, 710f, labelPaint)

        pdf.finishPage(page)
        val outFile = File(exportsDir(context), "Receipt_${payment.receiptNumber}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    fun printReceiptPdf(
        context: Context,
        payment: PaymentTransaction,
        language: AppLanguage,
        config: TempleAppConfig = TempleAppConfig()
    ) {
        val file = generateReceiptPdf(context, payment, language, config)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Karinkuttikkavu_Receipt_${payment.receiptNumber}"
        printManager.print(
            jobName,
            object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    val fd = destination?.fileDescriptor
                    if (fd == null) {
                        callback?.onWriteFailed("Missing print destination")
                        return
                    }
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(fd).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            },
            null
        )
    }

    fun shareReceiptText(context: Context, payment: PaymentTransaction) {
        val text = buildString {
            appendLine("*Karinkuttikkavu Temple Kuri / കരിക്കുട്ടിക്കാവ് ക്ഷേത്രം ചിട്ടിക്കുറി*")
            appendLine("Official Receipt / ഔദ്യോഗിക രസീത്: ${payment.receiptNumber}")
            appendLine("Member / അംഗം: ${payment.memberName} (${payment.membershipId})")
            appendLine("Kuri / കുറി: ${payment.groupName} | Token #${payment.tokenNumber}")
            appendLine("Month / മാസം: ${payment.monthNumber}")
            appendLine("Amount / തുക: ${Formatters.rupee(payment.amount)} (${payment.paymentMode})")
            appendLine("Date / തീയതി: ${Formatters.dateTime(payment.paidAt)}")
            appendLine("Status: ${payment.verificationStatus.uppercase()}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Receipt via WhatsApp / Apps"))
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun sharePaymentReminder(
        context: Context,
        memberName: String,
        groupName: String,
        tokenNumber: Long,
        amount: Long,
        monthNumber: Long
    ) {
        val message = buildString {
            appendLine("*Karinkuttikkavu Temple Kuri Reminder / കരിക്കുട്ടിക്കാവ് ക്ഷേത്ര ചിട്ടിക്കുറി അറിയിപ്പ്*")
            appendLine("Namaskaram $memberName,")
            appendLine("Your Month $monthNumber installment of ${Formatters.rupee(amount)} for $groupName (Token #$tokenNumber) is due.")
            appendLine("ദയവായി $groupName (ടോക്കൺ #$tokenNumber) മാസം $monthNumber തവണ തുക (${Formatters.rupee(amount)}) അടയ്ക്കുക.")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
    }

    fun generateReportPdf(
        context: Context,
        reportTitle: String,
        lines: List<String>
    ): File {
        val pdf = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.parseColor("#112B5E") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1A1F2C")
            textSize = 11.5f
            isAntiAlias = true
        }

        fun drawHeader(c: Canvas, pageNum: Int) {
            c.drawRect(0f, 0f, 595f, 80f, headerPaint)
            c.drawText("Karinkuttikkavu Temple Kuri — $reportTitle", 32f, 42f, titlePaint)
            c.drawText("Page $pageNum • Generated ${Formatters.shortDate(null)}", 32f, 64f, Paint().apply {
                color = Color.parseColor("#E8C15A")
                textSize = 11f
            })
        }

        drawHeader(canvas, pageNumber)
        var y = 110f
        for (line in lines) {
            if (y > 800f) {
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                drawHeader(canvas, pageNumber)
                y = 110f
            }
            canvas.drawText(line.take(92), 32f, y, bodyPaint)
            y += 22f
        }
        pdf.finishPage(page)

        val safeName = reportTitle.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val file = File(exportsDir(context), "${safeName}_Report.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun generateCsvReport(
        context: Context,
        fileNamePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val sb = StringBuilder()
        fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
        sb.appendLine(headers.joinToString(",") { esc(it) })
        rows.forEach { row -> sb.appendLine(row.joinToString(",") { esc(it) }) }
        val file = File(exportsDir(context), "${fileNamePrefix}_${System.currentTimeMillis() % 10000}.csv")
        file.writeText(sb.toString())
        return file
    }

    fun generateFullBackupJson(
        context: Context,
        members: List<Member>,
        groups: List<KuriGroup>,
        enrollments: List<KuriEnrollment>,
        payments: List<PaymentTransaction>,
        draws: List<KuriDraw>,
        cashbook: List<CashbookEntry>
    ): File {
        val root = JSONObject().apply {
            put("temple", "Karinkuttikkavu Temple Kuri")
            put("exportedAt", Date().toString())
            put("membersCount", members.size)
            put("groupsCount", groups.size)
            put("paymentsCount", payments.size)
            put("members", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().put("membershipId", m.membershipId).put("name", m.fullName).put("phone", m.phone).put("status", m.approvalStatus))
                }
            })
            put("groups", JSONArray().apply {
                groups.forEach { g ->
                    put(JSONObject().put("name", g.name).put("kuriAmount", g.kuriAmount).put("installment", g.installmentAmount).put("months", g.durationMonths))
                }
            })
            put("enrollments", JSONArray().apply {
                enrollments.forEach { e ->
                    put(JSONObject().put("group", e.groupName).put("member", e.memberName).put("token", e.tokenNumber).put("totalPaid", e.totalPaid).put("outstanding", e.outstandingBalance))
                }
            })
            put("payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().put("receipt", p.receiptNumber).put("member", p.memberName).put("amount", p.amount).put("mode", p.paymentMode).put("status", p.verificationStatus))
                }
            })
            put("draws", JSONArray().apply {
                draws.forEach { d ->
                    put(JSONObject().put("group", d.groupName).put("month", d.monthNumber).put("winnerToken", d.winnerToken).put("winner", d.winnerName).put("payoutStatus", d.payoutStatus))
                }
            })
            put("cashbook", JSONArray().apply {
                cashbook.forEach { c ->
                    put(JSONObject().put("type", c.entryType).put("category", c.category).put("amount", c.amount).put("description", c.description))
                }
            })
        }
        val file = File(exportsDir(context), "Karinkuttikkavu_Kuri_Backup.json")
        file.writeText(root.toString(2))
        return file
    }

    fun compressProofUriToBase64(context: Context, uri: Uri): String? {
        return runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(input)
            input.close()
            if (original == null) return null
            val maxDim = 720
            val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height).toFloat())
            val w = (original.width * scale).toInt().coerceAtLeast(1)
            val h = (original.height * scale).toInt().coerceAtLeast(1)
            val resized = Bitmap.createScaledBitmap(original, w, h, true)
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? =
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()

    fun showLocalAlertNotification(context: Context, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "kuri_alerts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "Temple Kuri Alerts", NotificationManager.IMPORTANCE_DEFAULT)
            nm.createNotificationChannel(ch)
        }
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 10000).toInt(), notif)
    }
}
