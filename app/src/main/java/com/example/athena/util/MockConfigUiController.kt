package com.example.athena.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import com.example.athena.ExamActivity
import com.example.athena.R
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.ExamAreaConfigDto
import com.example.athena.data.models.ExamQuestionCountOptionDto
import com.example.athena.data.models.StartExamRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer

/**
 * Controlador compartido de UI entre FragmentMockConfig y MockConfigActivity para configurar
 * Primera Sesión (Mañana) y Segunda Sesión (Tarde) según la disponibilidad real de Question Bank.
 */
class MockConfigUiController(
    private val context: Context,
    private val rootView: View,
    private val scope: CoroutineScope,
    private val onCancel: () -> Unit,
    private val onLaunched: () -> Unit
) {

    private data class SessionAreaItem(
        val key: String,
        val sessionLabel: String,
        val displayOrder: Int,
        val name: String,
        val matchKeyword: String
    )

    private val session1Items = listOf(
        SessionAreaItem("s1-mat", "Primera Sesión (Mañana)", 1, "Matemáticas", "matematic"),
        SessionAreaItem("s1-lc", "Primera Sesión (Mañana)", 2, "Lectura Crítica", "lectura"),
        SessionAreaItem("s1-soc", "Primera Sesión (Mañana)", 3, "Sociales y Ciudadanas", "sociales"),
        SessionAreaItem("s1-cn", "Primera Sesión (Mañana)", 4, "Ciencias Naturales", "ciencias")
    )

    private val session2Items = listOf(
        SessionAreaItem("s2-soc", "Segunda Sesión (Tarde)", 1, "Sociales y Ciudadanas", "sociales"),
        SessionAreaItem("s2-mat", "Segunda Sesión (Tarde)", 2, "Matemáticas", "matematic"),
        SessionAreaItem("s2-cn", "Segunda Sesión (Tarde)", 3, "Ciencias Naturales", "ciencias"),
        SessionAreaItem("s2-ing", "Segunda Sesión (Tarde)", 4, "Inglés", "ingles")
    )

    private var backendAreas: List<ExamAreaConfigDto> = emptyList()
    private var countOptions: List<ExamQuestionCountOptionDto> = emptyList()
    private var selectedItemKey: String = ""
    private var selectedSubjectId: Int? = null
    private var selectedSessionLabel: String = "Primera Sesión (Mañana)"
    private var selectedAreaName: String = ""
    private var selectedPublishedMax: Int = 0
    private var selectedQuestionsCount: Int = 49
    private var selectedDurationMinutes: Int = 98

    private val pbLoading: ProgressBar? = rootView.findViewById(R.id.pbMockConfigLoading)
    private val layoutActiveAlert: LinearLayout? = rootView.findViewById(R.id.layoutMockActiveAlert)
    private val tvActiveAlertText: TextView? = rootView.findViewById(R.id.tvMockActiveAlertText)
    private val btnResumeFromConfig: Button? = rootView.findViewById(R.id.btnResumeFromConfig)
    private val containerS1: LinearLayout? = rootView.findViewById(R.id.containerSession1Areas)
    private val containerS2: LinearLayout? = rootView.findViewById(R.id.containerSession2Areas)
    private val rgCounts: RadioGroup? = rootView.findViewById(R.id.rgMockQuestionCounts)
    private val tvDuration: TextView? = rootView.findViewById(R.id.tvDuration)
    private val tvSummary: TextView? = rootView.findViewById(R.id.tvMockSelectionSummary)
    private val btnCancel: Button? = rootView.findViewById(R.id.btnCancel)
    private val btnStartExam: Button? = rootView.findViewById(R.id.btnStartExam)

    fun init() {
        btnCancel?.setOnClickListener { onCancel() }
        btnStartExam?.isEnabled = false
        btnStartExam?.setOnClickListener { startSelectedExam() }
        loadOptionsFromBackend()
    }

    private fun loadOptionsFromBackend() {
        pbLoading?.visibility = View.VISIBLE
        scope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(context)
                val activeDef = async { qbApi.getActiveExam() }
                val configDef = async { qbApi.getExamConfigOptions() }

                val activeRes = activeDef.await()
                val configRes = configDef.await()

                withContext(Dispatchers.Main) {
                    pbLoading?.visibility = View.GONE

                    val activeAttempt = if (activeRes.isSuccessful && activeRes.body()?.isOk == true) {
                        activeRes.body()?.data?.attempt
                    } else {
                        null
                    }

                    if (activeAttempt != null) {
                        layoutActiveAlert?.visibility = View.VISIBLE
                        val mins = activeAttempt.resolveRemainingMinutes()
                        tvActiveAlertText?.text =
                            "⏱️ En curso: ${activeAttempt.title ?: "Simulacro"} (${activeAttempt.questions_count} preg. • $mins min restantes)"
                        btnResumeFromConfig?.setOnClickListener {
                            launchExam(activeAttempt.id, activeAttempt.title ?: "Simulacro ICFES")
                        }
                    } else {
                        layoutActiveAlert?.visibility = View.GONE
                    }

                    if (configRes.isSuccessful && configRes.body()?.isOk == true && configRes.body()?.data != null) {
                        val cfg = configRes.body()!!.data!!
                        backendAreas = cfg.areas
                        countOptions = cfg.question_counts.ifEmpty {
                            listOf(
                                ExamQuestionCountOptionDto(10, "10 preguntas", 20),
                                ExamQuestionCountOptionDto(20, "20 preguntas", 40),
                                ExamQuestionCountOptionDto(25, "25 preguntas", 50),
                                ExamQuestionCountOptionDto(49, "49 preguntas (Cuadernillo Completo)", 98)
                            )
                        }

                        selectDefaultAvailableArea()
                        renderSessionLists()
                        renderCountOptions()
                        updateSummary()
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            configRes,
                            "No fue posible cargar las sesiones de simulacro."
                        )
                        tvSummary?.text = "⚠️ $errMsg"
                        btnStartExam?.isEnabled = false
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    pbLoading?.visibility = View.GONE
                    tvSummary?.text = "⚠️ $netErr"
                    btnStartExam?.isEnabled = false
                }
            }
        }
    }

    private fun selectDefaultAvailableArea() {
        val allItems = session1Items + session2Items
        // Priorizar Lectura Crítica en Primera Sesión si está disponible
        val preferred = session1Items.firstOrNull { item ->
            val area = matchBackendArea(item)
            area != null && area.available && area.published_count > 0
        } ?: allItems.firstOrNull { item ->
            val area = matchBackendArea(item)
            area != null && area.available && area.published_count > 0
        }

        if (preferred != null) {
            val matched = matchBackendArea(preferred)!!
            selectedItemKey = preferred.key
            selectedSubjectId = matched.id
            selectedSessionLabel = preferred.sessionLabel
            selectedAreaName = matched.name
            selectedPublishedMax = matched.published_count
            selectedQuestionsCount = matched.published_count.coerceIn(5, 49)
            selectedDurationMinutes = selectedQuestionsCount * 2
            btnStartExam?.isEnabled = true
        } else {
            selectedSubjectId = null
            btnStartExam?.isEnabled = false
        }
    }

    private fun renderSessionLists() {
        renderSessionContainer(containerS1, session1Items)
        renderSessionContainer(containerS2, session2Items)
    }

    private fun renderSessionContainer(container: LinearLayout?, items: List<SessionAreaItem>) {
        container ?: return
        container.removeAllViews()
        val density = context.resources.displayMetrics.density

        items.forEach { item ->
            val matched = matchBackendArea(item)
            val isEnabled = matched != null && matched.available && matched.published_count > 0
            val isSelected = isEnabled && selectedItemKey == item.key

            val row = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(
                    when {
                        isSelected -> Color.parseColor("#16325C")
                        isEnabled -> Color.parseColor("#121D38")
                        else -> Color.parseColor("#0B1222")
                    }
                )
                val pad = (12 * density).toInt()
                setPadding(pad, pad, pad, pad)
                alpha = if (isEnabled) 1.0f else 0.55f
            }

            val radioIcon = TextView(context).apply {
                text = if (isSelected) "🔘" else "⚪"
                textSize = 14f
                setPadding(0, 0, (10 * density).toInt(), 0)
            }

            val titleText = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = "${item.displayOrder}. ${item.name}"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            }

            val badgeText = TextView(context).apply {
                if (isEnabled) {
                    text = "${matched!!.published_count} reactivos"
                    setTextColor(Color.parseColor("#34D399"))
                } else {
                    text = "No habilitada"
                    setTextColor(Color.parseColor("#94A3B8"))
                }
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            }

            row.addView(radioIcon)
            row.addView(titleText)
            row.addView(badgeText)

            if (isEnabled) {
                val validArea = matched!!
                row.setOnClickListener {
                    selectedItemKey = item.key
                    selectedSubjectId = validArea.id
                    selectedSessionLabel = item.sessionLabel
                    selectedAreaName = validArea.name
                    selectedPublishedMax = validArea.published_count
                    renderSessionLists()
                    renderCountOptions()
                    updateSummary()
                }
            }

            container.addView(row)
        }
    }

    private fun renderCountOptions() {
        val group = rgCounts ?: return
        group.setOnCheckedChangeListener(null)
        group.removeAllViews()

        if (selectedSubjectId == null || selectedPublishedMax <= 0) return

        // Filtrar únicamente conteos válidos aceptados por StudentExamController@start (5,10,20,25,49)
        // que no superen innecesariamente lo disponible
        val validOptions = countOptions.filter { opt ->
            opt.count in listOf(5, 10, 20, 25, 49) &&
                (opt.count <= selectedPublishedMax || opt.count == countOptions.minOf { it.count })
        }.ifEmpty {
            listOf(ExamQuestionCountOptionDto(10, "10 preguntas", 20))
        }

        if (validOptions.none { it.count == selectedQuestionsCount }) {
            val bestDefault = validOptions.last()
            selectedQuestionsCount = bestDefault.count
            selectedDurationMinutes = bestDefault.recommended_minutes
        }

        validOptions.forEach { opt ->
            val rb = RadioButton(context).apply {
                id = View.generateViewId()
                val effectiveCount = opt.count.coerceAtMost(selectedPublishedMax)
                text = "${opt.label} • ${opt.recommended_minutes} min" +
                    if (effectiveCount == selectedPublishedMax) " [Orden íntegro del PDF]" else ""
                setTextColor(Color.WHITE)
                textSize = 13f
                isChecked = (opt.count == selectedQuestionsCount)
                tag = opt
            }
            group.addView(rb)
        }

        tvDuration?.text = "$selectedDurationMinutes minutos"

        group.setOnCheckedChangeListener { rg, checkedId ->
            val rb = rg.findViewById<RadioButton>(checkedId) ?: return@setOnCheckedChangeListener
            val opt = rb.tag as? ExamQuestionCountOptionDto ?: return@setOnCheckedChangeListener
            selectedQuestionsCount = opt.count
            selectedDurationMinutes = opt.recommended_minutes
            tvDuration?.text = "$selectedDurationMinutes minutos"
            updateSummary()
        }
    }

    private fun updateSummary() {
        val subjId = selectedSubjectId
        if (subjId == null) {
            tvSummary?.text = "Actualmente no hay áreas con reactivos publicados en Question Bank."
            btnStartExam?.isEnabled = false
            return
        }
        val realCount = selectedQuestionsCount.coerceAtMost(selectedPublishedMax)
        tvSummary?.text =
            "Sesión: $selectedSessionLabel\nÁrea: $selectedAreaName (ID #$subjId)\nReactivos: $realCount de $selectedPublishedMax publicados • Tiempo límite: $selectedDurationMinutes min"
        btnStartExam?.isEnabled = true
    }

    private fun startSelectedExam() {
        val subjId = selectedSubjectId ?: return
        btnStartExam?.isEnabled = false
        btnStartExam?.text = "Iniciando..."

        scope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(context)
                val response = qbApi.startExam(
                    StartExamRequest(
                        subject_id = subjId,
                        mode = "area",
                        questions_count = selectedQuestionsCount,
                        duration_minutes = selectedDurationMinutes
                    )
                )

                withContext(Dispatchers.Main) {
                    btnStartExam?.isEnabled = true
                    btnStartExam?.text = "Comenzar simulacro ►"

                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data?.attempt != null) {
                        val attempt = response.body()!!.data!!.attempt!!
                        val customTitle = "${attempt.title ?: selectedAreaName} ($selectedSessionLabel)"
                        launchExam(attempt.id, customTitle)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible generar el simulacro."
                        )
                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    btnStartExam?.isEnabled = true
                    btnStartExam?.text = "Comenzar simulacro ►"
                    Toast.makeText(context, netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun launchExam(attemptUuid: String, title: String) {
        val intent = Intent(context, ExamActivity::class.java).apply {
            putExtra("IS_PRACTICE", false)
            putExtra("EXAM_ATTEMPT_ID", attemptUuid)
            putExtra("EXAM_TITLE", title)
        }
        context.startActivity(intent)
        onLaunched()
    }

    private fun matchBackendArea(item: SessionAreaItem): ExamAreaConfigDto? {
        return backendAreas.firstOrNull { area ->
            normalize(area.name).contains(item.matchKeyword) ||
                normalize(area.code ?: "").contains(item.matchKeyword)
        }
    }

    private fun normalize(text: String): String {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .lowercase()
    }
}
