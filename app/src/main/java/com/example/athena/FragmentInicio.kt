package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.api.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentInicio : Fragment() {

    private var isLoadingDashboard = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_inicio, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val user = SessionManager.getInstance(requireContext()).getUser()
        val firstName = user?.full_name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: "Estudiante"
        view.findViewById<TextView>(R.id.tvWelcomeStudent)?.text = "¡Hola, $firstName! 👋"

        view.findViewById<View>(R.id.btn_ir_simulacro)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentSimulacros())
        }

        view.findViewById<View>(R.id.btn_ir_practicas)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentPracticas())
        }

        view.findViewById<View>(R.id.btn_ir_tutor)?.setOnClickListener {
            (activity as? MainActivity)?.selectFragment(FragmentTutor())
        }

        loadRealDashboard(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { root ->
            val user = SessionManager.getInstance(requireContext()).getUser()
            val firstName = user?.full_name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: "Estudiante"
            root.findViewById<TextView>(R.id.tvWelcomeStudent)?.text = "¡Hola, $firstName! 👋"
            loadRealDashboard(root)
        }
    }

    private fun loadRealDashboard(rootView: View) {
        if (isLoadingDashboard) return
        isLoadingDashboard = true

        val tvSubtitle = rootView.findViewById<TextView>(R.id.tvHomeSubtitle)
        val cardLastExam = rootView.findViewById<LinearLayout>(R.id.cardLastExamHome)
        val tvLastExamLabel = rootView.findViewById<TextView>(R.id.tvLastExamLabel)
        val tvLastExamName = rootView.findViewById<TextView>(R.id.tvLastExamName)
        val tvLastExamScore = rootView.findViewById<TextView>(R.id.tvLastExamScore)
        val tvStreak = rootView.findViewById<TextView>(R.id.tvHomeStreak)
        val tvAccuracy = rootView.findViewById<TextView>(R.id.tvHomeAccuracy)
        val tvAnswered = rootView.findViewById<TextView>(R.id.tvHomeAnswered)
        val tvAdvice = rootView.findViewById<TextView>(R.id.tvHomeAdviceText)

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val progressDef = async { qbApi.getProgress("all") }
                val activeDef = async { qbApi.getActiveExam() }

                val progressRes = progressDef.await()
                val activeRes = activeDef.await()

                withContext(Dispatchers.Main) {
                    isLoadingDashboard = false
                    if (!isAdded || view == null) return@withContext

                    val activeAttempt = if (activeRes.isSuccessful && activeRes.body()?.isOk == true) {
                        activeRes.body()?.data?.attempt
                    } else {
                        null
                    }

                    if (progressRes.isSuccessful && progressRes.body()?.isOk == true && progressRes.body()?.data != null) {
                        val data = progressRes.body()!!.data!!
                        val summary = data.summary

                        val streak = summary?.streak_days ?: 0
                        val accuracy = summary?.accuracy ?: 0.0
                        val totalAnswered = summary?.total_answered ?: 0
                        val completedExams = summary?.completed_exams_count ?: 0

                        tvStreak?.text = if (streak == 1) "1 Día" else "$streak Días"
                        tvAccuracy?.text = "${accuracy}%"
                        tvAnswered?.text = totalAnswered.toString()

                        tvSubtitle?.text = if (totalAnswered > 0) {
                            "Llevas $totalAnswered reactivos resueltos y $completedExams simulacro(s) completado(s)."
                        } else {
                            "Comienza hoy tu entrenamiento oficial para las pruebas ICFES Saber 11."
                        }

                        tvAdvice?.text = data.academic_analysis?.pedagogical_advice
                            ?: "Realiza tus primeras sesiones de práctica para activar recomendaciones personalizadas."

                        // Priorizar mostrar simulacro activo si tiene uno sin terminar; si no, el último finalizado
                        val lastCompleted = data.recent_exams.firstOrNull()
                        if (activeAttempt != null) {
                            tvLastExamLabel?.text = "⏱️ Simulacro en Progreso (Toca para continuar)"
                            tvLastExamName?.text = activeAttempt.title ?: "Simulacro ICFES"
                            val mins = activeAttempt.resolveRemainingMinutes()
                            tvLastExamScore?.text = "${mins}m"
                            cardLastExam?.setOnClickListener {
                                val intent = Intent(requireContext(), ExamActivity::class.java).apply {
                                    putExtra("IS_PRACTICE", false)
                                    putExtra("EXAM_ATTEMPT_ID", activeAttempt.id)
                                    putExtra("EXAM_TITLE", activeAttempt.title ?: "Simulacro ICFES")
                                }
                                startActivity(intent)
                            }
                        } else if (lastCompleted != null) {
                            tvLastExamLabel?.text = "Último Simulacro Finalizado (Toca para revisar)"
                            tvLastExamName?.text = lastCompleted.title ?: lastCompleted.subject_name ?: "Simulacro"
                            tvLastExamScore?.text = "${lastCompleted.resolveAccuracy().toInt()}%"
                            cardLastExam?.setOnClickListener {
                                val intent = Intent(requireContext(), ExamResultActivity::class.java).apply {
                                    putExtra("IS_PRACTICE", false)
                                    putExtra("EXAM_ATTEMPT_ID", lastCompleted.id)
                                    putExtra("EXAM_TITLE", lastCompleted.title ?: "Simulacro ICFES")
                                }
                                startActivity(intent)
                            }
                        } else {
                            tvLastExamLabel?.text = "Último Simulacro"
                            tvLastExamName?.text = "Aún no has presentado simulacros"
                            tvLastExamScore?.text = "--"
                            cardLastExam?.setOnClickListener {
                                (activity as? MainActivity)?.selectFragment(FragmentSimulacros())
                            }
                        }
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            progressRes,
                            "No fue posible sincronizar tu progreso."
                        )
                        tvSubtitle?.text = errMsg
                        tvAdvice?.text = "Verifica que Question Bank (:8001) esté en ejecución."
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isLoadingDashboard = false
                    if (!isAdded || view == null) return@withContext
                    tvSubtitle?.text = "Modo sin conexión al banco de preguntas"
                    tvAdvice?.text = netErr
                }
            }
        }
    }
}
