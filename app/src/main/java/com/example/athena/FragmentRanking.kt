package com.example.athena

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.RankingItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentRanking : Fragment() {

    private lateinit var tvSubtitle: TextView
    private lateinit var pbLoading: ProgressBar
    private lateinit var tvUserRankPosition: TextView
    private lateinit var tvUserRankName: TextView
    private lateinit var tvUserRankPoints: TextView
    private lateinit var containerPodiumTop3: LinearLayout
    private lateinit var containerLiveRanking: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_ranking, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvSubtitle = view.findViewById(R.id.tvRankingParticipantsSubtitle)
        pbLoading = view.findViewById(R.id.pbRankingLoading)
        tvUserRankPosition = view.findViewById(R.id.tvUserRankPosition)
        tvUserRankName = view.findViewById(R.id.tvUserRankName)
        tvUserRankPoints = view.findViewById(R.id.tvUserRankPoints)
        containerPodiumTop3 = view.findViewById(R.id.containerPodiumTop3)
        containerLiveRanking = view.findViewById(R.id.containerLiveRanking)

        loadRanking()
    }

    private fun loadRanking() {
        pbLoading.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val response = qbApi.getRanking()

                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    pbLoading.visibility = View.GONE

                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        val data = response.body()!!.data!!
                        tvSubtitle.text =
                            "${data.total_participants} estudiante(s) participando • 10 pts por cada reactivo único acertado"

                        val me = data.my_rank
                        if (me != null) {
                            tvUserRankPosition.text = "#${me.rank}"
                            tvUserRankName.text = me.resolveDisplayName()
                            tvUserRankPoints.text =
                                "${me.score} pts • Efectividad: ${me.accuracy}% (${me.distinct_correct} aciertos únicos)"
                        } else {
                            tvUserRankPosition.text = "#--"
                            tvUserRankName.text = "Aún sin clasificar"
                            tvUserRankPoints.text = "Responde preguntas oficiales para ingresar al ranking"
                        }

                        renderRankingRows(containerPodiumTop3, data.top_3, highlightPodium = true)
                        renderRankingRows(containerLiveRanking, data.ranking, highlightPodium = false)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible cargar el ranking institucional."
                        )
                        tvSubtitle.text = "Sin conexión"
                        renderEmptyState("⚠️ $errMsg")
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    pbLoading.visibility = View.GONE
                    tvSubtitle.text = "Servicio no disponible"
                    renderEmptyState("⚠️ $netErr")
                }
            }
        }
    }

    private fun renderRankingRows(
        container: LinearLayout,
        items: List<RankingItemDto>,
        highlightPodium: Boolean
    ) {
        container.removeAllViews()
        if (items.isEmpty()) {
            val density = resources.displayMetrics.density
            val emptyTv = TextView(requireContext()).apply {
                setBackgroundResource(R.drawable.bg_card_dark)
                val pad = (14 * density).toInt()
                setPadding(pad, pad, pad, pad)
                text = "Aún no hay participantes clasificados."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
            }
            container.addView(emptyTv)
            return
        }

        val density = resources.displayMetrics.density
        items.forEach { item ->
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(
                    when {
                        item.is_current_student -> Color.parseColor("#16325C")
                        highlightPodium -> Color.parseColor("#0F1D37")
                        else -> Color.parseColor("#0A1128")
                    }
                )
                val pad = (14 * density).toInt()
                setPadding(pad, pad, pad, pad)
            }

            val medal = when (item.rank) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#${item.rank}"
            }

            val posBadge = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (44 * density).toInt(),
                    (40 * density).toInt()
                ).apply { marginEnd = (12 * density).toInt() }
                text = medal
                textSize = if (item.rank <= 3) 18f else 13f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#60A5FA"))
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_badge_accent)
            }

            val textBox = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                orientation = LinearLayout.VERTICAL
            }

            // Respetar estrictamente public_name devuelto por el backend por privacidad
            val nameTv = TextView(requireContext()).apply {
                text = item.resolveDisplayName()
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
            }

            val detailTv = TextView(requireContext()).apply {
                val gradeLabel = item.grade?.takeIf { it.isNotBlank() } ?: "Grado 11°"
                text = "$gradeLabel • Efectividad: ${item.accuracy}% • ${item.total_answered} resp."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, (2 * density).toInt(), 0, 0)
            }

            textBox.addView(nameTv)
            textBox.addView(detailTv)

            val scoreTv = TextView(requireContext()).apply {
                text = "${item.score} pts"
                setTextColor(
                    when (item.rank) {
                        1 -> Color.parseColor("#FBBF24")
                        2 -> Color.parseColor("#E2E8F0")
                        3 -> Color.parseColor("#F97316")
                        else -> Color.parseColor("#34D399")
                    }
                )
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
            }

            card.addView(posBadge)
            card.addView(textBox)
            card.addView(scoreTv)
            container.addView(card)
        }
    }

    private fun renderEmptyState(message: String) {
        containerPodiumTop3.removeAllViews()
        containerLiveRanking.removeAllViews()
        val density = resources.displayMetrics.density
        val tv = TextView(requireContext()).apply {
            setBackgroundResource(R.drawable.bg_card_dark)
            val pad = (16 * density).toInt()
            setPadding(pad, pad, pad, pad)
            text = message
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        containerLiveRanking.addView(tv)
    }
}
