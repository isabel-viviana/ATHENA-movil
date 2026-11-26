package com.example.athena

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.models.AiMessageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentTutor : Fragment() {

    private var activeConversationId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_tutor, container, false)

        val etTutorQuery = view.findViewById<EditText>(R.id.etTutorQuery)
        val btnSendTutorQuery = view.findViewById<TextView>(R.id.btnSendTutorQuery)
        val layoutTutorResponse = view.findViewById<LinearLayout>(R.id.layoutTutorResponse)
        val tvTutorResponseText = view.findViewById<TextView>(R.id.tvTutorResponseText)

        val cardAlgebra = view.findViewById<View>(R.id.cardAlgebra)
        val cardQuimica = view.findViewById<View>(R.id.cardQuimica)
        val cardLectura = view.findViewById<View>(R.id.cardLectura)

        val sendQuery: (String) -> Unit = { queryText ->
            if (queryText.isBlank()) {
                Toast.makeText(requireContext(), "Por favor escribe una consulta", Toast.LENGTH_SHORT).show()
            } else {
                btnSendTutorQuery.isEnabled = false
                btnSendTutorQuery.text = "Pensando..."
                layoutTutorResponse.visibility = View.VISIBLE
                tvTutorResponseText.text = "El Zorro ATHENA está analizando tu duda y formulando una respuesta..."

                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val api = ApiClient.getApiService(requireContext())
                        val response = api.sendAiMessage(
                            AiMessageRequest(
                                message = queryText,
                                conversation_id = activeConversationId
                            )
                        )

                        withContext(Dispatchers.Main) {
                            btnSendTutorQuery.isEnabled = true
                            btnSendTutorQuery.text = "Preguntar"
                            if (response.isSuccessful && response.body()?.data != null) {
                                val data = response.body()!!.data!!
                                activeConversationId = data.conversation_id
                                tvTutorResponseText.text = data.getMessageText()
                                etTutorQuery.text?.clear()
                            } else {
                                tvTutorResponseText.text = "El servicio de ATHENA IA no se encuentra disponible momentáneamente. Intenta de nuevo."
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            btnSendTutorQuery.isEnabled = true
                            btnSendTutorQuery.text = "Preguntar"
                            tvTutorResponseText.text = "Error al conectar con ATHENA IA: ${e.localizedMessage}"
                        }
                    }
                }
            }
        }

        btnSendTutorQuery.setOnClickListener {
            val query = etTutorQuery.text?.toString()?.trim() ?: ""
            sendQuery(query)
        }

        cardAlgebra?.setOnClickListener {
            val q = "Hola Zorro ATHENA, ¿cómo puedo despejar ecuaciones lineales con fracciones?"
            etTutorQuery.setText(q)
            sendQuery(q)
        }

        cardQuimica?.setOnClickListener {
            val q = "Explícame la diferencia entre alcanos, alquenos y alquinos para el examen Saber 11."
            etTutorQuery.setText(q)
            sendQuery(q)
        }

        cardLectura?.setOnClickListener {
            val q = "¿Cuáles son las claves para identificar la tesis en un texto argumentativo de lectura crítica?"
            etTutorQuery.setText(q)
            sendQuery(q)
        }

        return view
    }
}
