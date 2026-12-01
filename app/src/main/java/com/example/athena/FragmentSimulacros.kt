package com.example.athena

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.ExamAttemptDto
import com.example.athena.data.models.ExamHistoryItemDto
import com.example.athena.data.models.StartExamRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentSimulacros : Fragment() {

    private var activeAttempt: ExamAttemptDto? = null
    private var availableAreaIds: List<Int> = emptyList()
    private var isLoadingData = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_simulacros, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<Button>(R.id.btn_iniciar_simulacro_1)?.setOnClickListener {
            val currentActive = activeAttempt
            if (currentActive != null) {
                promptActiveAttemptBeforeNew(currentActive) {
                    openStructuredMockConfig()
                }
            } else {
                openStructuredMockConfig()
            }
        }

        view.findViewById<Button>(R.id.btn_iniciar_simulacro_2)?.setOnClickListener {
            val currentActive = activeAttempt
            if (currentActive != null) {
                promptActiveAttemptBeforeNew(currentActive) {
                    promptQuickMockDialog()
                }
            } else {
                promptQuickMockDialog()
            }
        }

        loadSimulacrosHub(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { loadSimulacrosHub(it) }
    }

    private fun promptActiveAttemptBeforeNew(active: ExamAttemptDto, onProceedAnyway: () -> Unit) {
        val minsLeft = active.resolveRemainingMinutes()
        AlertDialog.Builder(requireContext())
            .setTitle("Simulacro activo detectado")
            .setMessage(
                "Ya tienes en curso \"${active.title ?: "Simulacro ICFES"}\" ($minsLeft min restantes). Te recomendamos continuarlo para no duplicar intentos."
            )
            .setPositiveButton("Continuar activo") { _, _ ->
                launchExamActivity(active.id, active.title ?: "Simulacro ICFES")
            }
            .setNeutralButton("Configurar otro") { _, _ ->
                onProceedAnyway()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun openStructuredMockConfig() {
        if (activity is MainActivity) {
            (activity as MainActivity).loadFragment(FragmentMockConfig())
        } else {
            startActivity(Intent(requireContext(), MockConfigActivity::class.java))
        }
    }

    private fun promptQuickMockDialog() {
        if (availableAreaIds.isEmpty()) {
            Toast.makeText(
                requireContext(),
                "Verifica primero la conexión con Question Bank o que exista al menos un área publicada.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val options = arrayOf(
            "5 preguntas • 15 minutos (Diagnóstico exprés)",
            "10 preguntas • 20 minutos (Diagnóstico estándar)"
        )
        AlertDialog.Builder(requireContext())
            .setTitle("Iniciar Mini Simulacro Rápido")
            .setItems(options) { _, which ->
                val count = if (which == 0) 5 else 10
                val minutes = if (which == 0) 15 else 20
                startQuickExamOnBackend(count, minutes)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun startQuickExamOnBackend(questionsCount: Int, durationMinutes: Int) {
        val btnQuick = view?.findViewById<Button>(R.id.btn_iniciar_simulacro_2)
        btnQuick?.isEnabled = false
        btnQuick?.text = "Generando simulacro..."

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val response = qbApi.startExam(
                    StartExamRequest(
                        mode = "quick",
                        exam_type = "quick",
                        subject_ids = availableAreaIds,
                        questions_count = questionsCount,
                        duration_minutes = durationMinutes
                    )
                )

                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    btnQuick?.isEnabled = true
                    btnQuick?.text = "Iniciar Mini Simulacro Rápido ►"

                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data?.attempt != null) {
                        val created = response.body()!!.data!!.attempt!!
                        launchExamActivity(created.id, created.title ?: "Mini Simulacro Rápido")
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No se pudo iniciar el Mini Simulacro Rápido."
                        )
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    btnQuick?.isEnabled = true
                    btnQuick?.text = "Iniciar Mini Simulacro Rápido ►"
                    Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun loadSimulacrosHub(rootView: View) {
        if (isLoadingData) return
        isLoadingData = true

        val pbLoading = rootView.findViewById<ProgressBar>(R.id.pbSimulacrosLoading)
        val cardActiveBanner = rootView.findViewById<LinearLayout>(R.id.cardActiveExamBanner)
        val tvActiveTitle = rootView.findViewById<TextView>(R.id.tvActiveExamTitle)
        val tvActiveInfo = rootView.findViewById<TextView>(R.id.tvActiveExamInfo)
        val btnResumeActive = rootView.findViewById<Button>(R.id.btnResumeActiveExam)
        val tvNotice = rootView.findViewById<TextView>(R.id.tvBackendConfigNotice)
        val tvStructuredDesc = rootView.findViewById<TextView>(R.id.tvStructuredSessionDesc)
        val containerHistory = rootView.findViewById<LinearLayout>(R.id.containerExamHistory)

        pbLoading?.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val activeDef = async { qbApi.getActiveExam() }
                val configDef = async { qbApi.getExamConfigOptions() }
                val historyDef = async { qbApi.getExamHistory() }

                val activeRes = activeDef.await()
                val configRes = configDef.await()
                val historyRes = historyDef.await()

                withContext(Dispatchers.Main) {
                    isLoadingData = false
                    if (!isAdded || view == null) return@withContext
                    pbLoading?.visibility = View.GONE

                    // 1. Intento activo para recuperación de sesión
                    val activeObj = if (activeRes.isSuccessful && activeRes.body()?.isOk == true) {
                        activeRes.body()?.data?.attempt
                    } else {
                        null
                    }
                    activeAttempt = activeObj

                    if (activeObj != null) {
                        cardActiveBanner?.visibility = View.VISIBLE
                        tvActiveTitle?.text = activeObj.title ?: "Simulacro en progreso"
                        val minsLeft = activeObj.resolveRemainingMinutes()
                        tvActiveInfo?.text =
                            "${activeObj.questions_count} reactivos • ~$minsLeft min restantes"
                        btnResumeActive?.setOnClickListener {
                            launchExamActivity(activeObj.id, activeObj.title ?: "Simulacro ICFES")
                        }
                    } else {
                        cardActiveBanner?.visibility = View.GONE
                    }

                    // 2. Opciones reales del backend (áreas publicadas y aviso oficial)
                    if (configRes.isSuccessful && configRes.body()?.isOk == true && configRes.body()?.data != null) {
                        val cfg = configRes.body()!!.data!!
                        val enabledAreas = cfg.areas.filter { it.available && it.published_count > 0 }
                        availableAreaIds = enabledAreas.map { it.id }

                        if (!cfg.notice.isNullOrBlank()) {
                            tvNotice?.text = "ℹ️ ${cfg.notice}"
                            tvNotice?.visibility = View.VISIBLE
                        } else {
                            tvNotice?.visibility = View.GONE
                        }

                        if (enabledAreas.isNotEmpty()) {
                            val areasSummary = enabledAreas.joinToString(", ") {
                                "${it.name} (${it.published_count} preg.)"
                            }
                            tvStructuredDesc?.text =
                                "Áreas habilitadas actualmente en el banco oficial: $areasSummary."
                        } else {
                            tvStructuredDesc?.text =
                                "Aún no hay cuadernillos publicados disponibles para iniciar simulacros."
                        }
                    } else {
                        availableAreaIds = emptyList()
                        val errMsg = ApiErrorParser.parseHttpError(
                            configRes,
                            "No fue posible consultar la configuración de simulacros."
                        )
                        tvNotice?.text = "⚠️ $errMsg"
                        tvNotice?.visibility = View.VISIBLE
                    }

                    // 3. Historial real de simulacros finalizados
                    if (historyRes.isSuccessful && historyRes.body()?.isOk == true) {
                        renderExamHistory(containerHistory, historyRes.body()?.data.orEmpty())
                    } else {
                        renderEmptyHistory(
                            containerHistory,
                            "No se pudo consultar el historial de simulacros en este momento."
                        )
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isLoadingData = false
                    if (!isAdded || view == null) return@withContext
                    pbLoading?.visibility = View.GONE
                    tvNotice?.text = "⚠️ $netErr"
                    tvNotice?.visibility = View.VISIBLE
                    renderEmptyHistory(containerHistory, "Conéctate a Question Bank (:8001) para consultar tus simulacros.")
                }
            }
        }
    }

    private fun renderExamHistory(container: LinearLayout?, history: List<ExamHistoryItemDto>) {
        container ?: return
        container.removeAllViews()

        if (history.isEmpty()) {
            renderEmptyHistory(
                container,
                "Aún no has finalizado ningún simulacro. ¡Presenta tu primera sesión oficial para registrar tu progreso!"
            )
            return
        }

        val density = resources.displayMetrics.density
        history.forEach { item ->
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_dark)
                val pad = (14 * density).toInt()
                setPadding(pad, pad, pad, pad)
                isClickable = true
                isFocusable = true
            }

            val left = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                orientation = LinearLayout.VERTICAL
            }

            val titleView = TextView(requireContext()).apply {
                text = item.title ?: "Simulacro ${item.subject_name ?: "ICFES"}"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
            }

            val dateStr = (item.finished_at ?: item.started_at ?: "").take(10)
            val subView = TextView(requireContext()).apply {
                text = "${item.correct_answers}/${item.questions_count} aciertos • Puntaje: ${item.score}" +
                    if (dateStr.isNotEmpty()) " • $dateStr" else ""
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
            }

            left.addView(titleView)
            left.addView(subView)

            val badge = TextView(requireContext()).apply {
                val accInt = item.resolveAccuracy().toInt()
                text = "$accInt% ›"
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(
                    if (accInt >= 70) Color.parseColor("#34D399") else Color.parseColor("#60A5FA")
                )
            }

            card.addView(left)
            card.addView(badge)

            card.setOnClickListener {
                val intent = Intent(requireContext(), ExamResultActivity::class.java).apply {
                    putExtra("IS_PRACTICE", false)
                    putExtra("EXAM_ATTEMPT_ID", item.id)
                    putExtra("EXAM_TITLE", item.title ?: "Simulacro ICFES")
                }
                startActivity(intent)
            }

            container.addView(card)
        }
    }

    private fun renderEmptyHistory(container: LinearLayout?, message: String) {
        container ?: return
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val emptyCard = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setBackgroundResource(R.drawable.bg_card_dark)
            val pad = (16 * density).toInt()
            setPadding(pad, pad, pad, pad)
            text = message
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        container.addView(emptyCard)
    }

    private fun launchExamActivity(attemptId: String, title: String) {
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra("IS_PRACTICE", false)
            putExtra("EXAM_ATTEMPT_ID", attemptId)
            putExtra("EXAM_TITLE", title)
        }
        startActivity(intent)
    }
}
