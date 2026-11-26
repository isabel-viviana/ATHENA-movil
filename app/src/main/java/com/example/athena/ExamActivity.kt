package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.FinishExamRequest
import com.example.athena.data.models.QuestionDto
import com.example.athena.data.models.SubmitAnswerRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ExamActivity : AppCompatActivity() {

    private data class QuestionModel(
        val id: Int,
        val text: String,
        val options: List<OptionModel>
    )

    private data class OptionModel(
        val id: Int,
        val text: String
    )

    private val localQuestions = listOf(
        QuestionModel(
            1,
            "1. Si un automóvil viaja a una velocidad constante de 60 km/h, ¿qué distancia recorre en 2 horas y media?",
            listOf(OptionModel(1, "A) 120 km"), OptionModel(2, "B) 150 km"), OptionModel(3, "C) 180 km"), OptionModel(4, "D) 200 km"))
        ),
        QuestionModel(
            2,
            "2. ¿Cuál es el órgano principal responsable del intercambio gaseoso (hematosis) en el sistema respiratorio humano?",
            listOf(OptionModel(5, "A) Tráquea"), OptionModel(6, "B) Bronquios"), OptionModel(7, "C) Alvéolos pulmonares"), OptionModel(8, "D) Diafragma"))
        ),
        QuestionModel(
            3,
            "3. En un texto argumentativo, ¿cuál es la función principal de la tesis?",
            listOf(
                OptionModel(9, "A) Presentar un resumen de la obra."),
                OptionModel(10, "B) Exponer la postura o idea principal que se defiende."),
                OptionModel(11, "C) Narrar los acontecimientos secundarios."),
                OptionModel(12, "D) Incluir las referencias bibliográficas.")
            )
        ),
        QuestionModel(
            4,
            "4. ¿Cuál de los siguientes eventos históricos marcó el inicio de la Edad Contemporánea?",
            listOf(OptionModel(13, "A) La caída del Imperio Romano de Oriente"), OptionModel(14, "B) La Revolución Francesa"), OptionModel(15, "C) El descubrimiento de América"), OptionModel(16, "D) La invención de la imprenta"))
        ),
        QuestionModel(
            5,
            "5. Choose the correct option to complete the sentence: 'If I ___ more time, I would study another language.'",
            listOf(OptionModel(17, "A) have"), OptionModel(18, "B) had"), OptionModel(19, "C) will have"), OptionModel(20, "D) would have"))
        )
    )

    private var questions: List<QuestionModel> = localQuestions
    private var examAttemptId: Int = -1
    private var startTimeMillis: Long = System.currentTimeMillis()

    private var currentQuestionIndex = 0
    private val selectedAnswers = HashMap<Int, Int>() // questionIndex -> optionIndex

    private lateinit var tvExamTitle: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvQuestionCounter: TextView
    private lateinit var progressBarExam: ProgressBar
    private lateinit var tvQuestionText: TextView
    private lateinit var radioGroupOptions: RadioGroup
    private lateinit var rbOptionA: RadioButton
    private lateinit var rbOptionB: RadioButton
    private lateinit var rbOptionC: RadioButton
    private lateinit var rbOptionD: RadioButton
    private lateinit var btnPrev: Button
    private lateinit var btnNext: Button

    private var countDownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam)

        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: "Simulacro Oficial Saber 11"
        examAttemptId = intent.getIntExtra("EXAM_ATTEMPT_ID", -1)
        startTimeMillis = System.currentTimeMillis()

        tvExamTitle = findViewById(R.id.tvExamTitle)
        tvTimer = findViewById(R.id.tvTimer)
        tvQuestionCounter = findViewById(R.id.tvQuestionCounter)
        progressBarExam = findViewById(R.id.progressBarExam)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        radioGroupOptions = findViewById(R.id.radioGroupOptions)
        rbOptionA = findViewById(R.id.rbOptionA)
        rbOptionB = findViewById(R.id.rbOptionB)
        rbOptionC = findViewById(R.id.rbOptionC)
        rbOptionD = findViewById(R.id.rbOptionD)
        btnPrev = findViewById(R.id.btnPrev)
        btnNext = findViewById(R.id.btnNext)

        tvExamTitle.text = examTitle

        startTimer(4 * 3600 * 1000L + 30 * 60 * 1000L) // 4 hours 30 minutes

        if (examAttemptId != -1) {
            loadExamQuestionsFromBackend(examAttemptId)
        } else {
            displayQuestion(currentQuestionIndex)
        }

        btnPrev.setOnClickListener {
            saveCurrentAnswer()
            if (currentQuestionIndex > 0) {
                currentQuestionIndex--
                displayQuestion(currentQuestionIndex)
            }
        }

        btnNext.setOnClickListener {
            saveCurrentAnswer()
            if (currentQuestionIndex < questions.size - 1) {
                currentQuestionIndex++
                displayQuestion(currentQuestionIndex)
            } else {
                finishExam()
            }
        }
    }

    private fun loadExamQuestionsFromBackend(attemptId: Int) {
        tvQuestionText.text = "Cargando reactivos oficiales de ATHENA..."
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val api = ApiClient.getApiService(this@ExamActivity)
                val response = api.getExamQuestions(attemptId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body()?.data?.questions != null) {
                        val backendQuestions = response.body()!!.data!!.questions!!
                        if (backendQuestions.isNotEmpty()) {
                            questions = backendQuestions.mapIndexed { idx, q ->
                                val stimulusText = q.stimulus?.content_text?.let { "\n\n[Contexto]:\n$it\n\n" } ?: ""
                                val statementText = "${idx + 1}. [${q.subject?.name ?: "ICFES"}] ${q.statement}$stimulusText"
                                val optionsList = q.options?.map { opt ->
                                    OptionModel(opt.id, "${opt.option_letter}) ${opt.option_text}")
                                } ?: emptyList()
                                QuestionModel(q.id, statementText, optionsList)
                            }
                        }
                    }
                    displayQuestion(currentQuestionIndex)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@ExamActivity,
                        "Cargando banco local: ${e.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                    displayQuestion(currentQuestionIndex)
                }
            }
        }
    }

    private fun startTimer(durationMillis: Long) {
        countDownTimer = object : CountDownTimer(durationMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = (millisUntilFinished / 1000) % 60
                val minutes = (millisUntilFinished / (1000 * 60)) % 60
                val hours = (millisUntilFinished / (1000 * 60 * 60)) % 24
                tvTimer.text = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
            }

            override fun onFinish() {
                tvTimer.text = "00:00:00"
                Toast.makeText(this@ExamActivity, "El tiempo del simulacro ha finalizado", Toast.LENGTH_LONG).show()
                finishExam()
            }
        }.start()
    }

    private fun displayQuestion(index: Int) {
        if (index !in questions.indices) return
        val q = questions[index]
        tvQuestionText.text = q.text
        tvQuestionCounter.text = "Pregunta ${index + 1} de ${questions.size}"
        progressBarExam.max = questions.size
        progressBarExam.progress = index + 1

        val radioButtons = listOf(rbOptionA, rbOptionB, rbOptionC, rbOptionD)
        radioGroupOptions.clearCheck()

        for (i in radioButtons.indices) {
            if (i < q.options.size) {
                radioButtons[i].text = q.options[i].text
                radioButtons[i].visibility = View.VISIBLE
            } else {
                radioButtons[i].visibility = View.GONE
            }
        }

        if (selectedAnswers.containsKey(index)) {
            val savedOption = selectedAnswers[index]!!
            if (savedOption in radioButtons.indices) {
                radioButtons[savedOption].isChecked = true
            }
        }

        btnPrev.isEnabled = index > 0
        if (index == questions.size - 1) {
            btnNext.text = "Finalizar"
        } else {
            btnNext.text = "Siguiente"
        }
    }

    private fun saveCurrentAnswer() {
        if (currentQuestionIndex !in questions.indices) return
        val currentQ = questions[currentQuestionIndex]
        val radioButtons = listOf(rbOptionA, rbOptionB, rbOptionC, rbOptionD)
        for (i in radioButtons.indices) {
            if (radioButtons[i].isChecked) {
                selectedAnswers[currentQuestionIndex] = i
                val selectedOption = currentQ.options.getOrNull(i)
                if (examAttemptId != -1 && selectedOption != null) {
                    val qId = currentQ.id
                    val optId = selectedOption.id
                    lifecycleScope.launch(Dispatchers.IO) {
                        try {
                            ApiClient.getApiService(this@ExamActivity).submitAnswer(
                                examAttemptId,
                                SubmitAnswerRequest(
                                    question_id = qId,
                                    selected_option_id = optId,
                                    time_spent_seconds = 10
                                )
                            )
                        } catch (_: Exception) {
                        }
                    }
                }
                break
            }
        }
    }

    private fun finishExam() {
        countDownTimer?.cancel()
        val isPractice = intent.getBooleanExtra("IS_PRACTICE", false)
        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: "Simulacro Oficial Saber 11"
        val elapsedSeconds = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()

        btnNext.isEnabled = false
        btnNext.text = getString(R.string.loading_message)

        if (examAttemptId != -1) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    ApiClient.getApiService(this@ExamActivity).finishExam(
                        examAttemptId,
                        FinishExamRequest(duration_seconds = elapsedSeconds)
                    )
                } catch (_: Exception) {
                }

                withContext(Dispatchers.Main) {
                    val intent = Intent(this@ExamActivity, ExamResultActivity::class.java).apply {
                        putExtra("IS_PRACTICE", isPractice)
                        putExtra("EXAM_TITLE", examTitle)
                        putExtra("EXAM_ATTEMPT_ID", examAttemptId)
                    }
                    startActivity(intent)
                    finish()
                }
            }
        } else {
            val intent = Intent(this, ExamResultActivity::class.java).apply {
                putExtra("IS_PRACTICE", isPractice)
                putExtra("EXAM_TITLE", examTitle)
            }
            startActivity(intent)
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}
