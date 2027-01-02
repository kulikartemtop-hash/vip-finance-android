package com.example.vipfinance
import android.content.Context
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ocrLock=Any()
internal suspend fun recognizeRussianText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    synchronized(ocrLock) {
        val root=File(context.noBackupFilesDir,"offline-ocr-v1")
        val dir=File(root,"tessdata").apply{mkdirs()}
        for (lang in listOf("rus","eng")) {
            val file=File(dir,"$lang.traineddata")
            if (!file.exists()) {
                val temp=File(dir,"$lang.tmp")
                context.assets.open("tessdata/$lang.traineddata").use { input -> temp.outputStream().use { input.copyTo(it) } }
                check(temp.renameTo(file)) {"Не удалось подготовить OCR"}
            }
        }
        val options=BitmapFactory.Options().apply {inJustDecodeBounds=true}
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
        check(options.outWidth>0 && options.outHeight>0) {"Невозможно прочитать изображение"}
        var sample=1
        while(maxOf(options.outWidth,options.outHeight)/sample>2600) sample*=2
        val decoded=context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply {inSampleSize=sample; inPreferredConfig=Bitmap.Config.ARGB_8888}) } ?: error("Изображение недоступно")
        val bitmap=if(decoded.config==Bitmap.Config.ARGB_8888) decoded else decoded.copy(Bitmap.Config.ARGB_8888,false)
        val api=TessBaseAPI()
        try {
            check(api.init(root.absolutePath,"rus+eng",1)) {"Не удалось загрузить офлайн OCR"}
            api.setImage(bitmap)
            api.getUTF8Text().orEmpty()
        } finally { api.recycle(); bitmap.recycle(); if(decoded!==bitmap)decoded.recycle() }
    }
}
