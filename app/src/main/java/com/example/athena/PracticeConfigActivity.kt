package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.StartExamRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PracticeConfigActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_practice_config)

        val areaName = intent.getStringExtra("AREA_NAME") ?: "Matemáticas"
        val subjectId = intent.getIntExtra("SUBJECT_ID", 1)
        val tvAreaSubtitle = findViewById<TextView>(R.id.tvAreaSubtitle)
        tvAreaSubtitle.text = "Práctica focalizada en $areaName"

        val rbCount10 = findViewById<RadioButton>(R.id.rbCount10)
        val rbCount15 = findViewById<RadioButton>(R.id.rbCount15)
        val rbCount25 = findViewById<RadioButton>(R.id.rbCount25)

        val btnCancel = findViewById<Button>(R.id.btnCancel)
        val btnStartPractice = findViewById<Button>(R.id.btnStartPractice)

        btnCancel.setOnClickListener {
            finish()
        }

        btnStartPractice.setOnClickListener {
            val selectedCount = when {
                rbCount10?.isChecked == true -> 10
                rbCount15?.isChecked == true -> 15
                else -> 25
            }

            btnStartPractice.isEnabled = false
            btnStartPractice.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(this@PracticeConfigActivity)
                    val response = api.configureExam(
                        StartExamRequest(
                            exam_type = "practice",
                            difficulty = "medium",
                            subject_ids = listOf(subjectId),
                            questions_count = selectedCount
                        )
                    )

                    withContext(Dispatchers.Main) {
                        btnStartPractice.isEnabled = true
                        btnStartPractice.text = "Comenzar Práctica"

                        if (response.isSuccessful && response.body()?.data?.attempt != null) {
                            val attemptId = response.body()!!.data!!.attempt!!.id
                            val intent = Intent(this@PracticeConfigActivity, ExamActivity::class.java).apply {
                                putExtra("EXAM_TITLE", "Práctica de $areaName ($selectedCount preguntas)")
                                putExtra("EXAM_ATTEMPT_ID", attemptId)
                                putExtra("IS_PRACTICE", true)
                            }
                            startActivity(intent)
                            finish()
                        } else {
                            val msg = response.body()?.message ?: "No se pudo iniciar la práctica"
                            Toast.makeText(this@PracticeConfigActivity, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnStartPractice.isEnabled = true
                        btnStartPractice.text = "Comenzar Práctica"
                        Toast.makeText(
                            this@PracticeConfigActivity,
                            "Error de conexión: ${e.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
}
