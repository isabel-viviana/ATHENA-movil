package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.StartExamRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentMockConfig : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.activity_mock_config, container, false)

        val rbCompleto = view.findViewById<RadioButton>(R.id.rbCompleto)
        val rbMini = view.findViewById<RadioButton>(R.id.rbMini)
        val tvDuration = view.findViewById<TextView>(R.id.tvDuration)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)
        val btnStartExam = view.findViewById<Button>(R.id.btnStartExam)

        val examTitle = arguments?.getString("EXAM_TITLE") ?: "Simulacro Oficial Saber 11"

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
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentSimulacros())
            }
        }

        btnStartExam?.setOnClickListener {
            val isFull = rbCompleto?.isChecked == true
            val examType = if (isFull) "full" else "quick"

            btnStartExam.isEnabled = false
            btnStartExam.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(requireContext())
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
                            val intent = Intent(requireContext(), ExamActivity::class.java).apply {
                                putExtra("EXAM_TITLE", examTitle)
                                putExtra("EXAM_ATTEMPT_ID", attemptId)
                                putExtra("IS_PRACTICE", false)
                            }
                            startActivity(intent)
                        } else {
                            val msg = response.body()?.message ?: "No se pudo iniciar el simulacro"
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnStartExam.isEnabled = true
                        btnStartExam.text = "Iniciar Examen"
                        Toast.makeText(
                            requireContext(),
                            "Error de conexión: ${e.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        return view
    }
}
