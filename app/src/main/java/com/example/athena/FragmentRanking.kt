package com.example.athena

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.RankingItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentRanking : Fragment() {

    private lateinit var tvUserRankPosition: TextView
    private lateinit var tvUserRankName: TextView
    private lateinit var tvUserRankPoints: TextView
    private lateinit var containerLiveRanking: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_ranking, container, false)
        tvUserRankPosition = view.findViewById(R.id.tvUserRankPosition)
        tvUserRankName = view.findViewById(R.id.tvUserRankName)
        tvUserRankPoints = view.findViewById(R.id.tvUserRankPoints)
        containerLiveRanking = view.findViewById(R.id.containerLiveRanking)

        loadRanking()
        return view
    }

    private fun loadRanking() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val api = ApiClient.getApiService(requireContext())
                val response = api.getRanking()
                if (response.isSuccessful && response.body()?.data != null) {
                    val data = response.body()!!.data!!
                    withContext(Dispatchers.Main) {
                        data.current_user?.let { user ->
                            tvUserRankPosition.text = "#${user.position}"
                            tvUserRankName.text = user.name
                            tvUserRankPoints.text = "${user.score_points} Pts • Promedio: ${user.average_score}%"
                        }
                        renderLeaderboard(data.leaderboard)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun renderLeaderboard(leaderboard: List<RankingItemDto>) {
        if (!isAdded || view == null) return
        containerLiveRanking.removeAllViews()

        for (item in leaderboard) {
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, 20)
                }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_dark)
                setPadding(32, 32, 32, 32)
            }

            val medal = when (item.position) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#${item.position}"
            }

            val posBadge = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(90, 90).apply {
                    marginEnd = 24
                }
                text = medal
                textSize = if (item.position <= 3) 22f else 15f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#60A5FA"))
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_badge_accent)
            }

            val textContainer = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
                orientation = LinearLayout.VERTICAL
            }

            val name = TextView(requireContext()).apply {
                text = if (item.is_current_user) "${item.name} (Tú)" else item.name
                setTextColor(Color.WHITE)
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
            }

            val details = TextView(requireContext()).apply {
                text = "Grado ${item.grade ?: "11°"} • Promedio: ${item.average_score}%"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(0, 4, 0, 0)
            }

            textContainer.addView(name)
            textContainer.addView(details)

            val score = TextView(requireContext()).apply {
                text = "${item.score_points} pts"
                setTextColor(Color.parseColor("#34D399"))
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
            }

            card.addView(posBadge)
            card.addView(textContainer)
            card.addView(score)

            containerLiveRanking.addView(card)
        }
    }
}
