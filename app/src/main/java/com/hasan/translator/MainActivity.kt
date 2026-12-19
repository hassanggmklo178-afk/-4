package com.hasan.translator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var arToEnTranslator: Translator
    private lateinit var enToArTranslator: Translator

    private lateinit var tvModelStatus: TextView
    private lateinit var tvDirection: TextView
    private lateinit var tvSourceLabel: TextView
    private lateinit var tvTargetLabel: TextView
    private lateinit var etInput: EditText
    private lateinit var tvOutput: TextView

    private var isArToEn = true
    private var isArToEnReady = false
    private var isEnToArReady = false

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { extractAndTranslateImage(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvModelStatus = findViewById(R.id.tvModelStatus)
        tvDirection = findViewById(R.id.tvDirection)
        tvSourceLabel = findViewById(R.id.tvSourceLabel)
        tvTargetLabel = findViewById(R.id.tvTargetLabel)
        etInput = findViewById(R.id.etInput)
        tvOutput = findViewById(R.id.tvOutput)

        val btnSwap = findViewById<MaterialButton>(R.id.btnSwap)
        val btnTranslate = findViewById<MaterialButton>(R.id.btnTranslate)
        val btnClear = findViewById<MaterialButton>(R.id.btnClear)
        val btnCopy = findViewById<MaterialButton>(R.id.btnCopy)
        val btnPickImage = findViewById<MaterialButton>(R.id.btnPickImage)

        arToEnTranslator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ARABIC)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
        )
        enToArTranslator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.ARABIC)
                .build()
        )

        updateDirectionUi()
        prepareModels()
        copyTessDataIfNeeded()

        btnSwap.setOnClickListener {
            isArToEn = !isArToEn
            val currentOut = tvOutput.text.toString()
            val currentIn = etInput.text.toString()
            if (currentOut.isNotBlank() && currentOut != "Translation will appear here..." && !currentOut.startsWith("Translating")) {
                etInput.setText(currentOut)
                tvOutput.text = currentIn
            }
            updateDirectionUi()
        }

        btnTranslate.setOnClickListener {
            val text = etInput.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "اكتب نصاً أولاً", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            translateText(text)
        }

        btnClear.setOnClickListener {
            etInput.setText("")
            tvOutput.text = "Translation will appear here..."
        }

        btnCopy.setOnClickListener {
            val result = tvOutput.text.toString()
            if (result.isNotBlank() && result != "Translation will appear here...") {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("translation", result))
                Toast.makeText(this, "تم نسخ الترجمة", Toast.LENGTH_SHORT).show()
            }
        }

        btnPickImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }
    }

    private fun prepareModels() {
        val conditions = DownloadConditions.Builder().build()
        tvModelStatus.text = "تحميل الحزم..."

        arToEnTranslator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                isArToEnReady = true
                refreshStatus()
            }
            .addOnFailureListener { e ->
                tvModelStatus.text = "يلزم إنترنت أول مرة"
                tvOutput.text = "تعذر تحميل حزمة AR→EN: ${e.localizedMessage}"
            }

        enToArTranslator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                isEnToArReady = true
                refreshStatus()
            }
            .addOnFailureListener { e ->
                tvModelStatus.text = "يلزم إنترنت أول مرة"
                tvOutput.text = "تعذر تحميل حزمة EN→AR: ${e.localizedMessage}"
            }
    }

    private fun refreshStatus() {
        tvModelStatus.text = when {
            isArToEnReady && isEnToArReady -> "جاهز (أوفلاين)"
            isArToEnReady || isEnToArReady -> "اتجاه واحد جاهز"
            else -> "جاري التجهيز..."
        }
    }

    private fun updateDirectionUi() {
        if (isArToEn) {
            tvDirection.text = "AR → EN"
            tvSourceLabel.text = "النص العربي (AR)"
            tvTargetLabel.text = "الترجمة الإنجليزية (EN)"
            etInput.hint = "اكتب النص العربي هنا للترجمة..."
        } else {
            tvDirection.text = "EN → AR"
            tvSourceLabel.text = "English Text (EN)"
            tvTargetLabel.text = "الترجمة العربية (AR)"
            etInput.hint = "Type English text here to translate..."
        }
    }

    private fun translateText(text: String) {
        val activeTranslator = if (isArToEn) arToEnTranslator else enToArTranslator
        val isReady = if (isArToEn) isArToEnReady else isEnToArReady

        if (!isReady) {
            Toast.makeText(this, "حزمة هذا الاتجاه ما زالت قيد التحميل", Toast.LENGTH_SHORT).show()
            return
        }

        tvOutput.text = "Translating..."
        activeTranslator.translate(text)
            .addOnSuccessListener { translated ->
                tvOutput.text = translated
            }
            .addOnFailureListener { e ->
                tvOutput.text = "خطأ في الترجمة: ${e.localizedMessage}"
            }
    }

    private fun copyTessDataIfNeeded() {
        val tessDir = File(filesDir, "tessdata")
        if (!tessDir.exists()) tessDir.mkdirs()

        listOf("ara.traineddata", "eng.traineddata").forEach { fileName ->
            val outFile = File(tessDir, fileName)
            if (!outFile.exists()) {
                try {
                    assets.open("tessdata/$fileName").use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun extractAndTranslateImage(uri: Uri) {
        tvOutput.text = "جاري قراءة النص من الصورة..."
        Thread {
            try {
                val inputStream = contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (bitmap == null) {
                    runOnUiThread { tvOutput.text = "تعذر فتح الصورة." }
                    return@Thread
                }

                val tess = TessBaseAPI()
                val lang = if (isArToEn) "ara+eng" else "eng+ara"
                val initialized = tess.init(filesDir.absolutePath, lang)
                if (!initialized) {
                    tess.recycle()
                    runOnUiThread { tvOutput.text = "تعذر تهيئة محرك قراءة الصور." }
                    return@Thread
                }

                tess.setImage(bitmap)
                val extractedText = tess.utF8Text?.trim().orEmpty()
                tess.recycle()

                runOnUiThread {
                    if (extractedText.isEmpty()) {
                        tvOutput.text = "لم يتم العثور على نص واضح في الصورة."
                    } else {
                        etInput.setText(extractedText)
                        translateText(extractedText)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvOutput.text = "خطأ في قراءة الصورة: ${e.localizedMessage}"
                }
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        arToEnTranslator.close()
        enToArTranslator.close()
    }
}
