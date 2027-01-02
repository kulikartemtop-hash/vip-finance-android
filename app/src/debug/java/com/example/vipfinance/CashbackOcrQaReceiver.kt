package com.example.vipfinance
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CashbackOcrQaReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        val result=goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val bmp=Bitmap.createBitmap(1500,350,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bmp);canvas.drawColor(Color.WHITE)
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;textSize=80f;typeface=android.graphics.Typeface.DEFAULT}
                canvas.drawText("Продукты 5%",70f,120f,paint)
                canvas.drawText("Лимит 500 руб.",70f,245f,paint)
                val image=File(context.cacheDir,"qa_cashback_screenshot.png")
                image.outputStream().use{bmp.compress(Bitmap.CompressFormat.PNG,100,it)};bmp.recycle()
                val raw=recognizeRussianText(context,Uri.fromFile(image))
                File(context.filesDir,"cashback_ocr_qa.txt").writeText(raw)
                image.delete()
            } catch(t:Throwable) {File(context.filesDir,"cashback_ocr_qa.txt").writeText("ERROR: "+t.message)} finally {result.finish()}
        }
    }
}