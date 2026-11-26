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

class MockConfigActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mock_config)

        val rbCompleto = findViewById<RadioButton>(R.id.rbCompleto)
        val rbMini = findViewById<RadioButton>(R.id.rbMini)
        val tvDuration = findViewById<TextView>(R.id.tvDuration)
        val btnCancel = findViewById<Button>(R.id.btnCancel)
        val btnStartExam = findViewById<Button>(R.id.btnStartExam)

        val examTitle = intent.getStringExtra("EXAM_TITLE") ?: "Simulacro Oficial Saber 11"

        rbCompleto?.setOnClickListener {
            rbCompleto.isChecked = true
            rbMini?.isChecked = false
            tvDuration?.text = "4 horas 30 min"
        }

        rbMini?.setOnClickListener {
            rbMini.isChecked = true
            rbCompleto?.isChecked = false
            tvDuration?.text = "1 hora 30 min"
        }

        btnCancel?.setOnClickListener {
            finish()
        }

        btnStartExam?.setOnClickListener {
            val isFull = rbCompleto?.isChecked == true
            val examType = if (isFull) "full" else "quick"

            btnStartExam.isEnabled = false
            btnStartExam.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(this@MockConfigActivity)
                    val response = api.configureExam(
                        StartExamRequest(
                            exam_type = examType,
                            difficulty = "medium"
                        )
                    )

                    withContext(Dispatchers.Main) {
                        btnStartExam.isEnabled = true
                        btnStartExam.text = "Iniciar Examen"

                        if (response.isSuccessful && response.body()?.data?.attempt != null) {
                            val attemptId = response.body()!!.data!!.attempt!!.id
                            val intent = Intent(this@MockConfigActivity, ExamActivity::class.java).apply {
                                putExtra("EXAM_TITLE", examTitle)
                                putExtra("EXAM_ATTEMPT_ID", attemptId)
                                putExtra("IS_PRACTICE", false)
                            }
                            startActivity(intent)
                            finish()
                        } else {
                            val msg = response.body()?.message ?: "No se pudo iniciar el simulacro"
                            Toast.makeText(this@MockConfigActivity, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnStartExam.isEnabled = true
                        btnStartExam.text = "Iniciar Examen"
                        Toast.makeText(
                            this@MockConfigActivity,
                            "Error de conexión: ${e.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
}
