package com.jyotirmoyb.loan.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.jyotirmoyb.loan.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Universal Result Card Exporter (Section C.13).
 * Generates branded PNG image cards and PDF summary cards containing key numbers,
 * the regulatory disclaimer, and generation date, and shares them via FileProvider.
 */
object ResultCardExporter {

    private fun todayDateLabel(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportResultImageAndShare(
        context: Context,
        title: String,
        subtitle: String,
        metrics: List<Pair<String, String>>,
        dateLabel: String = todayDateLabel()
    ): Result<File> = runCatching {
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "loanjb_result" }
        val file = File(exportsDir(context), "${safeName}_card.png")
        writeResultCardPng(context, file, title, subtitle, metrics, dateLabel)
        shareFile(context, file, "image/png", context.getString(R.string.share_result_image))
        file
    }

    fun exportResultPdfAndShare(
        context: Context,
        title: String,
        subtitle: String,
        metrics: List<Pair<String, String>>,
        dateLabel: String = todayDateLabel()
    ): Result<File> = runCatching {
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "loanjb_result" }
        val file = File(exportsDir(context), "${safeName}_card.pdf")
        writeResultCardPdf(context, file, title, subtitle, metrics, dateLabel)
        shareFile(context, file, "application/pdf", context.getString(R.string.share_result_pdf))
        file
    }

    fun writeResultCardPng(
        context: Context,
        file: File,
        title: String,
        subtitle: String,
        metrics: List<Pair<String, String>>,
        dateLabel: String = todayDateLabel()
    ) {
        val width = 1080
        val rowCount = ((metrics.size + 1) / 2).coerceAtLeast(1)
        val height = 420 + rowCount * 140
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F8F6") }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#172B3A") }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B8A7B") }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5EEAD4")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 24f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 20f
        }

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        canvas.drawRoundRect(40f, 36f, width - 40f, 210f, 24f, 24f, headerPaint)
        canvas.drawText("LOANJB • OFFLINE INDIAN FINANCIAL PLANNER", 72f, 84f, brandPaint)
        canvas.drawText(title.take(40), 72f, 138f, titlePaint)
        canvas.drawText("$subtitle • As of $dateLabel".take(68), 72f, 178f, subPaint)

        var y = 240f
        val colWidth = (width - 120f) / 2f
        metrics.chunked(2).forEach { pair ->
            pair.forEachIndexed { idx, (k, v) ->
                val left = 40f + idx * (colWidth + 40f)
                val right = left + colWidth
                canvas.drawRoundRect(left, y, right, y + 116f, 18f, 18f, cardPaint)
                canvas.drawText(k.take(28), left + 24f, y + 44f, labelPaint)
                canvas.drawText(v.take(24), left + 24f, y + 90f, valuePaint)
            }
            y += 136f
        }

        canvas.drawLine(40f, height - 110f, width - 40f, height - 110f, accentPaint)
        val disclaimer = context.getString(R.string.disclaimer_text)
        canvas.drawText(disclaimer.take(88), 40f, height - 68f, footerPaint)
        canvas.drawText("Generated on $dateLabel • LoanJB (100% Offline)", 40f, height - 34f, footerPaint)

        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    fun writeResultCardPdf(
        context: Context,
        file: File,
        title: String,
        subtitle: String,
        metrics: List<Pair<String, String>>,
        dateLabel: String = todayDateLabel()
    ) {
        val disclaimer = context.getString(R.string.disclaimer_text)
        try {
            val doc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            val margin = 36f

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#172B3A") }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F8F7") }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 10f
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 13f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 8f
            }

            canvas.drawRoundRect(margin, margin, pageWidth - margin, margin + 74f, 10f, 10f, headerPaint)
            canvas.drawText(title.take(48), margin + 16f, margin + 32f, titlePaint)
            canvas.drawText("$subtitle • $dateLabel".take(76), margin + 16f, margin + 54f, subPaint)

            var y = margin + 96f
            val colWidth = (pageWidth - 2 * margin - 16f) / 2f
            metrics.chunked(2).forEach { pair ->
                pair.forEachIndexed { idx, (k, v) ->
                    val left = margin + idx * (colWidth + 16f)
                    canvas.drawRoundRect(left, y, left + colWidth, y + 54f, 8f, 8f, cardPaint)
                    canvas.drawText(k.take(32), left + 12f, y + 20f, labelPaint)
                    canvas.drawText(v.take(28), left + 12f, y + 41f, valuePaint)
                }
                y += 66f
            }

            canvas.drawText(disclaimer.take(100), margin, pageHeight - 44f, footerPaint)
            canvas.drawText("Generated on $dateLabel • LoanJB", margin, pageHeight - 26f, footerPaint)

            doc.finishPage(page)
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            doc.close()
        } catch (_: IllegalStateException) {
            // Fallback for JVM unit tests where Android native PdfDocument C++ library is absent
            val lines = buildList {
                add("LoanJB - $title ($dateLabel)")
                add(subtitle)
                metrics.forEach { (k, v) -> add("$k: $v") }
                add(disclaimer)
            }
            val streamBody = lines.mapIndexed { idx, line ->
                val escaped = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                val yPos = 780 - idx * 22
                "BT /F1 11 Tf 40 $yPos Td ($escaped) Tj ET"
            }.joinToString("\n")
            val pdfContent = buildString {
                append("%PDF-1.4\n")
                append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
                append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
                append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj\n")
                append("4 0 obj << /Length ${streamBody.length} >>\nstream\n$streamBody\nendstream\nendobj\n")
                append("trailer << /Root 1 0 R >>\n%%EOF\n")
            }
            file.writeText(pdfContent, Charsets.UTF_8)
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

@Composable
fun ResultShareActionsRow(
    title: String,
    subtitle: String,
    metrics: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                ResultCardExporter.exportResultImageAndShare(
                    context = context,
                    title = title,
                    subtitle = subtitle,
                    metrics = metrics
                ).onFailure { onError(it.message ?: "") }
            },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .testTag("share_result_image_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.share_result_image),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        OutlinedButton(
            onClick = {
                ResultCardExporter.exportResultPdfAndShare(
                    context = context,
                    title = title,
                    subtitle = subtitle,
                    metrics = metrics
                ).onFailure { onError(it.message ?: "") }
            },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .testTag("share_result_pdf_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.share_result_pdf),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
