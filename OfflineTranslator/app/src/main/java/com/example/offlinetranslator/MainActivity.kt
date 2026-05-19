package com.example.offlinetranslator

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

// Класс для хранения записи истории
data class TranslationHistory(
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String
)

class MainActivity : AppCompatActivity() {

    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner
    private lateinit var sourceEditText: EditText
    private lateinit var translateButton: Button
    private lateinit var resultTextView: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var swapButton: ImageButton
    private lateinit var historyRecyclerView: RecyclerView

    private val historyList = mutableListOf<TranslationHistory>()
    private lateinit var historyAdapter: HistoryAdapter

    private val languages = mapOf(
        "en" to "Английский",
        "ru" to "Русский",
        "de" to "Немецкий",
        "fr" to "Французский",
        "es" to "Испанский",
        "zh" to "Китайский",
        "ja" to "Японский",
        "ko" to "Корейский",
        "it" to "Итальянский",
        "pt" to "Португальский"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sourceSpinner = findViewById(R.id.sourceLangSpinner)
        targetSpinner = findViewById(R.id.targetLangSpinner)
        sourceEditText = findViewById(R.id.sourceEditText)
        translateButton = findViewById(R.id.translateButton)
        resultTextView = findViewById(R.id.resultTextView)
        progressBar = findViewById(R.id.progressBar)
        swapButton = findViewById(R.id.swapButton)
        historyRecyclerView = findViewById(R.id.historyRecyclerView)

        // Включаем прокрутку в поле результата
        resultTextView.movementMethod = android.text.method.ScrollingMovementMethod()

        // Настройка RecyclerView для истории
        historyAdapter = HistoryAdapter(historyList) { historyItem ->
            // При нажатии на элемент истории — восстанавливаем перевод
            sourceEditText.setText(historyItem.sourceText)
            resultTextView.text = historyItem.translatedText
            val langNames = languages.values.toList()
            sourceSpinner.setSelection(langNames.indexOf(historyItem.sourceLang))
            targetSpinner.setSelection(langNames.indexOf(historyItem.targetLang))
        }
        historyRecyclerView.layoutManager = LinearLayoutManager(this)
        historyRecyclerView.adapter = historyAdapter

        // Заполняем спиннеры
        val langNames = languages.values.toList()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, langNames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sourceSpinner.adapter = adapter
        targetSpinner.adapter = adapter

        sourceSpinner.setSelection(langNames.indexOf("Русский"))
        targetSpinner.setSelection(langNames.indexOf("Английский"))

        // Кнопка свапа с обменом текстами
        swapButton.setOnClickListener {
            val sourcePos = sourceSpinner.selectedItemPosition
            val targetPos = targetSpinner.selectedItemPosition

            val inputText = sourceEditText.text.toString()
            val translatedText = resultTextView.text.toString()

            sourceSpinner.setSelection(targetPos)
            targetSpinner.setSelection(sourcePos)

            sourceEditText.setText(translatedText)
            resultTextView.text = inputText
        }

        translateButton.setOnClickListener {
            doTranslation()
        }
        findViewById<View>(android.R.id.content).setOnClickListener {
            hideKeyboard()
        }
    }
    private fun hideKeyboard() {
        val view = currentFocus
        if (view != null) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
        }
    }
    private fun doTranslation() {
        hideKeyboard()
        val sourceLangName = sourceSpinner.selectedItem.toString()
        val targetLangName = targetSpinner.selectedItem.toString()

        val sourceLangCode = languages.entries.first { it.value == sourceLangName }.key
        val targetLangCode = languages.entries.first { it.value == targetLangName }.key

        val sourceText = sourceEditText.text.toString().trim()
        if (sourceText.isEmpty()) {
            Toast.makeText(this, "Введите текст", Toast.LENGTH_SHORT).show()
            return
        }

        val sourceLang = TranslateLanguage.fromLanguageTag(sourceLangCode)!!
        val targetLang = TranslateLanguage.fromLanguageTag(targetLangCode)!!

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()
        val translator = Translation.getClient(options)

        progressBar.visibility = View.VISIBLE
        resultTextView.text = ""

        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(sourceText)
                    .addOnSuccessListener { translatedText ->
                        resultTextView.text = translatedText
                        progressBar.visibility = View.GONE

                        // Сохраняем перевод в историю
                        val historyItem = TranslationHistory(
                            sourceText = sourceText,
                            translatedText = translatedText,
                            sourceLang = sourceLangName,
                            targetLang = targetLangName
                        )
                        historyList.add(0, historyItem) // в начало списка
                        if (historyList.size > 50) {
                            historyList.removeAt(historyList.size - 1)
                        }
                        historyAdapter.notifyDataSetChanged()
                    }
                    .addOnFailureListener { e ->
                        resultTextView.text = "Ошибка перевода: ${e.message}"
                        progressBar.visibility = View.GONE
                    }
            }
            .addOnFailureListener { e ->
                resultTextView.text = "Ошибка загрузки модели: ${e.message}"
                progressBar.visibility = View.GONE
            }
    }
}

// Адаптер для истории переводов
class HistoryAdapter(
    private val historyList: List<TranslationHistory>,
    private val onItemClick: (TranslationHistory) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val sourceText: TextView = view.findViewById(R.id.historySourceText)
        val translatedText: TextView = view.findViewById(R.id.historyTranslatedText)
        val languages: TextView = view.findViewById(R.id.historyLanguages)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_translation_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = historyList[position]
        holder.sourceText.text = item.sourceText
        holder.translatedText.text = item.translatedText
        holder.languages.text = "${item.sourceLang} → ${item.targetLang}"

        holder.itemView.setOnClickListener {
            onItemClick(item)
        }
    }

    override fun getItemCount() = historyList.size
}