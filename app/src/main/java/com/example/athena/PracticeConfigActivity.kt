package com.example.athena

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PracticeConfigActivity : AppCompatActivity() {

    private var selectedDifficultyKey = "all"
    private var totalPublishedCount = 0
    private var pendingCount = 0
    private var completedCount = 0
    private var reviewModeAvailable = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_practice_config)

        val subjectId = intent.getIntExtra("SUBJECT_ID", 1)
        val areaName = intent.getStringExtra("AREA_NAME") ?: resolveSubjectName(subjectId)

        val tvAreaSubtitle = findViewById<TextView>(R.id.tvAreaSubtitle)
        val tvBankAvailabilityTitle = findViewById<TextView>(R.id.tvBankAvailabilityTitle)
        val tvBankAvailabilityDetail = findViewById<TextView>(R.id.tvBankAvailabilityDetail)
        val rgQuestionsCount = findViewById<RadioGroup>(R.id.rgQuestionsCount)
        val rbCount10 = findViewById<RadioButton>(R.id.rbCount10)
        val rbCount15 = findViewById<RadioButton>(R.id.rbCount15)
        val rbCount25 = findViewById<RadioButton>(R.id.rbCount25)
        val rbCountAll = findViewById<RadioButton>(R.id.rbCountAll)
        val tvDifficultySelector = findViewById<TextView>(R.id.tvDifficultySelector)
        val tvEstimatedTime = findViewById<TextView>(R.id.tvEstimatedTime)
        val tvPracticeModeHint = findViewById<TextView>(R.id.tvPracticeModeHint)
        val btnCancel = findViewById<Button>(R.id.btnCancel)
        val btnStartPractice = findViewById<Button>(R.id.btnStartPractice)

        tvAreaSubtitle.text = "Área oficial ICFES #$subjectId: $areaName"
        btnStartPractice.isEnabled = false
        btnStartPractice.text = getString(R.string.loading_message)

        val updateEstimatedTime = {
            val count = when {
                rbCount10.isChecked -> 10
                rbCount15.isChecked -> 15
                rbCount25.isChecked -> 25
                else -> (if (pendingCount > 0) pendingCount else totalPublishedCount).coerceAtLeast(10)
            }
            tvEstimatedTime.text = "~${count * 2} minutos"
        }

        rgQuestionsCount.setOnCheckedChangeListener { _, _ -> updateEstimatedTime() }

        val difficultyLabels = arrayOf(
            "Todas las dificultades (Recomendado)",
            "Básica (Easy)",
            "Media (Medium)",
            "Alta (Hard)"
        )
        val difficultyKeys = arrayOf("all", "easy", "medium", "hard")

        tvDifficultySelector.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Seleccionar prioridad de dificultad")
                .setItems(difficultyLabels) { _, which ->
                    selectedDifficultyKey = difficultyKeys[which]
                    tvDifficultySelector.text = "${difficultyLabels[which]} ▼"
                }
                .show()
        }

        btnCancel.setOnClickListener { finish() }

        // Consultar disponibilidad real y preguntas ya respondidas en Question Bank
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(this@PracticeConfigActivity)
                val response = qbApi.getQuestions(subjectId = subjectId, perPage = 100, page = 1)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body()?.isOk == true) {
                        val questions = response.body()?.data.orEmpty()
                        totalPublishedCount = questions.size
                        completedCount = questions.count { it.student_progress?.answered == true }
                        pendingCount = totalPublishedCount - completedCount

                        when {
                            totalPublishedCount == 0 -> {
                                tvBankAvailabilityTitle.text = "Sin preguntas publicadas en $areaName"
                                tvBankAvailabilityTitle.setTextColor(Color.parseColor("#F87171"))
                                tvBankAvailabilityDetail.text =
                                    "Esta competencia aún no cuenta con reactivos publicados en Question Bank."
                                btnStartPractice.isEnabled = false
                                btnStartPractice.text = "No disponible"
                            }
                            pendingCount == 0 -> {
                                reviewModeAvailable = true
                                tvBankAvailabilityTitle.text =
                                    "✅ ¡Completaste los $totalPublishedCount reactivos de $areaName!"
                                tvBankAvailabilityTitle.setTextColor(Color.parseColor("#34D399"))
                                tvBankAvailabilityDetail.text =
                                    "Ya respondiste todas las preguntas disponibles. Puedes iniciar una sesión claramente identificada en Modo Repaso."
                                tvPracticeModeHint.text =
                                    "Modo Repaso activo: volverás a practicar sobre preguntas ya completadas sin perder tu progreso histórico."
                                rbCountAll.text = "Repasar todas ($totalPublishedCount reactivos)"
                                btnStartPractice.isEnabled = true
                                btnStartPractice.text = "Iniciar Modo Repaso ►"
                                updateEstimatedTime()
                            }
                            else -> {
                                reviewModeAvailable = false
                                tvBankAvailabilityTitle.text =
                                    "Disponibles: $pendingCount pendientes de $totalPublishedCount publicadas"
                                tvBankAvailabilityTitle.setTextColor(Color.parseColor("#60A5FA"))
                                tvBankAvailabilityDetail.text =
                                    "Ya completaste $completedCount pregunta(s). Solo se presentarán preguntas nuevas no respondidas."
                                rbCountAll.text = "Todas las pendientes ($pendingCount reactivos)"
                                btnStartPractice.isEnabled = true
                                btnStartPractice.text = "Comenzar práctica ►"
                                updateEstimatedTime()
                            }
                        }
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No se pudo consultar el banco de preguntas."
                        )
                        tvBankAvailabilityTitle.text = "Error al consultar disponibilidad"
                        tvBankAvailabilityTitle.setTextColor(Color.parseColor("#F87171"))
                        tvBankAvailabilityDetail.text = errMsg
                        btnStartPractice.isEnabled = false
                        btnStartPractice.text = "Reintentar más tarde"
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    tvBankAvailabilityTitle.text = "Sin conexión con Question Bank"
                    tvBankAvailabilityTitle.setTextColor(Color.parseColor("#F87171"))
                    tvBankAvailabilityDetail.text = netErr
                    btnStartPractice.isEnabled = false
                    btnStartPractice.text = "Sin conexión"
                }
            }
        }

        btnStartPractice.setOnClickListener {
            if (totalPublishedCount <= 0) {
                Toast.makeText(this, "No hay preguntas disponibles en esta área.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val selectedCount = when {
                rbCount10.isChecked -> 10
                rbCount15.isChecked -> 15
                rbCount25.isChecked -> 25
                else -> if (reviewModeAvailable) totalPublishedCount else pendingCount
            }

            val titlePrefix = if (reviewModeAvailable) "Repaso de" else "Práctica de"
            val examIntent = Intent(this, ExamActivity::class.java).apply {
                putExtra("IS_PRACTICE", true)
                putExtra("IS_REVIEW_MODE", reviewModeAvailable)
                putExtra("SUBJECT_ID", subjectId)
                putExtra("AREA_NAME", areaName)
                putExtra("REQUESTED_COUNT", selectedCount)
                putExtra("DIFFICULTY_FILTER", selectedDifficultyKey)
                putExtra("EXAM_TITLE", "$titlePrefix $areaName")
            }
            startActivity(examIntent)
            finish()
        }
    }

    private fun resolveSubjectName(subjectId: Int): String {
        return when (subjectId) {
            1 -> "Lectura Crítica"
            2 -> "Matemáticas"
            3 -> "Ciencias Naturales"
            4 -> "Sociales y Ciudadanas"
            5 -> "Inglés"
            else -> "Competencia ICFES"
        }
    }
}
