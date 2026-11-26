package com.example.athena

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.athena.data.api.SessionManager

class FragmentInicio : Fragment() {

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
        val firstName = user?.full_name?.split(" ")?.firstOrNull() ?: "Estudiante"
        view.findViewById<TextView>(R.id.tvWelcomeStudent)?.text = "¡Hola, $firstName! 👋"

        // Manejo de acciones rápidas
        view.findViewById<View>(R.id.btn_ir_simulacro)?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentSimulacros())
            }
        }

        view.findViewById<View>(R.id.btn_ir_tutor)?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentTutor())
            }
        }
    }
}
