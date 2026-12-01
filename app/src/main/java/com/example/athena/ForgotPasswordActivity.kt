package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.ForgotPasswordRequest
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ForgotPasswordActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val btnSend = findViewById<Button>(R.id.btnSend)
        val tvBackLogin = findViewById<TextView>(R.id.tvBackLogin)

        btnSend.setOnClickListener {
            val email = etEmail.text?.toString()?.trim() ?: ""

            if (email.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, R.string.error_invalid_email, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSend.isEnabled = false
            btnSend.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getCoreService(this@ForgotPasswordActivity)
                    val response = api.forgotPassword(ForgotPasswordRequest(email = email))

                    withContext(Dispatchers.Main) {
                        btnSend.isEnabled = true
                        btnSend.text = getString(R.string.send_instructions)

                        if (response.isSuccessful) {
                            val msg = response.body()?.message
                                ?: "Solicitud procesada. Si tienes un código de recuperación, ingrésalo a continuación."
                            AlertDialog.Builder(this@ForgotPasswordActivity)
                                .setTitle("Recuperación solicitada")
                                .setMessage(msg)
                                .setPositiveButton("Ingresar código") { _, _ ->
                                    val intent = Intent(
                                        this@ForgotPasswordActivity,
                                        ResetPasswordActivity::class.java
                                    ).apply {
                                        putExtra("RESET_EMAIL", email)
                                    }
                                    startActivity(intent)
                                    finish()
                                }
                                .setNegativeButton("Volver al login") { _, _ ->
                                    finish()
                                }
                                .show()
                        } else {
                            val errorMsg = ApiErrorParser.parseHttpError(
                                response,
                                "No se pudo procesar la recuperación de contraseña."
                            )
                            Toast.makeText(this@ForgotPasswordActivity, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netError = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                    withContext(Dispatchers.Main) {
                        btnSend.isEnabled = true
                        btnSend.text = getString(R.string.send_instructions)
                        Toast.makeText(this@ForgotPasswordActivity, netError, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        tvBackLogin.setOnClickListener {
            finish()
        }
    }
}
