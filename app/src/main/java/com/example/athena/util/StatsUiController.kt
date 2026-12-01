package com.example.athena.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.athena.LineChartView
import com.example.athena.PracticeConfigActivity
import com.example.athena.R
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.StudentProgressDataDto
import com.example.athena.data.models.SubjectProgressDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Controlador compartido entre FragmentEstadisticas y EstadisticasActivity para presentar
 * el progreso real del estudiante desde GET /api/v1/student/progress sin valores inventados.
 */
class StatsUiController(
    private val context: Context,
    private val rootView: View,
    private val scope: CoroutineScope,
    private val onOpenPracticasGeneral: () -> Unit
) {

    private var selectedPeriod = "all"
    private var recommendedSubjectId: Int? = null
    private var recommendedSubjectName: String? = null

    private val btnPeriodFilter: TextView? = rootView.findViewById(R.id.btnPeriodFilter)
    private val tvStatsSubtitle: TextView? = rootView.findViewById(R.id.tvStatsSubtitle)
    private val pbStatsLoading: ProgressBar? = rootView.findViewById(R.id.pbStatsLoading)
    private val tvGlobalAccuracyBig: TextView? = rootView.findViewById(R.id.tvGlobalAccuracyBig)
    private val tvAnsweredSummaryBadge: TextView? = rootView.findViewById(R.id.tvAnsweredSummaryBadge)
    private val tvBestScoreBadge: TextView? = rootView.findViewById(R.id.tvBestScoreBadge)
    private val tvStatsSummaryFoot: TextView? = rootView.findViewById(R.id.tvStatsSummaryFoot)
    private val tvCompletedExamsCount: TextView? = rootView.findViewById(R.id.tvCompletedExamsCount)
    private val tvPracticeSessionsCount: TextView? = rootView.findViewById(R.id.tvPracticeSessionsCount)
    private val tvStrongestAreaName: TextView? = rootView.findViewById(R.id.tvStrongestAreaName)
    private val tvStrongestAreaSub: TextView? = rootView.findViewById(R.id.tvStrongestAreaSub)
    private val lineChart: LineChartView? = rootView.findViewById(R.id.lineChart)
    private val tvChartEmptyState: TextView? = rootView.findViewById(R.id.tvChartEmptyState)
    private val containerBySubject: LinearLayout? = rootView.findViewById(R.id.containerStatsBySubject)
    private val containerTopics: LinearLayout? = rootView.findViewById(R.id.containerTopicsMastery)
    private val tvStatsAdviceText: TextView? = rootView.findViewById(R.id.tvStatsAdviceText)
    private val btnActionPractice: Button? = rootView.findViewById(R.id.btnPracticarIngles)
    private val tvBottomStreak: TextView? = rootView.findViewById(R.id.tvStatsBottomStreak)
    private val tvBottomTime: TextView? = rootView.findViewById(R.id.tvStatsBottomTime)
    private val tvBottomBestAcc: TextView? = rootView.findViewById(R.id.tvStatsBottomBestAcc)

    fun init() {
        val periodLabels = arrayOf("Histórico total", "Últimos 30 días", "Últimos 7 días")
        val periodKeys = arrayOf("all", "30d", "7d")

        btnPeriodFilter?.setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle("Período de análisis")
                .setItems(periodLabels) { _, which ->
                    selectedPeriod = periodKeys[which]
                    btnPeriodFilter.text = "${periodLabels[which]} ▼"
                    loadStats()
                }
                .show()
        }

        btnActionPractice?.setOnClickListener {
            val targetId = recommendedSubjectId
            val targetName = recommendedSubjectName
            if (targetId != null && !targetName.isNullOrBlank()) {
                val intent = Intent(context, PracticeConfigActivity::class.java).apply {
                    putExtra("SUBJECT_ID", targetId)
                    putExtra("AREA_NAME", targetName)
                }
                context.startActivity(intent)
            } else {
                onOpenPracticasGeneral()
            }
        }

        loadStats()
    }

    fun loadStats() {
        pbStatsLoading?.visibility = View.VISIBLE
        scope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(context)
                val response = qbApi.getProgress(selectedPeriod)

                withContext(Dispatchers.Main) {
                    pbStatsLoading?.visibility = View.GONE
                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        bindProgressData(response.body()!!.data!!)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible cargar las estadísticas."
                        )
                        tvStatsSubtitle?.text = "⚠️ $errMsg"
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    pbStatsLoading?.visibility = View.GONE
                    tvStatsSubtitle?.text = "⚠️ $netErr"
                }
            }
        }
    }

    private fun bindProgressData(data: StudentProgressDataDto) {
        val summary = data.summary
        val totalAnswered = summary?.total_answered ?: 0
        val correctCount = summary?.correct_count ?: 0
        val incorrectCount = summary?.incorrect_count ?: 0
        val accuracy = summary?.accuracy ?: 0.0
        val bestAccuracy = summary?.best_accuracy ?: 0.0
        val bestScore = summary?.best_exam_score ?: 0
        val examsCount = summary?.completed_exams_count ?: 0
        val practiceSessions = summary?.practice_sessions_count ?: 0
        val streak = summary?.streak_days ?: 0
        val totalMinutes = ((summary?.total_time_seconds ?: 0) / 60)

        tvGlobalAccuracyBig?.text = "${accuracy}%"
        tvAnsweredSummaryBadge?.text = "$totalAnswered respondidas ($correctCount ✓ / $incorrectCount ✗)"
        tvBestScoreBadge?.text = "Mejor simulacro: $bestScore pts"
        tvStatsSummaryFoot?.text = if (totalAnswered > 0) {
            "Datos verificados en tiempo real sobre tu historial oficial."
        } else {
            "Aún no registras preguntas resueltas en este período."
        }

        tvCompletedExamsCount?.text = "$examsCount simulacro(s)"
        tvPracticeSessionsCount?.text = "$practiceSessions día(s) de práctica"

        val strongest = data.academic_analysis?.strongest_area
        if (strongest != null) {
            tvStrongestAreaName?.text = strongest.name
            tvStrongestAreaSub?.text = "${strongest.accuracy}% de acierto (${strongest.answered} preg.)"
        } else {
            tvStrongestAreaName?.text = "En evaluación"
            tvStrongestAreaSub?.text = "Responde al menos 3 reactivos"
        }

        // Curva real de evolución (prioriza actividad diaria; si no, historial de simulacros)
        val dailyPoints = data.daily_activity.map { it.accuracy.toFloat() }
        val examPoints = data.recent_exams.reversed().map { it.resolveAccuracy().toFloat() }
        val chartPoints = when {
            dailyPoints.size >= 2 -> dailyPoints
            examPoints.size >= 2 -> examPoints
            else -> emptyList()
        }

        if (chartPoints.size >= 2) {
            lineChart?.setData(chartPoints)
            lineChart?.visibility = View.VISIBLE
            tvChartEmptyState?.visibility = View.GONE
        } else {
            lineChart?.setData(emptyList())
            lineChart?.visibility = View.GONE
            tvChartEmptyState?.visibility = View.VISIBLE
        }

        renderBySubject(data.by_subject)
        renderTopics(data)

        // Recomendación pedagógica real
        val advice = data.academic_analysis?.pedagogical_advice
            ?: "Practica en las competencias habilitadas para recibir recomendaciones focalizadas."
        tvStatsAdviceText?.text = advice

        val firstRec = data.academic_analysis?.study_recommendations?.firstOrNull()
        val weakArea = data.academic_analysis?.needs_practice_area
        when {
            firstRec?.subject_id != null && !firstRec.subject_name.isNullOrBlank() -> {
                recommendedSubjectId = firstRec.subject_id
                recommendedSubjectName = firstRec.subject_name
                btnActionPractice?.text = "${firstRec.action_label ?: "Practicar ${firstRec.subject_name}"} ►"
            }
            weakArea != null -> {
                recommendedSubjectId = weakArea.subject_id
                recommendedSubjectName = weakArea.name
                btnActionPractice?.text = "Reforzar ${weakArea.name} ►"
            }
            else -> {
                recommendedSubjectId = null
                recommendedSubjectName = null
                btnActionPractice?.text = "Ir a Prácticas por Área ►"
            }
        }

        tvBottomStreak?.text = "$streak día(s)"
        tvBottomTime?.text = "$totalMinutes min"
        tvBottomBestAcc?.text = "${bestAccuracy}%"
    }

    private fun renderBySubject(subjects: List<SubjectProgressDto>) {
        val container = containerBySubject ?: return
        container.removeAllViews()
        val density = context.resources.displayMetrics.density

        if (subjects.isEmpty()) {
            val tv = TextView(context).apply {
                text = "No hay métricas por área disponibles."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
            }
            container.addView(tv)
            return
        }

        subjects.forEach { subj ->
            val wrapper = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
                orientation = LinearLayout.VERTICAL
            }

            val topRow = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.HORIZONTAL
            }

            val nameTv = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = subj.subject_name
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
            }

            val rightTv = TextView(context).apply {
                text = if (subj.total_answered > 0) {
                    "${subj.correct_count}/${subj.total_answered} (${subj.accuracy}%)"
                } else {
                    "Sin respuestas (0%)"
                }
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
            }

            topRow.addView(nameTv)
            topRow.addView(rightTv)

            val pb = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (6 * density).toInt()
                ).apply { topMargin = (4 * density).toInt() }
                max = 100
                progress = subj.accuracy.toInt().coerceIn(0, 100)
            }

            wrapper.addView(topRow)
            wrapper.addView(pb)
            container.addView(wrapper)
        }
    }

    private fun renderTopics(data: StudentProgressDataDto) {
        val container = containerTopics ?: return
        container.removeAllViews()
        val density = context.resources.displayMetrics.density

        val strong = data.strong_topics.take(3)
        val weak = data.weak_topics.take(3)

        if (strong.isEmpty() && weak.isEmpty()) {
            val emptyTv = TextView(context).apply {
                text = "Responde más reactivos para identificar automáticamente tus temas fuertes y temas por reforzar."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
            }
            container.addView(emptyTv)
            return
        }

        strong.forEach { topic ->
            val tv = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * density).toInt() }
                text = "✅ Dominio: ${topic.resolveName()} (${topic.accuracy}% en ${topic.total_answered} preg.)"
                setTextColor(Color.parseColor("#34D399"))
                textSize = 12f
            }
            container.addView(tv)
        }

        weak.forEach { topic ->
            val tv = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * density).toInt() }
                text = "⚠️ Por reforzar: ${topic.resolveName()} (${topic.accuracy}% acierto • ${topic.incorrect_count} errores)"
                setTextColor(Color.parseColor("#F6AD55"))
                textSize = 12f
            }
            container.addView(tv)
        }
    }
}
