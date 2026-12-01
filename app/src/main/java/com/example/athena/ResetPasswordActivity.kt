package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.models.ResetPasswordRequest
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ResetPasswordActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reset_password)

        val etResetEmail = findViewById<TextInputEditText>(R.id.etResetEmail)
        val etResetToken = findViewById<TextInputEditText>(R.id.etResetToken)
        val etNewPassword = findViewById<TextInputEditText>(R.id.etNewPassword)
        val etConfirmNewPassword = findViewById<TextInputEditText>(R.id.etConfirmNewPassword)
        val btnReset = findViewById<Button>(R.id.btnReset)
        val tvBackLogin = findViewById<TextView>(R.id.tvBackLogin)

        val prefilledEmail = intent.getStringExtra("RESET_EMAIL")
            ?: intent.data?.getQueryParameter("email")
        val prefilledToken = intent.getStringExtra("RESET_TOKEN")
            ?: intent.data?.getQueryParameter("token")

        if (!prefilledEmail.isNullOrBlank()) {
            etResetEmail.setText(prefilledEmail)
        }
        if (!prefilledToken.isNullOrBlank()) {
            etResetToken.setText(prefilledToken)
        }

        btnReset.setOnClickListener {
            val email = etResetEmail.text?.toString()?.trim() ?: ""
            val token = etResetToken.text?.toString()?.trim() ?: ""
            val password = etNewPassword.text?.toString() ?: ""
            val confirmPassword = etConfirmNewPassword.text?.toString() ?: ""

            if (email.isEmpty() || token.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, R.string.error_invalid_email, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.length < 8) {
                Toast.makeText(
                    this,
                    "La contraseña debe tener al menos 8 caracteres.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                Toast.makeText(this, R.string.error_password_match, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnReset.isEnabled = false
            btnReset.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getCoreService(this@ResetPasswordActivity)
                    val response = api.resetPassword(
                        ResetPasswordRequest(
                            email = email,
                            token = token,
                            password = password,
                            password_confirmation = confirmPassword
                        )
                    )

                    withContext(Dispatchers.Main) {
                        btnReset.isEnabled = true
                        btnReset.text = getString(R.string.reset_button)

                        if (response.isSuccessful) {
                            val msg = response.body()?.message
                                ?: "Contraseña restablecida correctamente. Ya puedes iniciar sesión."
                            Toast.makeText(this@ResetPasswordActivity, msg, Toast.LENGTH_LONG).show()
                            val loginIntent = Intent(this@ResetPasswordActivity, LoginActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            startActivity(loginIntent)
                            finish()
                        } else {
                            val errorMsg = ApiErrorParser.parseHttpError(
                                response,
                                "El código de recuperación es inválido o ha expirado."
                            )
                            Toast.makeText(this@ResetPasswordActivity, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netError = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                    withContext(Dispatchers.Main) {
                        btnReset.isEnabled = true
                        btnReset.text = getString(R.string.reset_button)
                        Toast.makeText(this@ResetPasswordActivity, netError, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        tvBackLogin.setOnClickListener {
            finish()
        }
    }
}
