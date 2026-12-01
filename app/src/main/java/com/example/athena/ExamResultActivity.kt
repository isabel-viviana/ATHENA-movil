package com.example.athena

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.SubjectPerformanceDto
import com.example.athena.util.PracticeSessionCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExamResultActivity : AppCompatActivity() {

    private var isPractice = false
    private var examAttemptId: String = ""
    private var hasReviewableDetails = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam_result)

        isPractice = intent.getBooleanExtra("IS_PRACTICE", false)
        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: "Evaluación ICFES"
        examAttemptId = intent.getStringExtra("EXAM_ATTEMPT_ID")?.trim().orEmpty()

        val tvHeaderTitle = findViewById<TextView>(R.id.tvHeaderTitle)
        val tvHeaderSubtitle = findViewById<TextView>(R.id.tvHeaderSubtitle)
        val pbResultLoading = findViewById<ProgressBar>(R.id.pbResultLoading)
        val tvScorePercentage = findViewById<TextView>(R.id.tvScorePercentage)
        val pbScorePercentage = findViewById<ProgressBar>(R.id.pbScorePercentage)
        val tvGlobalPointsInfo = findViewById<TextView>(R.id.tvGlobalPointsInfo)
        val tvCorrectCount = findViewById<TextView>(R.id.tvCorrectCount)
        val tvIncorrectCount = findViewById<TextView>(R.id.tvIncorrectCount)
        val tvOmittedCount = findViewById<TextView>(R.id.tvOmittedCount)
        val tvTimeSpent = findViewById<TextView>(R.id.tvAccuracyPercentage)
        val containerPerformance = findViewById<LinearLayout>(R.id.containerSubjectPerformance)
        val btnReviewAnswers = findViewById<Button>(R.id.btnReviewAnswers)
        val btnAiTutor = findViewById<Button>(R.id.btnAiTutor)
        val btnDashboard = findViewById<Button>(R.id.btnDashboard)

        if (isPractice) {
            pbResultLoading.visibility = View.GONE
            val session = PracticeSessionCache.lastSession
            tvHeaderTitle.text = "¡Práctica Completada!"
            tvHeaderSubtitle.text = session?.title ?: examTitle

            if (session != null) {
                val pct = if (session.totalQuestions > 0) {
                    ((session.correctCount * 100.0) / session.totalQuestions).toInt()
                } else {
                    0
                }
                tvScorePercentage.text = "$pct%"
                pbScorePercentage.progress = pct
                tvGlobalPointsInfo.text =
                    "Aciertos: ${session.correctCount} de ${session.totalQuestions} reactivos"
                tvCorrectCount.text = session.correctCount.toString()
                tvIncorrectCount.text = session.incorrectCount.toString()
                tvOmittedCount.text = session.omittedCount.toString()
                tvTimeSpent.text = formatDuration(session.totalTimeSeconds)
                renderSubjectPerformance(containerPerformance, session.subjectPerformance)
                hasReviewableDetails = session.questionsDetail.isNotEmpty()
            } else {
                tvGlobalPointsInfo.text = "No se encontraron datos de la práctica reciente."
                hasReviewableDetails = false
            }
        } else if (examAttemptId.isNotEmpty()) {
            tvHeaderTitle.text = "¡Simulacro Finalizado!"
            tvHeaderSubtitle.text = "Cargando resultados oficiales..."
            pbResultLoading.visibility = View.VISIBLE
            btnReviewAnswers.isEnabled = false

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val qbApi = ApiClient.getQuestionBankService(this@ExamResultActivity)
                    val response = qbApi.getExamResults(examAttemptId)

                    withContext(Dispatchers.Main) {
                        pbResultLoading.visibility = View.GONE
                        if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data?.attempt != null) {
                            val data = response.body()!!.data!!
                            val attempt = data.attempt!!

                            tvHeaderSubtitle.text = attempt.title ?: examTitle
                            val accPct = attempt.accuracy.toInt().coerceIn(0, 100)
                            tvScorePercentage.text = "${attempt.accuracy}%"
                            pbScorePercentage.progress = accPct
                            tvGlobalPointsInfo.text =
                                "Puntaje obtenido: ${attempt.score} pts • ${attempt.questions_count} reactivos"

                            tvCorrectCount.text = attempt.correct_answers.toString()
                            tvIncorrectCount.text = attempt.incorrect_answers.toString()
                            tvOmittedCount.text = attempt.omitted_answers.toString()
                            tvTimeSpent.text = formatDuration(attempt.total_time_seconds)

                            renderSubjectPerformance(
                                containerPerformance,
                                attempt.subject_performance.orEmpty()
                            )

                            hasReviewableDetails = data.questions_detail.isNotEmpty()
                            btnReviewAnswers.isEnabled = hasReviewableDetails
                        } else {
                            val errMsg = ApiErrorParser.parseHttpError(
                                response,
                                "No fue posible obtener los resultados del simulacro."
                            )
                            tvHeaderSubtitle.text = errMsg
                            Toast.makeText(this@ExamResultActivity, errMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                    withContext(Dispatchers.Main) {
                        pbResultLoading.visibility = View.GONE
                        tvHeaderSubtitle.text = netErr
                        Toast.makeText(this@ExamResultActivity, netErr, Toast.LENGTH_LONG).show()
                    }
                }
            }
        } else {
            pbResultLoading.visibility = View.GONE
            tvHeaderSubtitle.text = "No se proporcionó un identificador válido de evaluación."
            btnReviewAnswers.isEnabled = false
        }

        btnReviewAnswers.setOnClickListener {
            if (!hasReviewableDetails && !isPractice && examAttemptId.isEmpty()) {
                Toast.makeText(this, "No hay preguntas disponibles para revisar.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val reviewIntent = Intent(this, ExamReviewActivity::class.java).apply {
                putExtra("IS_PRACTICE", isPractice)
                putExtra("EXAM_ATTEMPT_ID", examAttemptId)
                putExtra("EXAM_TITLE", tvHeaderSubtitle.text.toString())
            }
            startActivity(reviewIntent)
        }

        btnAiTutor.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra("OPEN_TAB", "tutor")
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finish()
        }

        btnDashboard.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            finish()
        }
    }

    private fun renderSubjectPerformance(
        container: LinearLayout,
        items: List<SubjectPerformanceDto>
    ) {
        container.removeAllViews()
        val density = resources.displayMetrics.density

        if (items.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Sin desglose por área registrado."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
            }
            container.addView(emptyTv)
            return
        }

        items.forEach { area ->
            val block = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
                orientation = LinearLayout.VERTICAL
            }

            val topRow = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.HORIZONTAL
            }

            val nameTv = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                text = area.resolveAreaName()
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
            }

            val scoreTv = TextView(this).apply {
                text = "${area.correct}/${area.total} (${area.percent}%)"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
            }

            topRow.addView(nameTv)
            topRow.addView(scoreTv)

            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (6 * density).toInt()
                ).apply { topMargin = (4 * density).toInt() }
                max = 100
                progress = area.percent.coerceIn(0, 100)
            }

            block.addView(topRow)
            block.addView(bar)
            container.addView(block)
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "0m"
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}
