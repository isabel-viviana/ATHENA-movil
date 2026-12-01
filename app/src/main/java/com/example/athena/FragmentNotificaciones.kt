package com.example.athena

import android.app.AlertDialog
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
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.NotificationDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentNotificaciones : Fragment() {

    private var currentFilter = "all"
    private lateinit var containerLiveNotifications: LinearLayout
    private lateinit var tvMarkAllRead: TextView
    private lateinit var tvUnreadInfo: TextView
    private lateinit var btnNotifFilter: TextView
    private lateinit var pbLoading: ProgressBar

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_notificaciones, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        containerLiveNotifications = view.findViewById(R.id.containerLiveNotifications)
        tvMarkAllRead = view.findViewById(R.id.tvMarkAllRead)
        tvUnreadInfo = view.findViewById(R.id.tvUnreadNotificationsInfo)
        btnNotifFilter = view.findViewById(R.id.btnNotifFilter)
        pbLoading = view.findViewById(R.id.pbNotificationsLoading)

        tvMarkAllRead.setOnClickListener {
            markAllAsReadOnBackend()
        }

        btnNotifFilter.setOnClickListener {
            val labels = arrayOf("Todas", "No leídas", "Leídas")
            val keys = arrayOf("all", "unread", "read")
            AlertDialog.Builder(requireContext())
                .setTitle("Filtrar notificaciones")
                .setItems(labels) { _, which ->
                    currentFilter = keys[which]
                    btnNotifFilter.text = "${labels[which]} ▼"
                    loadNotifications()
                }
                .show()
        }

        loadNotifications()
    }

    private fun loadNotifications() {
        pbLoading.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val qbApi = ApiClient.getQuestionBankService(requireContext())
                val response = qbApi.getNotifications(currentFilter)

                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    pbLoading.visibility = View.GONE

                    if (response.isSuccessful && response.body()?.isOk == true) {
                        val body = response.body()!!
                        val items = body.data.orEmpty()
                        val unread = body.unread_count ?: items.count { !it.is_read }
                        tvUnreadInfo.text = if (unread > 0) {
                            "Tienes $unread notificación(es) sin leer"
                        } else {
                            "Estás al día: 0 notificaciones pendientes"
                        }
                        tvMarkAllRead.isEnabled = unread > 0
                        tvMarkAllRead.alpha = if (unread > 0) 1.0f else 0.45f
                        renderNotifications(items)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible cargar las notificaciones."
                        )
                        tvUnreadInfo.text = "Sin conexión"
                        renderEmptyState("⚠️ $errMsg")
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    pbLoading.visibility = View.GONE
                    tvUnreadInfo.text = "Servicio no disponible"
                    renderEmptyState("⚠️ $netErr")
                }
            }
        }
    }

    private fun markAllAsReadOnBackend() {
        tvMarkAllRead.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = ApiClient.getQuestionBankService(requireContext())
                    .markAllNotificationsAsRead()

                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    if (response.isSuccessful && response.body()?.isOk == true) {
                        Toast.makeText(
                            requireContext(),
                            response.body()?.message ?: "Todas las notificaciones fueron marcadas como leídas.",
                            Toast.LENGTH_SHORT
                        ).show()
                        loadNotifications()
                    } else {
                        tvMarkAllRead.isEnabled = true
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No se pudieron marcar las notificaciones."
                        )
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Question Bank (:8001)")
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    tvMarkAllRead.isEnabled = true
                    Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun renderNotifications(notifications: List<NotificationDto>) {
        containerLiveNotifications.removeAllViews()
        if (notifications.isEmpty()) {
            renderEmptyState("No tienes notificaciones registradas en esta vista.")
            return
        }

        val density = resources.displayMetrics.density
        notifications.forEach { item ->
            val card = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(
                    if (item.is_read) Color.parseColor("#0A1128") else Color.parseColor("#132342")
                )
                val pad = (14 * density).toInt()
                setPadding(pad, pad, pad, pad)
                alpha = if (item.is_read) 0.78f else 1.0f
            }

            val icon = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (40 * density).toInt(),
                    (40 * density).toInt()
                ).apply { marginEnd = (12 * density).toInt() }
                text = if (item.is_read) "✉️" else "🔔"
                textSize = 16f
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_badge_accent)
            }

            val textContainer = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                orientation = LinearLayout.VERTICAL
            }

            val title = TextView(requireContext()).apply {
                text = if (item.is_read) item.title else "• ${item.title}"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(null, if (item.is_read) Typeface.NORMAL else Typeface.BOLD)
            }

            val message = TextView(requireContext()).apply {
                text = item.message
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 13f
                setPadding(0, (3 * density).toInt(), 0, 0)
            }

            val dateStr = (item.created_at ?: "").take(16).replace("T", " ")
            val meta = TextView(requireContext()).apply {
                text = if (item.is_read) "Leída • $dateStr" else "Sin leer • $dateStr (Toca para marcar leída)"
                setTextColor(
                    if (item.is_read) Color.parseColor("#64748B") else Color.parseColor("#60A5FA")
                )
                textSize = 11f
                setPadding(0, (4 * density).toInt(), 0, 0)
            }

            textContainer.addView(title)
            textContainer.addView(message)
            textContainer.addView(meta)

            card.addView(icon)
            card.addView(textContainer)

            card.setOnClickListener {
                if (!item.is_read) {
                    markSingleAsRead(item.id)
                }
            }

            containerLiveNotifications.addView(card)
        }
    }

    private fun markSingleAsRead(notificationId: Int) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val res = ApiClient.getQuestionBankService(requireContext())
                    .markNotificationAsRead(notificationId)
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    if (res.isSuccessful && res.body()?.isOk == true) {
                        loadNotifications()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun renderEmptyState(message: String) {
        containerLiveNotifications.removeAllViews()
        val density = resources.displayMetrics.density
        val tv = TextView(requireContext()).apply {
            setBackgroundResource(R.drawable.bg_card_dark)
            val pad = (18 * density).toInt()
            setPadding(pad, pad, pad, pad)
            text = message
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
        }
        containerLiveNotifications.addView(tv)
    }
}
