package com.example.vipfinance

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    fun sharePdfStatement(
        context: Context,
        periodLabel: String,
        currency: String,
        income: Double,
        expense: Double,
        healthScore: Int,
        savingsRate: Double,
        topCategories: List<Pair<String, Double>>,
        transactions: List<Transaction>
    ) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val bgPaint = Paint().apply { color = Color.parseColor("#0B0A12") }
            val cardPaint = Paint().apply { color = Color.parseColor("#181724"); isAntiAlias = true }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#D9B86C")
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                isAntiAlias = true
            }
            val goldPaint = Paint().apply { color = Color.parseColor("#D9B86C"); isAntiAlias = true }
            val titlePaint = Paint().apply {
                color = Color.parseColor("#F4EFE6")
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#B3ACA0")
                textSize = 11f
                isAntiAlias = true
            }
            val labelGold = Paint().apply {
                color = Color.parseColor("#D9B86C")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.14f
                isAntiAlias = true
            }
            val bodyBold = Paint().apply {
                color = Color.parseColor("#F4EFE6")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyText = Paint().apply {
                color = Color.parseColor("#E4DFD6")
                textSize = 11.5f
                isAntiAlias = true
            }

            canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

            val headerRect = RectF(32f, 28f, 563f, 122f)
            canvas.drawRoundRect(headerRect, 20f, 20f, cardPaint)
            canvas.drawRoundRect(headerRect, 20f, 20f, borderPaint)
            canvas.drawText("VIP FINANCE  •  PRIVATE STATEMENT", 52f, 56f, labelGold)
            canvas.drawText("Финансовая выписка", 52f, 84f, titlePaint)
            val generatedAt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
            canvas.drawText("Период: $periodLabel  •  Сформировано: $generatedAt", 52f, 106f, subPaint)

            val net = income - expense
            val kpis = listOf(
                Triple("ДОХОДЫ", money(income, currency), Color.parseColor("#7CE6D5")),
                Triple("РАСХОДЫ", money(expense, currency), Color.parseColor("#FF7A7A")),
                Triple("ЧИСТЫЙ ПОТОК", money(net, currency), Color.parseColor("#D9B86C"))
            )
            var kx = 32f
            kpis.forEach { (lbl, valStr, col) ->
                val rect = RectF(kx, 140f, kx + 169f, 214f)
                canvas.drawRoundRect(rect, 16f, 16f, cardPaint)
                val vp = Paint(bodyBold).apply { color = col; textSize = 16f }
                canvas.drawText(lbl, kx + 14f, 166f, subPaint)
                canvas.drawText(valStr, kx + 14f, 194f, vp)
                kx += 181f
            }

            val scoreRect = RectF(32f, 228f, 563f, 274f)
            canvas.drawRoundRect(scoreRect, 14f, 14f, cardPaint)
            canvas.drawText("Индекс финансового здоровья: $healthScore / 100", 50f, 256f, bodyBold)
            val srPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#D9B86C") }
            canvas.drawText("Норма накоплений: ${"%.1f".format(savingsRate)}%", 545f, 256f, srPaint)

            var y = 308f
            canvas.drawText("СТРУКТУРА РАСХОДОВ ПО КАТЕГОРИЯМ", 32f, y, labelGold)
            y += 14f
            val maxCat = topCategories.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
            val trackPaint = Paint().apply { color = Color.parseColor("#2A2838"); isAntiAlias = true }
            topCategories.take(6).forEach { (catName, amount) ->
                val pct = if (expense > 0.0) (amount / expense * 100.0).toInt() else 0
                y += 18f
                canvas.drawText(catName.take(28), 32f, y, bodyText)
                val rightP = Paint(bodyBold).apply { textAlign = Paint.Align.RIGHT; textSize = 11.5f; color = Color.parseColor("#D9B86C") }
                canvas.drawText("${money(amount, currency)} ($pct%)", 563f, y, rightP)
                y += 8f
                val barRect = RectF(32f, y, 563f, y + 6f)
                canvas.drawRoundRect(barRect, 3f, 3f, trackPaint)
                val fillW = (531f * (amount / maxCat).toFloat()).coerceAtLeast(6f)
                canvas.drawRoundRect(RectF(32f, y, 32f + fillW, y + 6f), 3f, 3f, goldPaint)
                y += 14f
            }

            y += 18f
            canvas.drawText("ПОСЛЕДНИЕ ОПЕРАЦИИ ПЕРИОДА", 32f, y, labelGold)
            y += 16f
            val dateFmt = SimpleDateFormat("dd.MM", Locale.getDefault())
            transactions.sortedByDescending { it.timestamp }.take(10).forEach { t ->
                if (y > 790f) return@forEach
                val rowRect = RectF(32f, y - 13f, 563f, y + 11f)
                canvas.drawRoundRect(rowRect, 8f, 8f, cardPaint)
                canvas.drawText(dateFmt.format(Date(t.timestamp)), 42f, y + 3f, subPaint)
                canvas.drawText(t.title.take(26), 92f, y + 3f, bodyText)
                canvas.drawText(t.category.take(18), 300f, y + 3f, subPaint)
                val amtPaint = Paint(bodyBold).apply {
                    textAlign = Paint.Align.RIGHT
                    textSize = 11.5f
                    color = if (t.income) Color.parseColor("#7CE6D5") else Color.parseColor("#FF7A7A")
                }
                val sign = if (t.income) "+" else "−"
                canvas.drawText("$sign${money(t.amount, t.currency)}", 553f, y + 3f, amtPaint)
                y += 28f
            }

            canvas.drawText("VIP Finance 11.0 • Obsidian Crown Edition • Конфиденциальный отчёт", 32f, 822f, subPaint)

            doc.finishPage(page)
            val file = File(context.cacheDir, "VIP_Finance_Report.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            shareFile(context, file, "application/pdf", "PDF-выписка VIP Finance")
        }
    }

    fun shareWrappedImage(
        context: Context,
        periodLabel: String,
        currency: String,
        income: Double,
        expense: Double,
        healthScore: Int,
        savingsRate: Double,
        topCategories: List<Pair<String, Double>>,
        txCount: Int
    ) {
        runCatching {
            val w = 1080
            val h = 1920
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(Color.parseColor("#0A0912"), Color.parseColor("#141222"), Color.parseColor("#1B1612")),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            val glowPaint = Paint().apply {
                shader = RadialGradient(
                    w * 0.5f, h * 0.14f, w * 0.8f,
                    intArrayOf(Color.argb(72, 217, 184, 108), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(w * 0.5f, h * 0.14f, w * 0.8f, glowPaint)

            val framePaint = Paint().apply {
                color = Color.argb(120, 217, 184, 108)
                style = Paint.Style.STROKE
                strokeWidth = 3f
                isAntiAlias = true
            }
            canvas.drawRoundRect(RectF(48f, 56f, w - 48f, h - 56f), 54f, 54f, framePaint)

            val centerText = Paint().apply {
                color = Color.parseColor("#D9B86C")
                textSize = 28f
                letterSpacing = 0.22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("VIP FINANCE  •  WRAPPED", w / 2f, 152f, centerText)

            val heroTitle = Paint().apply {
                color = Color.parseColor("#F4EFE6")
                textSize = 68f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("Итоги: $periodLabel", w / 2f, 250f, heroTitle)

            val rank = when {
                healthScore >= 80 -> "PRIVATE MASTER"
                healthScore >= 65 -> "WEALTH BUILDER"
                healthScore >= 45 -> "SMART TRACKER"
                else -> "ACTIVE SPENDER"
            }
            val pillPaint = Paint().apply { color = Color.argb(42, 217, 184, 108); isAntiAlias = true }
            canvas.drawRoundRect(RectF(w / 2f - 240f, 294f, w / 2f + 240f, 366f), 36f, 36f, pillPaint)
            canvas.drawRoundRect(RectF(w / 2f - 240f, 294f, w / 2f + 240f, 366f), 36f, 36f, framePaint)
            val rankPaint = Paint(centerText).apply { textSize = 30f; color = Color.parseColor("#F3DC9B") }
            canvas.drawText("✦ $rank", w / 2f, 342f, rankPaint)

            val cardPaint = Paint().apply { color = Color.parseColor("#1A1926"); isAntiAlias = true }
            val netRect = RectF(90f, 430f, w - 90f, 770f)
            canvas.drawRoundRect(netRect, 42f, 42f, cardPaint)
            canvas.drawRoundRect(netRect, 42f, 42f, framePaint)

            val subLabel = Paint().apply {
                color = Color.parseColor("#B3ACA0")
                textSize = 30f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("ЧИСТЫЙ ФИНАНСОВЫЙ ПОТОК", w / 2f, 515f, subLabel)
            val net = income - expense
            val netPaint = Paint(heroTitle).apply {
                textSize = 84f
                color = if (net >= 0) Color.parseColor("#7CE6D5") else Color.parseColor("#FF7A7A")
            }
            canvas.drawText(money(net, currency), w / 2f, 625f, netPaint)
            val metaPaint = Paint(subLabel).apply { textSize = 28f; color = Color.parseColor("#D9B86C") }
            canvas.drawText("Индекс здоровья: $healthScore/100  •  Операций: $txCount", w / 2f, 708f, metaPaint)

            val leftRect = RectF(90f, 815f, w / 2f - 20f, 1025f)
            val rightRect = RectF(w / 2f + 20f, 815f, w - 90f, 1025f)
            canvas.drawRoundRect(leftRect, 34f, 34f, cardPaint)
            canvas.drawRoundRect(rightRect, 34f, 34f, cardPaint)

            val kpiLbl = Paint(subLabel).apply { textSize = 28f; textAlign = Paint.Align.LEFT }
            val kpiVal = Paint(heroTitle).apply { textSize = 46f; textAlign = Paint.Align.LEFT }
            canvas.drawText("↗ ДОХОДЫ", 130f, 888f, kpiLbl)
            kpiVal.color = Color.parseColor("#7CE6D5")
            canvas.drawText(money(income, currency), 130f, 962f, kpiVal)

            canvas.drawText("↘ РАСХОДЫ", w / 2f + 60f, 888f, kpiLbl)
            kpiVal.color = Color.parseColor("#FF7A7A")
            canvas.drawText(money(expense, currency), w / 2f + 60f, 962f, kpiVal)

            val catsRect = RectF(90f, 1075f, w - 90f, 1680f)
            canvas.drawRoundRect(catsRect, 42f, 42f, cardPaint)
            val secPaint = Paint(centerText).apply { textAlign = Paint.Align.LEFT; textSize = 30f }
            canvas.drawText("ТОП КАТЕГОРИЙ РАСХОДОВ", 140f, 1152f, secPaint)

            val maxCat = topCategories.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
            val trackP = Paint().apply { color = Color.parseColor("#2A293B"); isAntiAlias = true }
            val barGrad = Paint().apply {
                shader = LinearGradient(140f, 0f, w - 140f, 0f, Color.parseColor("#D9B86C"), Color.parseColor("#7CE6D5"), Shader.TileMode.CLAMP)
                isAntiAlias = true
            }
            var cy = 1235f
            topCategories.take(4).forEach { (name, value) ->
                val pct = if (expense > 0.0) (value / expense * 100.0).toInt() else 0
                val nPaint = Paint().apply { color = Color.parseColor("#F4EFE6"); textSize = 36f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
                val vPaint = Paint(nPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#D9B86C") }
                canvas.drawText(name.take(20), 140f, cy, nPaint)
                canvas.drawText("${money(value, currency)} ($pct%)", w - 140f, cy, vPaint)
                cy += 24f
                canvas.drawRoundRect(RectF(140f, cy, w - 140f, cy + 18f), 9f, 9f, trackP)
                val fw = ((w - 280f) * (value / maxCat).toFloat()).coerceAtLeast(24f)
                canvas.drawRoundRect(RectF(140f, cy, 140f + fw, cy + 18f), 9f, 9f, barGrad)
                cy += 84f
            }

            val footPaint = Paint(subLabel).apply { textSize = 26f }
            canvas.drawText("VIP Finance • Obsidian Crown Edition", w / 2f, 1805f, footPaint)

            val file = File(context.cacheDir, "VIP_Finance_Wrapped.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            bmp.recycle()
            shareFile(context, file, "image/png", "Итоги периода VIP Finance")
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
