package com.example.athena

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.SubjectDto
import com.example.athena.data.models.SubjectProgressDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Catálogo real de las 5 áreas oficiales ICFES Saber 11 conectado a Question Bank (:8001):
 * 1 = Lectura Crítica
 * 2 = Matemáticas
 * 3 = Ciencias Naturales
 * 4 = Sociales y Ciudadanas
 * 5 = Inglés
 */
class FragmentPracticas : Fragment() {

    private data class AreaCardBinding(
        val subjectId: Int,
        val defaultName: String,
        val btn: Button?,
        val tvBadge: TextView?,
        val tvAnswered: TextView?,
        val tvAccuracy: TextView?,
        val pb: ProgressBar?
    )

    private var isLoadingCatalog = false
    private val publishedBySubject = HashMap<Int, Int>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_practicas, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindAndLoadCatalog(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { bindAndLoadCatalog(it) }
    }

    private fun bindAndLoadCatalog(rootView: View) {
        if (isLoadingCatalog) return

        val cards = listOf(
            AreaCardBinding(
                subjectId = 1,
                defaultName = "Lectura Crítica",
                btn = rootView.findViewById(R.id.btnLectura),
                tvBadge = rootView.findViewById(R.id.tvBadgeLectura),
                tvAnswered = rootView.findViewById(R.id.tvAnsweredLectura),
                tvAccuracy = rootView.findViewById(R.id.tvAccuracyLectura),
                pb = rootView.findViewById(R.id.pbLectura)
            ),
            AreaCardBinding(
                subjectId = 2,
                defaultName = "Matemáticas",
                btn = rootView.findViewById(R.id.btnMatematicas),
                tvBadge = rootView.findViewById(R.id.tvBadgeMatematicas),
                tvAnswered = rootView.findViewById(R.id.tvAnsweredMatematicas),
                tvAccuracy = rootView.findViewById(R.id.tvAccuracyMatematicas),
                pb = rootView.findViewById(R.id.pbMatematicas)
            ),
            AreaCardBinding(
                subjectId = 3,
                defaultName = "Ciencias Naturales",
                btn = rootView.findViewById(R.id.btnCiencias),
                tvBadge = rootView.findViewById(R.id.tvBadgeCiencias),
                tvAnswered = rootView.findViewById(R.id.tvAnsweredCiencias),
                tvAccuracy = rootView.findViewById(R.id.tvAccuracyCiencias),
                pb = rootView.findViewById(R.id.pbCiencias)
            ),
            AreaCardBinding(
                subjectId = 4,
                defaultName = "Sociales y Ciudadanas",
                btn = rootView.findViewById(R.id.btnSociales),
                tvBadge = rootView.findViewById(R.id.tvBadgeSociales),
                tvAnswered = rootView.findViewById(R.id.tvAnsweredSociales),
                tvAccuracy = rootView.findViewById(R.id.tvAccuracySociales),
                pb = rootView.findViewById(R.id.pbSociales)
            ),
            AreaCardBinding(
                subjectId = 5,
                defaultName = "Inglés",
                btn = rootView.findViewById(R.id.btnIngles),
                tvBadge = rootView.findViewById(R.id.tvBadgeIngles),
                tvAnswered = rootView.findViewById(R.id.tvAnsweredIngles),
                tvAccuracy = rootView.findViewById(R.id.tvAccuracyIngles),
                pb = rootView.findViewById(R.id.pbIngles)
            )
        )

        cards.forEach { card ->
            card.btn?.setOnClickListener {
                val count = publishedBySubject[card.subjectId]
                if (count != null && count <= 0) {
                    Toast.makeText(
                        requireContext(),
                        "El área de ${card.defaultName} aún no tiene reactivos publicados en el banco oficial.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                val intent = Intent(requireContext(), PracticeConfigActivity::class.java).apply {
                    putExtra("AREA_NAME", card.defaultName)
                    putExtra("SUBJECT_ID", card.subjectId)
                }
                startActivity(intent)
            }
        }

        val tvGlobalSummary = rootView.findViewById<TextView>(R.id.tvPracticeGlobalSummary)
        val tvGlobalSub = rootView.findViewById<TextView>(R.id.tvPracticeGlobalSub)
        val pbLoading = rootView.findViewById<ProgressBar>(R.id.pbPracticeLoading)

        isLoadingCatalog = true
        pbLoading?.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val subjectsDeferred = async { qbApi.getSubjects() }
                val progressDeferred = async { qbApi.getProgress("all") }

                val subjectsRes = subjectsDeferred.await()
                val progressRes = progressDeferred.await()

                val subjectsMap: Map<Int, SubjectDto> =
                    if (subjectsRes.isSuccessful && subjectsRes.body()?.isOk == true) {
                        subjectsRes.body()?.data.orEmpty().associateBy { it.id }
                    } else {
                        emptyMap()
                    }

                val progressData = if (progressRes.isSuccessful && progressRes.body()?.isOk == true) {
                    progressRes.body()?.data
                } else {
                    null
                }

                val bySubjectMap: Map<Int, SubjectProgressDto> =
                    progressData?.by_subject.orEmpty().associateBy { it.subject_id }

                withContext(Dispatchers.Main) {
                    isLoadingCatalog = false
                    if (!isAdded || view == null) return@withContext
                    pbLoading?.visibility = View.GONE

                    if (subjectsMap.isEmpty() && progressData == null) {
                        val errMsg = ApiErrorParser.parseHttpError(
                            subjectsRes,
                            "No fue posible conectar con Question Bank (:8001)."
                        )
                        tvGlobalSummary?.text = "Banco de preguntas sin conexión"
                        tvGlobalSub?.text = errMsg
                        cards.forEach { c ->
                            c.tvBadge?.text = "Sin conexión"
                            c.tvBadge?.setTextColor(Color.parseColor("#F87171"))
                        }
                        return@withContext
                    }

                    var totalBankPublished = 0
                    cards.forEach { card ->
                        val subj = subjectsMap[card.subjectId]
                        val prog = bySubjectMap[card.subjectId]
                        val pubCount = subj?.resolvePublishedCount() ?: prog?.published_in_bank ?: 0
                        publishedBySubject[card.subjectId] = pubCount
                        totalBankPublished += pubCount

                        if (pubCount > 0) {
                            card.tvBadge?.text = "$pubCount reactivos"
                            card.tvBadge?.setTextColor(Color.parseColor("#34D399"))
                            card.btn?.isEnabled = true
                            card.btn?.alpha = 1.0f
                            card.btn?.text = "Configurar Práctica ►"
                        } else {
                            card.tvBadge?.text = "Próximamente"
                            card.tvBadge?.setTextColor(Color.parseColor("#94A3B8"))
                            card.btn?.alpha = 0.65f
                            card.btn?.text = "Sin reactivos publicados"
                        }

                        val answered = prog?.total_answered ?: 0
                        val correct = prog?.correct_count ?: 0
                        val acc = prog?.accuracy ?: 0.0
                        val accInt = acc.toInt().coerceIn(0, 100)

                        if (answered > 0) {
                            card.tvAnswered?.text = "Respondidas: $answered • Aciertos: $correct"
                            card.tvAccuracy?.text = "${acc}%"
                            card.pb?.progress = accInt
                        } else {
                            card.tvAnswered?.text = "Aún no has practicado esta área"
                            card.tvAccuracy?.text = "0%"
                            card.pb?.progress = 0
                        }
                    }

                    val summary = progressData?.summary
                    val totalPracticeAnswered = summary?.practice_questions_answered ?: 0
                    val globalAcc = summary?.accuracy ?: 0.0
                    val streak = summary?.streak_days ?: 0

                    tvGlobalSummary?.text =
                        "🎯 Banco Oficial: $totalBankPublished reactivos disponibles"
                    tvGlobalSub?.text = if (totalPracticeAnswered > 0) {
                        "Has respondido $totalPracticeAnswered preguntas en práctica • Precisión: ${globalAcc}% • Racha: $streak día(s)"
                    } else {
                        "Selecciona un área habilitada para iniciar tu primera práctica verificada."
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    isLoadingCatalog = false
                    if (!isAdded || view == null) return@withContext
                    pbLoading?.visibility = View.GONE
                    tvGlobalSummary?.text = "Servicio Question Bank no disponible"
                    tvGlobalSub?.text = netErr
                }
            }
        }
    }
}
