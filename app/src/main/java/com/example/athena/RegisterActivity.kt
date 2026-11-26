package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.SessionManager
import com.example.athena.data.models.RegisterRequest
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val etConfirmPassword = findViewById<TextInputEditText>(R.id.etConfirmPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvLogin = findViewById<TextView>(R.id.tvLogin)

        val sessionManager = SessionManager.getInstance(this)

        btnRegister.setOnClickListener {
            val name = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()
            val confirmPassword = etConfirmPassword.text.toString().trim()

            if (name.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, R.string.error_invalid_email, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.length < 8) {
                Toast.makeText(this, "La contraseña debe tener al menos 8 caracteres", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                Toast.makeText(this, R.string.error_password_match, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnRegister.isEnabled = false
            btnRegister.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getApiService(this@RegisterActivity)
                    val response = api.register(
                        RegisterRequest(
                            full_name = name,
                            email = email,
                            password = password,
                            password_confirmation = confirmPassword
                        )
                    )

                    withContext(Dispatchers.Main) {
                        btnRegister.isEnabled = true
                        btnRegister.text = getString(R.string.register_button)

                        if (response.isSuccessful && response.body() != null) {
                            val authBody = response.body()!!
                            val token = authBody.token ?: authBody.access_token ?: ""
                            sessionManager.saveToken(token)
                            authBody.user?.let { sessionManager.saveUser(it) }

                            Toast.makeText(
                                this@RegisterActivity,
                                "¡Cuenta creada exitosamente!",
                                Toast.LENGTH_SHORT
                            ).show()

                            val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                            startActivity(intent)
                            finish()
                        } else {
                            val errorJson = response.errorBody()?.string()
                            val errorMsg = try {
                                val obj = JSONObject(errorJson ?: "")
                                val errors = obj.optJSONObject("errors")
                                if (errors != null) {
                                    val firstKey = errors.keys().next()
                                    errors.getJSONArray(firstKey).getString(0)
                                } else {
                                    obj.optString("message", "Error al registrar el usuario")
                                }
                            } catch (e: Exception) {
                                "Error al registrar el usuario"
                            }
                            Toast.makeText(this@RegisterActivity, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        btnRegister.isEnabled = true
                        btnRegister.text = getString(R.string.register_button)
                        Toast.makeText(
                            this@RegisterActivity,
                            "Error de conexión: ${e.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        tvLogin.setOnClickListener {
            finish()
        }
    }
}
