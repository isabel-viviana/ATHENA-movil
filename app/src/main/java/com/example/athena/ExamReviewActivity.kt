package com.example.athena

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.QuestionDetailDto
import com.example.athena.util.AthenaImageLoader
import com.example.athena.util.PracticeSessionCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pantalla real de revisión pregunta por pregunta alimentada por questions_detail
 * de GET /api/v1/student/exams/{id}/results (o la sesión de Práctica recién concluida).
 */
class ExamReviewActivity : AppCompatActivity() {

    private var allDetails: List<QuestionDetailDto> = emptyList()
    private var filteredDetails: List<QuestionDetailDto> = emptyList()
    private var currentIndex = 0
    private var currentFilterMode = 0 // 0=Todas, 1=Incorrectas, 2=Sin responder

    private lateinit var tvReviewCounter: TextView
    private lateinit var tvReviewFilter: TextView
    private lateinit var pbReviewLoading: ProgressBar
    private lateinit var scrollReviewContent: ScrollView
    private lateinit var tvReviewVerdictBadge: TextView
    private lateinit var layoutReviewStimulus: LinearLayout
    private lateinit var tvReviewStimulusTitle: TextView
    private lateinit var containerReviewStimulusImages: LinearLayout
    private lateinit var tvReviewStimulusText: TextView
    private lateinit var tvReviewAreaTopic: TextView
    private lateinit var tvReviewStatement: TextView
    private lateinit var containerReviewQuestionImages: LinearLayout
    private lateinit var containerReviewOptions: LinearLayout
    private lateinit var tvReviewExplanation: TextView
    private lateinit var btnReviewPrev: Button
    private lateinit var btnReviewNext: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam_review)

        val isPractice = intent.getBooleanExtra("IS_PRACTICE", false)
        val attemptId = intent.getStringExtra("EXAM_ATTEMPT_ID")?.trim().orEmpty()
        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: "Revisión de Respuestas"

        findViewById<TextView>(R.id.btnCloseReview).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvReviewTitle).text = examTitle

        tvReviewCounter = findViewById(R.id.tvReviewCounter)
        tvReviewFilter = findViewById(R.id.tvReviewFilter)
        pbReviewLoading = findViewById(R.id.pbReviewLoading)
        scrollReviewContent = findViewById(R.id.scrollReviewContent)
        tvReviewVerdictBadge = findViewById(R.id.tvReviewVerdictBadge)
        layoutReviewStimulus = findViewById(R.id.layoutReviewStimulus)
        tvReviewStimulusTitle = findViewById(R.id.tvReviewStimulusTitle)
        containerReviewStimulusImages = findViewById(R.id.containerReviewStimulusImages)
        tvReviewStimulusText = findViewById(R.id.tvReviewStimulusText)
        tvReviewAreaTopic = findViewById(R.id.tvReviewAreaTopic)
        tvReviewStatement = findViewById(R.id.tvReviewStatement)
        containerReviewQuestionImages = findViewById(R.id.containerReviewQuestionImages)
        containerReviewOptions = findViewById(R.id.containerReviewOptions)
        tvReviewExplanation = findViewById(R.id.tvReviewExplanation)
        btnReviewPrev = findViewById(R.id.btnReviewPrev)
        btnReviewNext = findViewById(R.id.btnReviewNext)

        tvReviewFilter.setOnClickListener {
            val labels = arrayOf("Todas las preguntas", "Solo incorrectas", "Solo sin responder")
            AlertDialog.Builder(this)
                .setTitle("Filtrar revisión")
                .setItems(labels) { _, which ->
                    applyFilter(which)
                }
                .show()
        }

        btnReviewPrev.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                renderCurrentDetail()
            }
        }

        btnReviewNext.setOnClickListener {
            if (currentIndex < filteredDetails.size - 1) {
                currentIndex++
                renderCurrentDetail()
            } else {
                finish()
            }
        }

        if (isPractice) {
            pbReviewLoading.visibility = View.GONE
            allDetails = PracticeSessionCache.lastSession?.questionsDetail.orEmpty()
            applyFilter(0)
        } else {
            loadExamResultsForReview(attemptId)
        }
    }

    private fun loadExamResultsForReview(attemptId: String) {
        if (attemptId.isEmpty()) {
            pbReviewLoading.visibility = View.GONE
            Toast.makeText(this, "Identificador de simulacro vacío.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        pbReviewLoading.visibility = View.VISIBLE
        scrollReviewContent.visibility = View.GONE

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = ApiClient.getQuestionBankService(this@ExamReviewActivity)
                    .getExamResults(attemptId)

                withContext(Dispatchers.Main) {
                    pbReviewLoading.visibility = View.GONE
                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        allDetails = response.body()!!.data!!.questions_detail
                        scrollReviewContent.visibility = View.VISIBLE
                        applyFilter(0)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible cargar la revisión de respuestas."
                        )
                        Toast.makeText(this@ExamReviewActivity, errMsg, Toast.LENGTH_LONG).show()
                        finish()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    pbReviewLoading.visibility = View.GONE
                    Toast.makeText(this@ExamReviewActivity, netErr, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    private fun applyFilter(mode: Int) {
        currentFilterMode = mode
        val candidate = when (mode) {
            1 -> allDetails.filter { !it.is_correct && !it.is_omitted }
            2 -> allDetails.filter { it.is_omitted }
            else -> allDetails
        }

        if (candidate.isEmpty() && mode != 0) {
            Toast.makeText(this, "No tienes preguntas en esa categoría.", Toast.LENGTH_SHORT).show()
            currentFilterMode = 0
            filteredDetails = allDetails
        } else {
            filteredDetails = candidate
        }

        tvReviewFilter.text = when (currentFilterMode) {
            1 -> "Incorrectas ▼"
            2 -> "Sin responder ▼"
            else -> "Todas ▼"
        }

        currentIndex = 0
        renderCurrentDetail()
    }

    private fun renderCurrentDetail() {
        if (filteredDetails.isEmpty()) {
            tvReviewCounter.text = "Sin preguntas para mostrar."
            scrollReviewContent.visibility = View.GONE
            return
        }

        scrollReviewContent.visibility = View.VISIBLE
        val item = filteredDetails[currentIndex]

        tvReviewCounter.text =
            "Mostrando ${currentIndex + 1} de ${filteredDetails.size} (Reactivo oficial #${item.order})"

        // Veredicto claro: Correcta / Incorrecta / Sin responder
        when {
            item.is_omitted -> {
                tvReviewVerdictBadge.text =
                    "⚪ SIN RESPONDER • Respuesta correcta: Opción ${item.correct_option_letter ?: "-"}"
                tvReviewVerdictBadge.setTextColor(Color.parseColor("#FBBF24"))
            }
            item.is_correct -> {
                tvReviewVerdictBadge.text =
                    "✅ CORRECTA • Tu respuesta: Opción ${item.user_selected_option ?: item.correct_option_letter ?: "-"}"
                tvReviewVerdictBadge.setTextColor(Color.parseColor("#34D399"))
            }
            else -> {
                tvReviewVerdictBadge.text =
                    "❌ INCORRECTA • Elegiste: ${item.user_selected_option ?: "-"} | Correcta: ${item.correct_option_letter ?: "-"}"
                tvReviewVerdictBadge.setTextColor(Color.parseColor("#F87171"))
            }
        }

        // Estímulo
        val stim = item.stimulus
        if (stim != null && (!stim.title.isNullOrBlank() || !stim.resolveText().isNullOrBlank() || stim.resolveAllImagePaths().isNotEmpty())) {
            layoutReviewStimulus.visibility = View.VISIBLE
            tvReviewStimulusTitle.text = stim.title ?: "Contexto de lectura"
            tvReviewStimulusText.text = stim.resolveText() ?: ""
            tvReviewStimulusText.visibility = if (stim.resolveText().isNullOrBlank()) View.GONE else View.VISIBLE
            AthenaImageLoader.renderMediaAssetsIntoContainer(
                context = this,
                scope = lifecycleScope,
                container = containerReviewStimulusImages,
                rawPaths = stim.resolveAllImagePaths(),
                captionPrefix = stim.title ?: "Contexto"
            )
        } else {
            layoutReviewStimulus.visibility = View.GONE
        }

        // Área y enunciado
        val topicSuffix = item.topic_name?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
        tvReviewAreaTopic.text = "${item.subject_name ?: "Área ICFES"}$topicSuffix"
        tvReviewStatement.text = item.statement ?: ""

        AthenaImageLoader.renderMediaAssetsIntoContainer(
            context = this,
            scope = lifecycleScope,
            container = containerReviewQuestionImages,
            rawPaths = item.resolveAllImagePaths(),
            captionPrefix = "Reactivo #${item.order}"
        )

        // Opciones
        containerReviewOptions.removeAllViews()
        val density = resources.displayMetrics.density
        item.options.forEach { opt ->
            val isCorrect = opt.is_correct == true ||
                opt.id == item.correct_option_id ||
                opt.option_letter.equals(item.correct_option_letter, ignoreCase = true)
            val isSelected = !item.is_omitted && (
                opt.id == item.user_selected_id ||
                    opt.option_letter.equals(item.user_selected_option, ignoreCase = true)
                )

            val card = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
                orientation = LinearLayout.VERTICAL
                val pad = (12 * density).toInt()
                setPadding(pad, pad, pad, pad)
                setBackgroundColor(
                    when {
                        isCorrect -> Color.parseColor("#0F2E24")
                        isSelected && !isCorrect -> Color.parseColor("#34141A")
                        else -> Color.parseColor("#0A1128")
                    }
                )
            }

            val prefix = when {
                isCorrect && isSelected -> "✅ [Tu elección • Correcta] "
                isCorrect -> "✅ [Clave correcta] "
                isSelected -> "❌ [Tu elección] "
                else -> ""
            }

            val tvOpt = TextView(this).apply {
                text = "$prefix${opt.option_letter}) ${opt.option_text ?: ""}"
                setTextColor(
                    when {
                        isCorrect -> Color.parseColor("#34D399")
                        isSelected -> Color.parseColor("#F87171")
                        else -> Color.parseColor("#E2E8F0")
                    }
                )
                textSize = 14f
                if (isCorrect || isSelected) setTypeface(null, Typeface.BOLD)
            }
            card.addView(tvOpt)

            if (!opt.option_image_path.isNullOrBlank()) {
                val imgBox = LinearLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = (6 * density).toInt() }
                    orientation = LinearLayout.VERTICAL
                }
                card.addView(imgBox)
                AthenaImageLoader.renderMediaAssetsIntoContainer(
                    context = this,
                    scope = lifecycleScope,
                    container = imgBox,
                    rawPaths = listOf(opt.option_image_path),
                    captionPrefix = "Opción ${opt.option_letter}"
                )
            }

            containerReviewOptions.addView(card)
        }

        tvReviewExplanation.text = item.explanation?.takeIf { it.isNotBlank() }
            ?: "Sin justificación adicional registrada para este reactivo."

        btnReviewPrev.isEnabled = currentIndex > 0
        btnReviewPrev.alpha = if (currentIndex > 0) 1.0f else 0.5f
        btnReviewNext.text = if (currentIndex == filteredDetails.size - 1) "Finalizar Revisión" else "Siguiente"

        scrollReviewContent.post { scrollReviewContent.smoothScrollTo(0, 0) }
    }
}
