package com.example.athena

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.AiChatMessageDto
import com.example.athena.data.models.AiConversationDto
import com.example.athena.data.models.AiMessageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class FragmentTutor : Fragment() {

    private var activeConversationId: String? = null
    private val isSendingMessage = AtomicBoolean(false)

    private lateinit var tvActiveConversationLabel: TextView
    private lateinit var scrollTutorChat: ScrollView
    private lateinit var layoutSuggestions: LinearLayout
    private lateinit var containerChatMessages: LinearLayout
    private lateinit var etTutorQuery: EditText
    private lateinit var btnSendTutorQuery: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_tutor, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvActiveConversationLabel = view.findViewById(R.id.tvActiveConversationLabel)
        scrollTutorChat = view.findViewById(R.id.scrollTutorChat)
        layoutSuggestions = view.findViewById(R.id.layoutSuggestions)
        containerChatMessages = view.findViewById(R.id.containerChatMessages)
        etTutorQuery = view.findViewById(R.id.etTutorQuery)
        btnSendTutorQuery = view.findViewById(R.id.btnSendTutorQuery)

        view.findViewById<View>(R.id.btnNewAiChat)?.setOnClickListener {
            resetToNewConversation()
        }

        view.findViewById<View>(R.id.btnAiHistory)?.setOnClickListener {
            openConversationsHistoryDialog()
        }

        btnSendTutorQuery.setOnClickListener {
            val query = etTutorQuery.text?.toString()?.trim().orEmpty()
            sendQuery(query)
        }

        view.findViewById<View>(R.id.cardAlgebra)?.setOnClickListener {
            sendQuery("Hola ATHENA, ¿cómo puedo plantear y despejar ecuaciones lineales con fracciones en Saber 11?")
        }

        view.findViewById<View>(R.id.cardQuimica)?.setOnClickListener {
            sendQuery("Explícame de forma clara la diferencia entre alcanos, alquenos y alquinos para Ciencias Naturales.")
        }

        view.findViewById<View>(R.id.cardLectura)?.setOnClickListener {
            sendQuery("¿Cuáles son las claves para identificar la tesis central en un texto argumentativo de Lectura Crítica?")
        }
    }

    private fun resetToNewConversation() {
        activeConversationId = null
        containerChatMessages.removeAllViews()
        layoutSuggestions.visibility = View.VISIBLE
        tvActiveConversationLabel.text = "Sesión nueva • Conectado a ATHENA IA"
    }

    private fun sendQuery(queryText: String) {
        if (queryText.isBlank()) {
            Toast.makeText(requireContext(), "Escribe una consulta primero.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isSendingMessage.compareAndSet(false, true)) return

        etTutorQuery.text?.clear()
        layoutSuggestions.visibility = View.GONE
        appendChatBubble(role = "user", content = queryText)
        val thinkingView = appendChatBubble(
            role = "model",
            content = "🦊 Analizando tu consulta académica..."
        )

        btnSendTutorQuery.isEnabled = false
        btnSendTutorQuery.text = "Pensando..."

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val coreApi = ApiClient.getCoreService(requireContext())
                val response = coreApi.sendAiMessage(
                    AiMessageRequest(
                        message = queryText,
                        conversation_id = activeConversationId
                    )
                )

                withContext(Dispatchers.Main) {
                    isSendingMessage.set(false)
                    if (!isAdded || view == null) return@withContext
                    btnSendTutorQuery.isEnabled = true
                    btnSendTutorQuery.text = "Enviar"

                    val body = response.body()
                    val replyText = body?.resolveReplyText()
                    if (response.isSuccessful && body?.success == true && !replyText.isNullOrBlank()) {
                        activeConversationId = body.resolveConversationId() ?: activeConversationId
                        val title = body.data?.title
                        tvActiveConversationLabel.text = if (!title.isNullOrBlank()) {
                            "Conversación activa: $title"
                        } else {
                            "Conversación activa guardada"
                        }
                        updateBubbleContent(thinkingView, cleanMarkdownForDisplay(replyText))
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible obtener respuesta del Tutor IA."
                        )
                        updateBubbleContent(thinkingView, "⚠️ $errMsg")
                    }
                    scrollToBottom()
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                withContext(Dispatchers.Main) {
                    isSendingMessage.set(false)
                    if (!isAdded || view == null) return@withContext
                    btnSendTutorQuery.isEnabled = true
                    btnSendTutorQuery.text = "Enviar"
                    updateBubbleContent(thinkingView, "⚠️ $netErr")
                    scrollToBottom()
                }
            }
        }
    }

    private fun openConversationsHistoryDialog() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val coreApi = ApiClient.getCoreService(requireContext())
                val response = coreApi.getAiConversations()

                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    if (response.isSuccessful && response.body()?.isOk == true) {
                        val list: List<AiConversationDto> = response.body()?.data.orEmpty()
                            .filter { it.resolveId().isNotEmpty() }

                        if (list.isEmpty()) {
                            Toast.makeText(
                                requireContext(),
                                "Aún no tienes conversaciones guardadas con el Tutor IA.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@withContext
                        }

                        val titles = list.map { conv ->
                            val title = conv.title?.takeIf { it.isNotBlank() } ?: "Conversación"
                            val count = conv.total_messages
                            "$title ($count msj)"
                        }.toTypedArray()

                        AlertDialog.Builder(requireContext())
                            .setTitle("Conversaciones anteriores")
                            .setItems(titles) { _, which ->
                                loadConversationById(list[which].resolveId(), list[which].title)
                            }
                            .setNegativeButton("Cerrar", null)
                            .show()
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No se pudo consultar el historial de conversaciones."
                        )
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun loadConversationById(convId: String, fallbackTitle: String?) {
        tvActiveConversationLabel.text = "Cargando conversación..."
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = ApiClient.getCoreService(requireContext())
                    .getAiConversationDetail(convId)

                withContext(Dispatchers.Main) {
                    if (!isAdded || view == null) return@withContext
                    if (response.isSuccessful && response.body()?.isOk == true && response.body()?.data != null) {
                        val detail = response.body()!!.data!!
                        activeConversationId = detail.resolveId().ifEmpty { convId }
                        tvActiveConversationLabel.text =
                            "Conversación: ${detail.title ?: fallbackTitle ?: "Activa"}"

                        renderConversationMessages(detail.messages)
                    } else {
                        val errMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible recuperar esa conversación."
                        )
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val netErr = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    Toast.makeText(requireContext(), netErr, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun renderConversationMessages(messages: List<AiChatMessageDto>) {
        containerChatMessages.removeAllViews()
        if (messages.isEmpty()) {
            layoutSuggestions.visibility = View.VISIBLE
            return
        }
        layoutSuggestions.visibility = View.GONE
        messages.forEach { msg ->
            val role = msg.role ?: "model"
            val text = if (role == "user") {
                msg.content ?: ""
            } else {
                cleanMarkdownForDisplay(msg.content ?: "")
            }
            appendChatBubble(role = role, content = text)
        }
        scrollToBottom()
    }

    private fun appendChatBubble(role: String, content: String): TextView {
        val density = resources.displayMetrics.density
        val isUser = role.equals("user", ignoreCase = true)

        val card = LinearLayout(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (10 * density).toInt()
                if (isUser) {
                    marginStart = (28 * density).toInt()
                } else {
                    marginEnd = (16 * density).toInt()
                }
            }
            orientation = LinearLayout.VERTICAL
            val pad = (14 * density).toInt()
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(
                if (isUser) Color.parseColor("#16325C") else Color.parseColor("#0A1128")
            )
        }

        val senderTv = TextView(requireContext()).apply {
            text = if (isUser) "👤 Tú" else "🦊 Tutor IA ATHENA"
            setTextColor(if (isUser) Color.parseColor("#60A5FA") else Color.parseColor("#F59E0B"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }

        val bodyTv = TextView(requireContext()).apply {
            text = content
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 14f
            setLineSpacing(6f, 1.05f)
            setPadding(0, (6 * density).toInt(), 0, 0)
        }

        card.addView(senderTv)
        card.addView(bodyTv)
        containerChatMessages.addView(card)
        scrollToBottom()
        return bodyTv
    }

    private fun updateBubbleContent(bodyTextView: TextView, newText: String) {
        bodyTextView.text = newText
    }

    private fun cleanMarkdownForDisplay(raw: String): String {
        return raw
            .replace(Regex("^#{1,4}\\s*", RegexOption.MULTILINE), "• ")
            .replace("**", "")
            .trim()
    }

    private fun scrollToBottom() {
        scrollTutorChat.post {
            scrollTutorChat.fullScroll(View.FOCUS_DOWN)
        }
    }
}
