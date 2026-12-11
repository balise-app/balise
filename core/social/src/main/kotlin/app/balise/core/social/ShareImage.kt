package app.balise.core.social

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import app.balise.core.model.DaySummary
import app.balise.core.model.Difficulty
import app.balise.core.model.Units
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Day-summary share image, 1080×1350 (4:5, fits Instagram and chats).
 * [authority] is the FileProvider authority declared in the app manifest, e.g. "${applicationId}.share".
 * Uses system condensed / sans fonts: Barlow Condensed and Manrope live in core:ui, which this module does not see.
 */
class ShareImage(private val authority: String) {

    fun render(summary: DaySummary, stripe: Difficulty, units: Units = Units.Metric): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(SKY)
        val condensed = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; typeface = condensed }

        // White rounded card with a soft shadow.
        val card = RectF(60f, 60f, w - 60f, h - 60f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); setShadowLayer(30f, 0f, 10f, 0x33000000) }
        c.drawRoundRect(card, 48f, 48f, cardPaint)

        // Piste-marker stripe down the left edge. Off-piste has no colour: dashed outline.
        val pole = RectF(card.left + 40f, card.top + 60f, card.left + 76f, card.bottom - 60f)
        if (stripe == Difficulty.OffPiste) {
            val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 6f; color = INK
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(24f, 16f), 0f)
            }
            c.drawRoundRect(pole, 18f, 18f, dashed)
        } else {
            c.drawRoundRect(pole, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pisteColour(stripe) })
        }

        val x = pole.right + 50f
        big.textSize = 96f
        c.drawText("BALISE", x, card.top + 150f, big)
        text.textSize = 40f
        text.color = MUTED
        val date = LocalDate.ofEpochDay(summary.dateEpochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
        c.drawText(date, x, card.top + 220f, text)
        summary.resortName?.let { c.drawText(it.take(32), x, card.top + 275f, text) }

        val metric = units == Units.Metric
        val vertical = if (metric) "%,.0f m".format(summary.verticalM) else "%,.0f ft".format(summary.verticalM * 3.28084)
        val speed = if (metric) "%.0f km/h".format(summary.topSpeedKmh) else "%.0f mph".format(summary.topSpeedKmh / 1.609344)
        val stats = listOf(
            "RUNS" to summary.runs.toString(),
            "VERTICAL" to vertical,
            "TOP SPEED" to speed,
            "JUMPS" to summary.jumps.toString(),
        )
        var y = card.top + 440f
        for ((label, value) in stats) {
            text.textSize = 36f
            c.drawText(label, x, y, text)
            big.textSize = 150f
            c.drawText(value, x, y + 140f, big)
            y += 215f
        }
        return bmp
    }

    /** Writes [bitmap] to cache/share/ and returns a chooser Intent with a FileProvider uri. */
    fun shareIntent(context: Context, bitmap: Bitmap, epochDay: Long): Intent {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "balise-$epochDay.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, authority, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null)
    }

    /** Same values as core:ui Balise colours. */
    private companion object {
        const val SKY = 0xFFEAF1F7.toInt()
        const val INK = 0xFF0F1B2A.toInt()
        const val MUTED = 0xFF5B6B78.toInt()

        fun pisteColour(d: Difficulty): Int = when (d) {
            Difficulty.Green -> 0xFF1E8C45
            Difficulty.Blue -> 0xFF1F5FBF
            Difficulty.Red -> 0xFFD7262E
            Difficulty.Black -> 0xFF111111
            Difficulty.OffPiste -> 0xFF8A9096
        }.toInt()
    }
}
