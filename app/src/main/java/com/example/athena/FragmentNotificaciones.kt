package com.example.athena

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.NotificationDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentNotificaciones : Fragment() {

    private lateinit var containerLiveNotifications: LinearLayout
    private lateinit var tvMarkAllRead: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_notificaciones, container, false)
        containerLiveNotifications = view.findViewById(R.id.containerLiveNotifications)
        tvMarkAllRead = view.findViewById(R.id.tvMarkAllRead)

        tvMarkAllRead.setOnClickListener {
            Toast.makeText(requireContext(), "Todas las notificaciones leídas", Toast.LENGTH_SHORT).show()
        }

        loadNotifications()
        return view
    }

    private fun loadNotifications() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val api = ApiClient.getApiService(requireContext())
                val response = api.getNotifications()
                if (response.isSuccessful && response.body()?.data != null) {
                    val notifs = response.body()!!.data!!
                    withContext(Dispatchers.Main) {
                        renderNotifications(notifs)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    // Si falla la red se mantiene la plantilla base
                }
            }
        }
    }

    private fun renderNotifications(notifications: List<NotificationDto>) {
        if (!isAdded || view == null) return
        containerLiveNotifications.removeAllViews()

        for (item in notifications) {
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, 16)
                }
                orientation = LinearLayout.HORIZONTAL
                setBackgroundResource(R.drawable.bg_card_dark)
                setPadding(28, 28, 28, 28)
            }

            val icon = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(90, 90).apply {
                    marginEnd = 24
                }
                text = "🔔"
                textSize = 18f
                gravity = android.view.Gravity.CENTER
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

            val title = TextView(requireContext()).apply {
                text = item.title
                setTextColor(resources.getColor(R.color.athena_text_primary, null))
                textSize = 15f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            val message = TextView(requireContext()).apply {
                text = item.message
                setTextColor(resources.getColor(R.color.athena_text_secondary, null))
                textSize = 13f
                setPadding(0, 4, 0, 0)
            }

            textContainer.addView(title)
            textContainer.addView(message)

            card.addView(icon)
            card.addView(textContainer)

            card.setOnClickListener {
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        ApiClient.getApiService(requireContext()).markNotificationAsRead(item.id)
                    } catch (_: Exception) {}
                }
                card.alpha = 0.6f
            }

            containerLiveNotifications.addView(card)
        }
    }
}
