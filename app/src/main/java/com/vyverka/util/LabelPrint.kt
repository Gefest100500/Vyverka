package com.vyverka.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.TextPaint
import com.google.zxing.BarcodeFormat
import com.google.zxing.oned.Code128Writer

/**
 * Печать адресной этикетки.
 *
 * Вид этикетки повторяет рабочий образец: сверху штрихкод (Code 128 со ШК полки),
 * снизу — адрес. Ничего в базе при печати не меняется: напечатали и наклеили.
 *
 * Сейчас печать идёт через системное окно Android (можно отправить на принтер
 * или сохранить в PDF). Когда появится модель термопринтера, сюда добавится
 * прямая передача ESC/POS по Bluetooth — вызов [printLabel] останется тем же.
 */
object LabelPrint {

    // Размер этикетки по рабочему образцу (мм). Уточним, когда принесут принтер.
    private const val LABEL_WIDTH_MM = 74
    private const val LABEL_HEIGHT_MM = 42

    private const val MM_TO_MILS = 39.3701f

    /** Печатает этикетку для адреса. Возвращает false, если отправить не удалось. */
    fun printLabel(context: Context, code: String, address: String): Boolean {
        return try {
            val bitmap = buildLabel(code, address)
            val document = PdfDocument().apply {
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
                val page = startPage(pageInfo)
                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                finishPage(page)
            }

            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            printManager.print(
                "Адрес $address",
                object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes?,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback,
                        extras: Bundle?,
                    ) {
                        val info = PrintDocumentInfo.Builder("label_$address.pdf")
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount(1)
                            .build()
                        callback.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>?,
                        destination: ParcelFileDescriptor,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback,
                    ) {
                        try {
                            android.os.ParcelFileDescriptor.AutoCloseOutputStream(destination).use { out ->
                                document.writeTo(out)
                            }
                            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        } catch (e: Exception) {
                            callback.onWriteFailed(e.message)
                        }
                    }
                },
                PrintAttributes.Builder()
                    .setMediaSize(
                        PrintAttributes.MediaSize(
                            "label_${LABEL_WIDTH_MM}x$LABEL_HEIGHT_MM",
                            "Этикетка $LABEL_WIDTH_MM×$LABEL_HEIGHT_MM мм",
                            (LABEL_WIDTH_MM * MM_TO_MILS).toInt(),
                            (LABEL_HEIGHT_MM * MM_TO_MILS).toInt(),
                        )
                    )
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build(),
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Рисует этикетку: штрихкод сверху, адрес снизу. */
    fun buildLabel(code: String, address: String): Bitmap {
        // 300 dpi для 74×42 мм — примерно 875×496 px
        val width = 875
        val height = 496
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val barcode = barcodeBitmap(code, width - 60, 220)
        if (barcode != null) {
            canvas.drawBitmap(barcode, ((width - barcode.width) / 2).toFloat(), 34f, null)
        }

        val paint = TextPaint().apply {
            color = Color.BLACK
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = 54f
            isFakeBoldText = false
        }
        val centerY = if (barcode != null) barcode.height + 34f + 92f else height / 2f
        canvas.drawText(address, width / 2f, centerY + 40f, paint)

        return bitmap
    }

    private fun barcodeBitmap(code: String, maxWidth: Int, maxHeight: Int): Bitmap? {
        return try {
            val matrix = Code128Writer().encode(code, BarcodeFormat.CODE_128, maxWidth, maxHeight)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    pixels[y * w + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            null
        }
    }
}
