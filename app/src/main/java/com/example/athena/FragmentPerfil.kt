package com.example.athena

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.SessionManager
import com.example.athena.data.models.UpdateProfileRequest
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentPerfil : Fragment() {

    private lateinit var tvUserName: TextView
    private lateinit var tvUserEmail: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_perfil, container, false)

        tvUserName = view.findViewById(R.id.tvUserName)
        tvUserEmail = view.findViewById(R.id.tvUserEmail)

        val sessionManager = SessionManager.getInstance(requireContext())
        val localUser = sessionManager.getUser()
        if (localUser != null) {
            tvUserName.text = localUser.full_name
            tvUserEmail.text = localUser.email
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val api = ApiClient.getApiService(requireContext())
                val response = api.getProfile()
                if (response.isSuccessful && response.body()?.data != null) {
                    val freshUser = response.body()!!.data!!
                    sessionManager.saveUser(freshUser)
                    withContext(Dispatchers.Main) {
                        tvUserName.text = freshUser.full_name
                        tvUserEmail.text = freshUser.email
                    }
                }
            } catch (_: Exception) {
            }
        }

        view.findViewById<View>(R.id.layoutConfiguracion)?.setOnClickListener {
            showEditProfileDialog()
        }

        view.findViewById<View>(R.id.layoutNotificaciones)?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentNotificaciones())
            }
        }

        view.findViewById<View>(R.id.layoutRanking)?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentRanking())
            }
        }

        view.findViewById<View>(R.id.layoutEstadisticas)?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).selectFragment(FragmentEstadisticas())
            }
        }

        view.findViewById<View>(R.id.layoutCerrarSesion)?.setOnClickListener {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    ApiClient.getApiService(requireContext()).logout()
                } catch (_: Exception) {
                }
                sessionManager.clearSession()
                ApiClient.reset()
                withContext(Dispatchers.Main) {
                    val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    requireActivity().finish()
                }
            }
        }

        return view
    }

    private fun showEditProfileDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_profile, null)
        val etName = dialogView.findViewById<TextInputEditText>(R.id.etName)
        val etEmail = dialogView.findViewById<TextInputEditText>(R.id.etEmail)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancel)
        val btnSave = dialogView.findViewById<Button>(R.id.btnSave)

        etName.setText(tvUserName.text.toString())
        etEmail.setText(tvUserEmail.text.toString())
        etEmail.isEnabled = false // El correo oficial no se modifica desde el perfil básico

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSave.setOnClickListener {
            val name = etName.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(requireContext(), R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            btnSave.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(requireContext())
                    val response = api.updateProfile(UpdateProfileRequest(full_name = name))

                    withContext(Dispatchers.Main) {
                        btnSave.isEnabled = true
                        btnSave.text = "Guardar"

                        if (response.isSuccessful && response.body()?.data != null) {
                            val updatedUser = response.body()!!.data!!
                            SessionManager.getInstance(requireContext()).saveUser(updatedUser)
                            tvUserName.text = updatedUser.full_name
                            Toast.makeText(requireContext(), "Perfil actualizado en Laravel", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        } else {
                            Toast.makeText(requireContext(), "Error al actualizar perfil", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnSave.isEnabled = true
                        btnSave.text = "Guardar"
                        Toast.makeText(requireContext(), "Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        dialog.show()
    }
}
