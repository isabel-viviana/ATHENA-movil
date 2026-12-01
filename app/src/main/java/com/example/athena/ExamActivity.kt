package com.example.athena

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.OptionDto
import com.example.athena.data.models.PracticeAnswerRequest
import com.example.athena.data.models.PracticeAnswerResultDto
import com.example.athena.data.models.QuestionDetailDto
import com.example.athena.data.models.QuestionDto
import com.example.athena.data.models.SaveExamAnswerRequest
import com.example.athena.data.models.SubjectPerformanceDto
import com.example.athena.util.AthenaImageLoader
import com.example.athena.util.PracticeQuestionSelector
import com.example.athena.util.PracticeSessionCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ExamActivity : AppCompatActivity() {

    private var isPracticeMode: Boolean = false
    private var isReviewPracticeMode: Boolean = false
    private var examAttemptId: String = ""
    private var practiceSubjectId: Int = 1
    private var practiceAreaName: String = "Lectura Crítica"
    private var requestedCount: Int = 10
    private var difficultyFilter: String = "all"

    private var questions: List<QuestionDto> = emptyList()
    private var currentQuestionIndex: Int = 0
    private var stimulusCollapsed: Boolean = false
    private var lastDisplayedStimulusKey: String? = null

    // Estado por pregunta (clave = question.id UUID)
    private val selectedOptionIds = HashMap<String, String>()
    private val selectedOptionLetters = HashMap<String, String>()
    private val flaggedQuestions = HashSet<String>()
    private val practiceFeedbacks = HashMap<String, PracticeAnswerResultDto>()
    private val questionSpentSeconds = HashMap<String, Int>()
    private var questionDisplayTimestampMs: Long = System.currentTimeMillis()
    private var sessionStartMillis: Long = System.currentTimeMillis()

    // Cronómetros (regresivo real para Simulacro; ascendente para Práctica)
    private var examCountDownTimer: CountDownTimer? = null
    private val practiceClockHandler = Handler(Looper.getMainLooper())
    private var practiceElapsedSeconds = 0
    private val practiceClockRunnable = object : Runnable {
        override fun run() {
            practiceElapsedSeconds++
            val mins = practiceElapsedSeconds / 60
            val secs = practiceElapsedSeconds % 60
            tvTimer.text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
            practiceClockHandler.postDelayed(this, 1000L)
        }
    }

    private val isSubmittingPracticeAnswer = AtomicBoolean(false)
    private val isFinishingExam = AtomicBoolean(false)
    private var suppressRadioListener = false

    // Vistas
    private lateinit var tvExamTitle: TextView
    private lateinit var tvExamStatusCounters: TextView
    private lateinit var btnQuestionMap: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvQuestionCounter: TextView
    private lateinit var btnFlagQuestion: TextView
    private lateinit var progressBarExam: ProgressBar
    private lateinit var layoutExamState: LinearLayout
    private lateinit var pbExamState: ProgressBar
    private lateinit var tvExamStateMessage: TextView
    private lateinit var btnRetryLoadExam: Button
    private lateinit var scrollExamContent: ScrollView
    private lateinit var layoutStimulusCard: LinearLayout
    private lateinit var tvStimulusGroupBadge: TextView
    private lateinit var btnToggleStimulus: TextView
    private lateinit var layoutStimulusBody: LinearLayout
    private lateinit var tvStimulusTitle: TextView
    private lateinit var tvStimulusInstructions: TextView
    private lateinit var containerStimulusImages: LinearLayout
    private lateinit var tvStimulusText: TextView
    private lateinit var tvStimulusVisualTranscription: TextView
    private lateinit var tvQuestionSubjectBadge: TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var containerQuestionImages: LinearLayout
    private lateinit var radioGroupOptions: RadioGroup
    private lateinit var optionButtons: List<RadioButton>
    private lateinit var optionImageContainers: List<LinearLayout>
    private lateinit var btnConfirmPracticeAnswer: Button
    private lateinit var layoutPracticeFeedback: LinearLayout
    private lateinit var tvFeedbackHeader: TextView
    private lateinit var tvFeedbackExplanation: TextView
    private lateinit var layoutBottomControls: LinearLayout
    private lateinit var btnPrev: Button
    private lateinit var btnNext: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam)

        isPracticeMode = intent.getBooleanExtra("IS_PRACTICE", false)
        isReviewPracticeMode = intent.getBooleanExtra("IS_REVIEW_MODE", false)
        examAttemptId = intent.getStringExtra("EXAM_ATTEMPT_ID")?.trim().orEmpty()
        practiceSubjectId = intent.getIntExtra("SUBJECT_ID", 1)
        practiceAreaName = intent.getStringExtra("AREA_NAME") ?: "Lectura Crítica"
        requestedCount = intent.getIntExtra("REQUESTED_COUNT", 10)
        difficultyFilter = intent.getStringExtra("DIFFICULTY_FILTER") ?: "all"

        bindViews()

        val initialTitle = intent.getStringExtra("EXAM_TITLE")
            ?: if (isPracticeMode) "Práctica de $practiceAreaName" else "Simulacro Oficial ICFES"
        tvExamTitle.text = initialTitle

        setupInteractions()
        setupBackNavigationProtection()
        loadSessionData()
    }

    private fun bindViews() {
        tvExamTitle = findViewById(R.id.tvExamTitle)
        tvExamStatusCounters = findViewById(R.id.tvExamStatusCounters)
        btnQuestionMap = findViewById(R.id.btnQuestionMap)
        tvTimer = findViewById(R.id.tvTimer)
        tvQuestionCounter = findViewById(R.id.tvQuestionCounter)
        btnFlagQuestion = findViewById(R.id.btnFlagQuestion)
        progressBarExam = findViewById(R.id.progressBarExam)
        layoutExamState = findViewById(R.id.layoutExamState)
        pbExamState = findViewById(R.id.pbExamState)
        tvExamStateMessage = findViewById(R.id.tvExamStateMessage)
        btnRetryLoadExam = findViewById(R.id.btnRetryLoadExam)
        scrollExamContent = findViewById(R.id.scrollExamContent)
        layoutStimulusCard = findViewById(R.id.layoutStimulusCard)
        tvStimulusGroupBadge = findViewById(R.id.tvStimulusGroupBadge)
        btnToggleStimulus = findViewById(R.id.btnToggleStimulus)
        layoutStimulusBody = findViewById(R.id.layoutStimulusBody)
        tvStimulusTitle = findViewById(R.id.tvStimulusTitle)
        tvStimulusInstructions = findViewById(R.id.tvStimulusInstructions)
        containerStimulusImages = findViewById(R.id.containerStimulusImages)
        tvStimulusText = findViewById(R.id.tvStimulusText)
        tvStimulusVisualTranscription = findViewById(R.id.tvStimulusVisualTranscription)
        tvQuestionSubjectBadge = findViewById(R.id.tvQuestionSubjectBadge)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        containerQuestionImages = findViewById(R.id.containerQuestionImages)
        radioGroupOptions = findViewById(R.id.radioGroupOptions)
        optionButtons = listOf(
            findViewById(R.id.rbOptionA),
            findViewById(R.id.rbOptionB),
            findViewById(R.id.rbOptionC),
            findViewById(R.id.rbOptionD)
        )
        optionImageContainers = listOf(
            findViewById(R.id.containerOptionImageA),
            findViewById(R.id.containerOptionImageB),
            findViewById(R.id.containerOptionImageC),
            findViewById(R.id.containerOptionImageD)
        )
        btnConfirmPracticeAnswer = findViewById(R.id.btnConfirmPracticeAnswer)
        layoutPracticeFeedback = findViewById(R.id.layoutPracticeFeedback)
        tvFeedbackHeader = findViewById(R.id.tvFeedbackHeader)
        tvFeedbackExplanation = findViewById(R.id.tvFeedbackExplanation)
        layoutBottomControls = findViewById(R.id.layoutBottomControls)
        btnPrev = findViewById(R.id.btnPrev)
        btnNext = findViewById(R.id.btnNext)
    }

    private fun setupInteractions() {
        btnRetryLoadExam.setOnClickListener { loadSessionData() }

        btnToggleStimulus.setOnClickListener {
            stimulusCollapsed = !stimulusCollapsed
            layoutStimulusBody.visibility = if (stimulusCollapsed) View.GONE else View.VISIBLE
            btnToggleStimulus.text = if (stimulusCollapsed) "Expandir lectura ▼" else "Contraer ▲"
        }

        btnQuestionMap.setOnClickListener {
            if (questions.isNotEmpty()) {
                showQuestionNavigatorDialog()
            }
        }

        btnFlagQuestion.setOnClickListener {
            val q = questions.getOrNull(currentQuestionIndex) ?: return@setOnClickListener
            val nowFlagged = if (flaggedQuestions.contains(q.id)) {
                flaggedQuestions.remove(q.id)
                false
            } else {
                flaggedQuestions.add(q.id)
                true
            }
            updateFlagButtonVisual(nowFlagged)
            updateHeaderCounters()
            if (!isPracticeMode && examAttemptId.isNotEmpty()) {
                persistExamAnswerAsync(q.id)
            }
        }

        radioGroupOptions.setOnCheckedChangeListener { _, checkedId ->
            if (suppressRadioListener || checkedId == -1) return@setOnCheckedChangeListener
            val q = questions.getOrNull(currentQuestionIndex) ?: return@setOnCheckedChangeListener
            if (isPracticeMode && practiceFeedbacks.containsKey(q.id)) return@setOnCheckedChangeListener

            val optIdx = optionButtons.indexOfFirst { it.id == checkedId }
            val chosenOpt = q.options.getOrNull(optIdx) ?: return@setOnCheckedChangeListener

            selectedOptionIds[q.id] = chosenOpt.id
            selectedOptionLetters[q.id] = chosenOpt.option_letter
            recordElapsedOnCurrentQuestion()
            updateHeaderCounters()

            if (isPracticeMode) {
                btnConfirmPracticeAnswer.isEnabled = true
            } else if (examAttemptId.isNotEmpty()) {
                persistExamAnswerAsync(q.id)
            }
        }

        btnConfirmPracticeAnswer.setOnClickListener {
            confirmCurrentPracticeAnswer()
        }

        btnPrev.setOnClickListener {
            recordElapsedOnCurrentQuestion()
            if (currentQuestionIndex > 0) {
                currentQuestionIndex--
                displayQuestion(currentQuestionIndex)
            }
        }

        btnNext.setOnClickListener {
            recordElapsedOnCurrentQuestion()
            if (currentQuestionIndex < questions.size - 1) {
                currentQuestionIndex++
                displayQuestion(currentQuestionIndex)
            } else {
                requestFinishConfirmation()
            }
        }
    }

    private fun setupBackNavigationProtection() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (questions.isEmpty()) {
                    finish()
                    return
                }
                val title = if (isPracticeMode) "¿Salir de la práctica?" else "¿Salir del simulacro?"
                val msg = if (isPracticeMode) {
                    "Las respuestas que ya hayas comprobado quedaron guardadas en tu progreso académico."
                } else {
                    "Tus respuestas actuales ya están guardadas en el servidor y podrás reanudar este simulacro mientras quede tiempo disponible."
                }
                AlertDialog.Builder(this@ExamActivity)
                    .setTitle(title)
                    .setMessage(msg)
                    .setPositiveButton("Salir") { _, _ -> finish() }
                    .setNegativeButton("Continuar aquí", null)
                    .show()
            }
        })
    }

    private fun loadSessionData() {
        showLoadingState("Consultando reactivos verificados en Question Bank...")
        if (isPracticeMode) {
            loadPracticeQuestions()
        } else {
            loadExamAttempt()
        }
    }

    private fun loadPracticeQuestions() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(this@ExamActivity)
                val response = qbApi.getQuestions(
                    subjectId = practiceSubjectId,
                    perPage = 100,
                    page = 1
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body()?.isOk == true) {
                        val allPublished = response.body()?.data.orEmpty()
                        val selection = PracticeQuestionSelector.selectForPractice(
                            allPublished = allPublished,
                            requestedCount = requestedCount,
                            difficultyFilter = difficultyFilter,
                            allowReviewIfCompleted = isReviewPracticeMode
                        )

                        if (selection.selectedQuestions.isEmpty()) {
                            if (selection.totalPublished > 0 && selection.pendingCount == 0 && !isReviewPracticeMode) {
                                AlertDialog.Builder(this@ExamActivity)
                                    .setTitle("¡Área completada!")
                                    .setMessage(
                                        "Ya respondiste las ${selection.totalPublished} preguntas disponibles de $practiceAreaName. ¿Deseas iniciar en Modo Repaso?"
                                    )
                                    .setPositiveButton("Sí, Modo Repaso") { _, _ ->
                                        isReviewPracticeMode = true
                                        tvExamTitle.text = "Repaso de $practiceAreaName"
                                        loadPracticeQuestions()
                                    }
                                    .setNegativeButton("Volver") { _, _ -> finish() }
                                    .setCancelable(false)
                                    .show()
                            } else {
                                showErrorState("No hay preguntas publicadas disponibles para esta configuración.")
                            }
                            return@withContext
                        }

                        questions = selection.selectedQuestions
                        isReviewPracticeMode = selection.isReviewMode
                        if (isReviewPracticeMode && !tvExamTitle.text.toString().startsWith("Repaso")) {
                            tvExamTitle.text = "Repaso de $practiceAreaName"
                        }

                        sessionStartMillis = System.currentTimeMillis()
                        startPracticeClock()
                        showContentState()
                        currentQuestionIndex = 0
                        displayQuestion(0)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible obtener las preguntas de práctica."
                        )
                        showErrorState(errMsg)
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    showErrorState(netErr)
                }
            }
        }
    }

    private fun loadExamAttempt() {
        if (examAttemptId.isEmpty()) {
            showErrorState("Identificador de simulacro no válido.")
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(this@ExamActivity)
                val response = qbApi.getExamAttempt(examAttemptId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        val sessionData = response.body()!!.data!!
                        val attempt = sessionData.attempt
                        val loadedQuestions = sessionData.questions

                        if (attempt == null) {
                            showErrorState("No se encontraron los metadatos del simulacro.")
                            return@withContext
                        }

                        // Si el servidor ya lo auto-finalizó por expiración, ir directo a resultados
                        if (attempt.status == "completed") {
                            Toast.makeText(
                                this@ExamActivity,
                                "Este simulacro ya ha finalizado. Abriendo resultados oficiales...",
                                Toast.LENGTH_LONG
                            ).show()
                            navigateToExamResults(attempt.id, attempt.title ?: "Simulacro ICFES")
                            return@withContext
                        }

                        if (loadedQuestions.isEmpty()) {
                            showErrorState("El simulacro no contiene preguntas asignadas.")
                            return@withContext
                        }

                        questions = loadedQuestions
                        tvExamTitle.text = attempt.title ?: "Simulacro Oficial ICFES"

                        // Restaurar respuestas ya guardadas y preguntas marcadas para revisión
                        selectedOptionIds.clear()
                        selectedOptionLetters.clear()
                        flaggedQuestions.clear()
                        attempt.flagged_question_ids?.forEach { flaggedQuestions.add(it) }

                        sessionData.resolveAnswersMap().forEach { (qId, saved) ->
                            if (!saved.selected_option_id.isNullOrBlank()) {
                                selectedOptionIds[qId] = saved.selected_option_id
                            }
                            if (!saved.selected_option_letter.isNullOrBlank()) {
                                selectedOptionLetters[qId] = saved.selected_option_letter
                            }
                            if (saved.flagged) {
                                flaggedQuestions.add(qId)
                            }
                            if (saved.time_spent_seconds > 0) {
                                questionSpentSeconds[qId] = saved.time_spent_seconds
                            }
                        }

                        val remainingSec = attempt.resolveRemainingSeconds()
                        startExamCountdown(remainingSec * 1000L)

                        // Posicionar al estudiante en la primera pregunta sin responder al reanudar
                        val firstUnanswered = questions.indexOfFirst { !selectedOptionIds.containsKey(it.id) }
                        currentQuestionIndex = if (firstUnanswered >= 0) firstUnanswered else 0

                        btnFlagQuestion.visibility = View.VISIBLE
                        showContentState()
                        displayQuestion(currentQuestionIndex)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible cargar el simulacro."
                        )
                        showErrorState(errMsg)
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    showErrorState(netErr)
                }
            }
        }
    }

    private fun displayQuestion(index: Int) {
        if (index !in questions.indices) return
        val q = questions[index]
        questionDisplayTimestampMs = System.currentTimeMillis()

        tvQuestionCounter.text = "Pregunta ${index + 1} de ${questions.size}"
        progressBarExam.max = questions.size
        progressBarExam.progress = index + 1
        updateHeaderCounters()

        val subjectLabel = q.subject?.name ?: practiceAreaName
        val topicLabel = q.topic?.name?.takeIf { it.isNotBlank() }
        tvQuestionSubjectBadge.text = if (topicLabel != null) {
            "$subjectLabel • $topicLabel"
        } else {
            subjectLabel
        }

        // 1. Renderizar Estímulo compartido si existe
        val stimulus = q.stimulus
        val stimGroupKey = q.resolveStimulusGroupKey()
        val hasStimulusContent = stimulus != null && (
            !stimulus.title.isNullOrBlank() ||
                !stimulus.instructions.isNullOrBlank() ||
                !stimulus.resolveText().isNullOrBlank() ||
                stimulus.resolveAllImagePaths().isNotEmpty()
            )

        if (hasStimulusContent) {
            val stim = stimulus!!
            layoutStimulusCard.visibility = View.VISIBLE

            // Calcular cuántas preguntas del intento/práctica pertenecen a este mismo estímulo
            val groupIndices = if (stimGroupKey != null) {
                questions.mapIndexedNotNull { idx, item ->
                    if (item.resolveStimulusGroupKey() == stimGroupKey) idx + 1 else null
                }
            } else {
                listOf(index + 1)
            }

            tvStimulusGroupBadge.text = if (groupIndices.size > 1) {
                "📖 Contexto compartido (Preguntas ${groupIndices.first()} a ${groupIndices.last()})"
            } else {
                "📖 Contexto de lectura"
            }

            // Si cambiamos a un nuevo estímulo, expandirlo automáticamente; si seguimos en el mismo, respetar preferencia
            if (stimGroupKey != lastDisplayedStimulusKey) {
                stimulusCollapsed = false
                lastDisplayedStimulusKey = stimGroupKey
            }
            layoutStimulusBody.visibility = if (stimulusCollapsed) View.GONE else View.VISIBLE
            btnToggleStimulus.text = if (stimulusCollapsed) "Expandir lectura ▼" else "Contraer ▲"

            bindOptionalText(tvStimulusTitle, stim.title)
            bindOptionalText(tvStimulusInstructions, stim.instructions)
            bindOptionalText(tvStimulusText, stim.resolveText())
            bindOptionalText(
                tvStimulusVisualTranscription,
                stim.visual_transcription?.let { "Descripción visual: $it" }
            )

            AthenaImageLoader.renderMediaAssetsIntoContainer(
                context = this,
                scope = lifecycleScope,
                container = containerStimulusImages,
                rawPaths = stim.resolveAllImagePaths(),
                captionPrefix = stim.title ?: "Contexto visual"
            )
        } else {
            layoutStimulusCard.visibility = View.GONE
            lastDisplayedStimulusKey = null
        }

        // 2. Renderizar Enunciado e Imágenes de la Pregunta
        tvQuestionText.text = q.statement?.takeIf { it.isNotBlank() } ?: "Observa el recurso y selecciona la respuesta correcta."
        AthenaImageLoader.renderMediaAssetsIntoContainer(
            context = this,
            scope = lifecycleScope,
            container = containerQuestionImages,
            rawPaths = q.resolveAllImagePaths(),
            captionPrefix = "Pregunta ${index + 1}"
        )

        // 3. Renderizar Opciones A, B, C, D y sus posibles imágenes
        suppressRadioListener = true
        radioGroupOptions.clearCheck()
        val savedOptionId = selectedOptionIds[q.id]
        val feedback = practiceFeedbacks[q.id]
        val isConfirmedInPractice = isPracticeMode && feedback != null

        for (i in optionButtons.indices) {
            val rb = optionButtons[i]
            val imgContainer = optionImageContainers[i]
            val opt: OptionDto? = q.options.getOrNull(i)

            if (opt != null) {
                val optText = opt.option_text?.takeIf { it.isNotBlank() } ?: "Ver imagen de la opción ${opt.option_letter}"
                rb.text = "${opt.option_letter}) $optText"
                rb.visibility = View.VISIBLE
                rb.isEnabled = !isConfirmedInPractice

                if (savedOptionId != null && opt.id == savedOptionId) {
                    rb.isChecked = true
                }

                // Colorear estado según retroalimentación real en modo Práctica
                if (isConfirmedInPractice) {
                    val fb = feedback!!
                    val isCorrectOpt = opt.id == fb.correct_option_id ||
                        opt.option_letter.equals(fb.correct_option_letter, ignoreCase = true)
                    val isSelectedOpt = opt.id == fb.selected_option_id ||
                        opt.option_letter.equals(fb.selected_option_letter, ignoreCase = true)

                    when {
                        isCorrectOpt -> {
                            rb.setTextColor(Color.parseColor("#34D399"))
                            rb.text = "✅ ${opt.option_letter}) $optText"
                        }
                        isSelectedOpt && !fb.is_correct -> {
                            rb.setTextColor(Color.parseColor("#F87171"))
                            rb.text = "❌ ${opt.option_letter}) $optText"
                        }
                        else -> {
                            rb.setTextColor(Color.parseColor("#94A3B8"))
                        }
                    }
                } else {
                    rb.setTextColor(Color.WHITE)
                }

                if (!opt.option_image_path.isNullOrBlank()) {
                    AthenaImageLoader.renderMediaAssetsIntoContainer(
                        context = this,
                        scope = lifecycleScope,
                        container = imgContainer,
                        rawPaths = listOf(opt.option_image_path),
                        captionPrefix = "Opción ${opt.option_letter}"
                    )
                } else {
                    imgContainer.removeAllViews()
                    imgContainer.visibility = View.GONE
                }
            } else {
                rb.visibility = View.GONE
                imgContainer.removeAllViews()
                imgContainer.visibility = View.GONE
            }
        }
        suppressRadioListener = false

        // 4. Controles específicos de Práctica vs Simulacro
        if (isPracticeMode) {
            btnFlagQuestion.visibility = View.GONE
            if (feedback != null) {
                btnConfirmPracticeAnswer.visibility = View.GONE
                showPracticeFeedbackCard(feedback)
            } else {
                layoutPracticeFeedback.visibility = View.GONE
                btnConfirmPracticeAnswer.visibility = View.VISIBLE
                btnConfirmPracticeAnswer.isEnabled = savedOptionId != null
                btnConfirmPracticeAnswer.text = "Comprobar Respuesta ✓"
            }
        } else {
            btnConfirmPracticeAnswer.visibility = View.GONE
            layoutPracticeFeedback.visibility = View.GONE
            btnFlagQuestion.visibility = View.VISIBLE
            updateFlagButtonVisual(flaggedQuestions.contains(q.id))
        }

        // 5. Botones Anterior / Siguiente
        btnPrev.isEnabled = index > 0
        btnPrev.alpha = if (index > 0) 1.0f else 0.5f
        btnNext.text = if (index == questions.size - 1) "Finalizar" else "Siguiente"

        scrollExamContent.post { scrollExamContent.smoothScrollTo(0, 0) }
    }

    private fun confirmCurrentPracticeAnswer() {
        val q = questions.getOrNull(currentQuestionIndex) ?: return
        val chosenOptionId = selectedOptionIds[q.id]
        val chosenOptionLetter = selectedOptionLetters[q.id]

        if (chosenOptionId.isNullOrBlank()) {
            Toast.makeText(this, "Selecciona primero una opción de respuesta.", Toast.LENGTH_SHORT).show()
            return
        }
        if (practiceFeedbacks.containsKey(q.id)) return
        if (!isSubmittingPracticeAnswer.compareAndSet(false, true)) return

        recordElapsedOnCurrentQuestion()
        val spentSecs = questionSpentSeconds[q.id] ?: 5

        btnConfirmPracticeAnswer.isEnabled = false
        btnConfirmPracticeAnswer.text = "Calificando..."

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(this@ExamActivity)
                val response = qbApi.submitPracticeAnswer(
                    questionId = q.id,
                    request = PracticeAnswerRequest(
                        selected_option_id = chosenOptionId,
                        selected_option_letter = chosenOptionLetter,
                        practice_mode = if (isReviewPracticeMode) "review" else "practice",
                        time_spent_seconds = spentSecs
                    )
                )

                withContext(Dispatchers.Main) {
                    isSubmittingPracticeAnswer.set(false)
                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        val result = response.body()!!.data!!
                        practiceFeedbacks[q.id] = result
                        updateHeaderCounters()
                        displayQuestion(currentQuestionIndex)
                    } else {
                        btnConfirmPracticeAnswer.isEnabled = true
                        btnConfirmPracticeAnswer.text = "Comprobar Respuesta ✓"
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No se pudo calificar tu respuesta."
                        )
                        Toast.makeText(this@ExamActivity, errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isSubmittingPracticeAnswer.set(false)
                    btnConfirmPracticeAnswer.isEnabled = true
                    btnConfirmPracticeAnswer.text = "Comprobar Respuesta ✓"
                    Toast.makeText(this@ExamActivity, netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showPracticeFeedbackCard(feedback: PracticeAnswerResultDto) {
        layoutPracticeFeedback.visibility = View.VISIBLE
        if (feedback.is_correct) {
            tvFeedbackHeader.text = "✅ ¡Respuesta correcta! (Opción ${feedback.correct_option_letter ?: feedback.selected_option_letter ?: ""})"
            tvFeedbackHeader.setTextColor(Color.parseColor("#34D399"))
        } else {
            val rightLetter = feedback.correct_option_letter ?: "-"
            tvFeedbackHeader.text = "❌ Respuesta incorrecta • Clave oficial: Opción $rightLetter"
            tvFeedbackHeader.setTextColor(Color.parseColor("#F87171"))
        }
        tvFeedbackExplanation.text = feedback.explanation?.takeIf { it.isNotBlank() }
            ?: "Sin justificación adicional registrada en el banco para este reactivo."
    }

    private fun persistExamAnswerAsync(questionId: String) {
        if (examAttemptId.isEmpty()) return
        val optId = selectedOptionIds[questionId]
        val optLetter = selectedOptionLetters[questionId]
        val isFlagged = flaggedQuestions.contains(questionId)
        val spent = questionSpentSeconds[questionId] ?: 5

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                ApiClient.getQuestionBankService(this@ExamActivity).saveExamAnswer(
                    attemptId = examAttemptId,
                    request = SaveExamAnswerRequest(
                        question_id = questionId,
                        selected_option_id = optId,
                        selected_option_letter = optLetter,
                        time_spent_seconds = spent,
                        flagged = isFlagged
                    )
                )
            } catch (_: Exception) {
                // Silencioso en autoguardado; se valida en entrega final
            }
        }
    }

    private fun requestFinishConfirmation() {
        if (isPracticeMode) {
            val confirmedCount = practiceFeedbacks.size
            val pendingConfirm = questions.size - confirmedCount
            val msg = if (pendingConfirm > 0) {
                "Has comprobado $confirmedCount de ${questions.size} preguntas ($pendingConfirm sin comprobar). ¿Deseas finalizar la práctica y ver tu resumen?"
            } else {
                "¡Completaste las ${questions.size} preguntas de esta sesión! ¿Deseas ver tu resumen de resultados?"
            }
            AlertDialog.Builder(this)
                .setTitle("Finalizar Práctica")
                .setMessage(msg)
                .setPositiveButton("Ver Resultados") { _, _ -> finishPracticeSession() }
                .setNegativeButton("Seguir practicando", null)
                .show()
        } else {
            val answeredCount = selectedOptionIds.size
            val pendingCount = (questions.size - answeredCount).coerceAtLeast(0)
            val flaggedCount = flaggedQuestions.size
            val msg = buildString {
                append("Respondidas: $answeredCount de ${questions.size}\n")
                append("Sin responder: $pendingCount\n")
                if (flaggedCount > 0) {
                    append("Marcadas para revisión: $flaggedCount\n")
                }
                append("\nUna vez entregado el simulacro, se calificará en el servidor y no podrás cambiar tus respuestas.")
            }
            AlertDialog.Builder(this)
                .setTitle("¿Entregar Simulacro Oficial?")
                .setMessage(msg)
                .setPositiveButton("Entregar y Calificar") { _, _ -> submitAndFinishExam() }
                .setNegativeButton("Revisar antes", null)
                .show()
        }
    }

    private fun finishPracticeSession() {
        practiceClockHandler.removeCallbacks(practiceClockRunnable)
        val total = questions.size
        var correct = 0
        var incorrect = 0
        var omitted = 0

        val details = questions.mapIndexed { idx, q ->
            val fb = practiceFeedbacks[q.id]
            val userLetter = fb?.selected_option_letter ?: selectedOptionLetters[q.id]
            val userId = fb?.selected_option_id ?: selectedOptionIds[q.id]
            val isOmitted = fb == null
            val isCorrect = fb?.is_correct == true

            when {
                isOmitted -> omitted++
                isCorrect -> correct++
                else -> incorrect++
            }

            val mappedOptions = q.options.map { opt ->
                opt.copy(
                    is_correct = fb != null && (
                        opt.id == fb.correct_option_id ||
                            opt.option_letter.equals(fb.correct_option_letter, ignoreCase = true)
                        )
                )
            }

            QuestionDetailDto(
                order = idx + 1,
                question_id = q.id,
                statement = q.statement,
                subject_name = q.subject?.name ?: practiceAreaName,
                topic_name = q.topic?.name,
                stimulus = q.stimulus,
                confirmed_media_assets = q.confirmed_media_assets,
                options = mappedOptions,
                user_selected_option = if (isOmitted) null else userLetter,
                user_selected_id = if (isOmitted) null else userId,
                correct_option_letter = fb?.correct_option_letter,
                correct_option_id = fb?.correct_option_id,
                is_correct = isCorrect,
                is_omitted = isOmitted,
                flagged = false,
                time_spent_seconds = questionSpentSeconds[q.id] ?: 0,
                explanation = fb?.explanation ?: "Pregunta no comprobada durante la práctica."
            )
        }

        val percent = if (total > 0) ((correct * 100.0) / total).toInt() else 0
        PracticeSessionCache.lastSession = PracticeSessionCache.PracticeSessionSummary(
            title = tvExamTitle.text.toString(),
            areaName = practiceAreaName,
            isReviewMode = isReviewPracticeMode,
            totalQuestions = total,
            answeredCount = correct + incorrect,
            correctCount = correct,
            incorrectCount = incorrect,
            omittedCount = omitted,
            totalTimeSeconds = practiceElapsedSeconds,
            subjectPerformance = listOf(
                SubjectPerformanceDto(
                    subject_name = practiceAreaName,
                    name = practiceAreaName,
                    correct = correct,
                    total = total,
                    percent = percent
                )
            ),
            questionsDetail = details
        )

        val resultIntent = Intent(this, ExamResultActivity::class.java).apply {
            putExtra("IS_PRACTICE", true)
            putExtra("EXAM_TITLE", tvExamTitle.text.toString())
        }
        startActivity(resultIntent)
        finish()
    }

    private fun submitAndFinishExam() {
        if (examAttemptId.isEmpty()) return
        if (!isFinishingExam.compareAndSet(false, true)) return

        examCountDownTimer?.cancel()
        btnNext.isEnabled = false
        btnPrev.isEnabled = false
        btnNext.text = "Calificando..."

        // Asegurar que la respuesta actual se guarde antes de cerrar el intento
        val currentQ = questions.getOrNull(currentQuestionIndex)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(this@ExamActivity)
                if (currentQ != null && (selectedOptionIds.containsKey(currentQ.id) || flaggedQuestions.contains(currentQ.id))) {
                    try {
                        qbApi.saveExamAnswer(
                            attemptId = examAttemptId,
                            request = SaveExamAnswerRequest(
                                question_id = currentQ.id,
                                selected_option_id = selectedOptionIds[currentQ.id],
                                selected_option_letter = selectedOptionLetters[currentQ.id],
                                time_spent_seconds = questionSpentSeconds[currentQ.id] ?: 5,
                                flagged = flaggedQuestions.contains(currentQ.id)
                            )
                        )
                    } catch (_: Exception) {
                    }
                }

                val finishResponse = qbApi.finishExam(examAttemptId)
                withContext(Dispatchers.Main) {
                    if (finishResponse.isSuccessful && finishResponse.body()?.isOk == true) {
                        navigateToExamResults(examAttemptId, tvExamTitle.text.toString())
                    } else {
                        isFinishingExam.set(false)
                        btnNext.isEnabled = true
                        btnPrev.isEnabled = currentQuestionIndex > 0
                        btnNext.text = "Finalizar"
                        val errMsg = ApiErrorParser.parseHttpError(
                            finishResponse,
                            "No fue posible finalizar el simulacro. Intenta nuevamente."
                        )
                        Toast.makeText(this@ExamActivity, errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isFinishingExam.set(false)
                    btnNext.isEnabled = true
                    btnPrev.isEnabled = currentQuestionIndex > 0
                    btnNext.text = "Finalizar"
                    Toast.makeText(this@ExamActivity, netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun navigateToExamResults(attemptUuid: String, title: String) {
        val intent = Intent(this, ExamResultActivity::class.java).apply {
            putExtra("IS_PRACTICE", false)
            putExtra("EXAM_ATTEMPT_ID", attemptUuid)
            putExtra("EXAM_TITLE", title)
        }
        startActivity(intent)
        finish()
    }

    private fun showQuestionNavigatorDialog() {
        val items = questions.mapIndexed { idx, q ->
            val isAnswered = if (isPracticeMode) {
                practiceFeedbacks.containsKey(q.id)
            } else {
                selectedOptionIds.containsKey(q.id)
            }
            val letter = selectedOptionLetters[q.id]
            val flagMark = if (flaggedQuestions.contains(q.id)) " 🚩" else ""
            val stateIcon = when {
                isPracticeMode && practiceFeedbacks[q.id]?.is_correct == true -> "✅"
                isPracticeMode && practiceFeedbacks[q.id]?.is_correct == false -> "❌"
                isAnswered -> "🔵 (${letter ?: "✓"})"
                else -> "⚪ Pendiente"
            }
            "Pregunta ${idx + 1}: $stateIcon$flagMark"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Mapa de Preguntas")
            .setItems(items) { _, which ->
                recordElapsedOnCurrentQuestion()
                currentQuestionIndex = which
                displayQuestion(currentQuestionIndex)
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun updateHeaderCounters() {
        val total = questions.size
        if (total == 0) return
        if (isPracticeMode) {
            val checkedCount = practiceFeedbacks.size
            val rightCount = practiceFeedbacks.values.count { it.is_correct }
            val modeTag = if (isReviewPracticeMode) "Modo Repaso • " else ""
            tvExamStatusCounters.text =
                "${modeTag}Comprobadas: $checkedCount/$total • Correctas: $rightCount"
        } else {
            val answered = selectedOptionIds.size
            val pending = (total - answered).coerceAtLeast(0)
            val flagged = flaggedQuestions.size
            tvExamStatusCounters.text = if (flagged > 0) {
                "Respondidas: $answered/$total • Pendientes: $pending • 🚩 $flagged"
            } else {
                "Respondidas: $answered/$total • Pendientes: $pending"
            }
        }
    }

    private fun updateFlagButtonVisual(flagged: Boolean) {
        if (flagged) {
            btnFlagQuestion.text = "🚩 Marcada"
            btnFlagQuestion.setTextColor(Color.parseColor("#F6AD55"))
        } else {
            btnFlagQuestion.text = "🏳️ Marcar revisión"
            btnFlagQuestion.setTextColor(Color.parseColor("#94A3B8"))
        }
    }

    private fun recordElapsedOnCurrentQuestion() {
        val q = questions.getOrNull(currentQuestionIndex) ?: return
        val now = System.currentTimeMillis()
        val deltaSec = ((now - questionDisplayTimestampMs) / 1000L).toInt().coerceIn(0, 600)
        questionDisplayTimestampMs = now
        questionSpentSeconds[q.id] = (questionSpentSeconds[q.id] ?: 0) + deltaSec
    }

    private fun startPracticeClock() {
        practiceClockHandler.removeCallbacks(practiceClockRunnable)
        practiceElapsedSeconds = 0
        tvTimer.text = "00:00"
        practiceClockHandler.postDelayed(practiceClockRunnable, 1000L)
    }

    private fun startExamCountdown(durationMillis: Long) {
        examCountDownTimer?.cancel()
        val safeMillis = durationMillis.coerceAtLeast(1000L)
        examCountDownTimer = object : CountDownTimer(safeMillis, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSec = millisUntilFinished / 1000L
                val hours = totalSec / 3600L
                val minutes = (totalSec % 3600L) / 60L
                val seconds = totalSec % 60L
                tvTimer.text = String.format(
                    Locale.getDefault(),
                    "%02d:%02d:%02d",
                    hours,
                    minutes,
                    seconds
                )
                if (totalSec <= 120L) {
                    tvTimer.setTextColor(Color.parseColor("#F87171"))
                }
            }

            override fun onFinish() {
                tvTimer.text = "00:00:00"
                Toast.makeText(
                    this@ExamActivity,
                    "El tiempo reglamentario ha concluido. Entregando simulacro...",
                    Toast.LENGTH_LONG
                ).show()
                submitAndFinishExam()
            }
        }.start()
    }

    private fun bindOptionalText(view: TextView, value: String?) {
        if (!value.isNullOrBlank()) {
            view.text = value.trim()
            view.visibility = View.VISIBLE
        } else {
            view.visibility = View.GONE
        }
    }

    private fun showLoadingState(message: String) {
        layoutExamState.visibility = View.VISIBLE
        pbExamState.visibility = View.VISIBLE
        btnRetryLoadExam.visibility = View.GONE
        tvExamStateMessage.text = message
        scrollExamContent.visibility = View.GONE
        layoutBottomControls.visibility = View.GONE
    }

    private fun showErrorState(message: String) {
        layoutExamState.visibility = View.VISIBLE
        pbExamState.visibility = View.GONE
        btnRetryLoadExam.visibility = View.VISIBLE
        tvExamStateMessage.text = message
        scrollExamContent.visibility = View.GONE
        layoutBottomControls.visibility = View.GONE
    }

    private fun showContentState() {
        layoutExamState.visibility = View.GONE
        scrollExamContent.visibility = View.VISIBLE
        layoutBottomControls.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        examCountDownTimer?.cancel()
        practiceClockHandler.removeCallbacks(practiceClockRunnable)
    }
}
