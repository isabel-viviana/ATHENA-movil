package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExamResultActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exam_result)

        val isPractice = intent.getBooleanExtra("IS_PRACTICE", false)
        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: ""
        val examAttemptId = intent.getIntExtra("EXAM_ATTEMPT_ID", -1)

        val tvHeaderTitle = findViewById<TextView>(R.id.tvHeaderTitle)
        val tvHeaderSubtitle = findViewById<TextView>(R.id.tvHeaderSubtitle)
        val tvScorePercentage = findViewById<TextView>(R.id.tvScorePercentage)
        val pbScorePercentage = findViewById<ProgressBar>(R.id.pbScorePercentage)
        val tvCorrectCount = findViewById<TextView>(R.id.tvCorrectCount)
        val tvIncorrectCount = findViewById<TextView>(R.id.tvIncorrectCount)
        val tvOmittedCount = findViewById<TextView>(R.id.tvOmittedCount)
        val tvAccuracyPercentage = findViewById<TextView>(R.id.tvAccuracyPercentage)

        if (isPractice) {
            tvHeaderTitle?.text = "¡Práctica completada!"
            tvHeaderSubtitle?.text = "Resultados de $examTitle"
        }

        if (examAttemptId != -1) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(this@ExamResultActivity)
                    val response = api.getExamResults(examAttemptId)

                    withContext(Dispatchers.Main) {
                        if (response.isSuccessful && response.body()?.data != null) {
                            val data = response.body()!!.data!!
                            val score = data.score_percentage?.toInt() ?: 0
                            tvScorePercentage?.text = "$score%"
                            pbScorePercentage?.progress = score

                            val correct = data.correct_answers ?: 0
                            val incorrect = data.incorrect_answers ?: 0
                            val omitted = data.omitted_answers ?: 0
                            val total = data.total_questions ?: (correct + incorrect + omitted)

                            tvCorrectCount?.text = correct.toString()
                            tvIncorrectCount?.text = incorrect.toString()
                            tvOmittedCount?.text = omitted.toString()

                            val acc = if (total > 0) ((correct.toDouble() / total) * 100).toInt() else 0
                            tvAccuracyPercentage?.text = "$acc%"
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }

        val btnReviewAnswers = findViewById<Button>(R.id.btnReviewAnswers)
        val btnAiTutor = findViewById<Button>(R.id.btnAiTutor)
        val btnDashboard = findViewById<Button>(R.id.btnDashboard)

        btnReviewAnswers.setOnClickListener {
            Toast.makeText(this, "Revisión detallada de reactivos oficial", Toast.LENGTH_SHORT).show()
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
}
