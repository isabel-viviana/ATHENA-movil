package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.ApiErrorParser
import com.example.athena.data.api.SessionManager
import com.example.athena.data.models.LoginRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionManager = SessionManager.getInstance(this)
        if (intent.getBooleanExtra("SESSION_EXPIRED", false)) {
            sessionManager.clearSession()
            Toast.makeText(
                this,
                "Tu sesión expiró o fue cerrada en otro dispositivo. Inicia sesión nuevamente.",
                Toast.LENGTH_LONG
            ).show()
        } else if (sessionManager.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_login)

        val rootScrollView = findViewById<android.view.View>(R.id.loginScroll)
        ViewCompat.setOnApplyWindowInsetsListener(rootScrollView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val basePadding = (20 * resources.displayMetrics.density).toInt()
            v.setPadding(
                basePadding,
                systemBars.top + basePadding,
                basePadding,
                systemBars.bottom + basePadding
            )
            insets
        }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnGoogle = findViewById<TextView>(R.id.btnGoogle)
        val btnFacebook = findViewById<TextView>(R.id.btnFacebook)
        val btnApple = findViewById<TextView>(R.id.btnApple)
        val tvForgot = findViewById<TextView>(R.id.tvForgot)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_fields, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, R.string.error_invalid_email, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false
            btnLogin.text = getString(R.string.loading_message)

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val api = ApiClient.getCoreService(this@LoginActivity)
                    val response = api.login(LoginRequest(email = email, password = password))

                    if (response.isSuccessful && response.body() != null) {
                        val authBody = response.body()!!
                        val token = authBody.resolveToken()
                        val user = authBody.resolveUser()

                        if (token.isNullOrBlank() || user == null) {
                            withContext(Dispatchers.Main) {
                                btnLogin.isEnabled = true
                                btnLogin.text = getString(R.string.login_button)
                                Toast.makeText(
                                    this@LoginActivity,
                                    "Respuesta de autenticación incompleta del servidor.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            return@launch
                        }

                        sessionManager.saveToken(token)
                        sessionManager.saveUser(user)

                        withContext(Dispatchers.Main) {
                            btnLogin.isEnabled = true
                            btnLogin.text = getString(R.string.login_button)
                            Toast.makeText(
                                this@LoginActivity,
                                "¡Bienvenido, ${user.full_name}!",
                                Toast.LENGTH_SHORT
                            ).show()
                            val mainIntent = Intent(this@LoginActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                            startActivity(mainIntent)
                            finish()
                        }
                    } else {
                        val errorMsg = ApiErrorParser.parseHttpError(
                            response,
                            "No fue posible iniciar sesión. Verifica tus credenciales."
                        )
                        withContext(Dispatchers.Main) {
                            btnLogin.isEnabled = true
                            btnLogin.text = getString(R.string.login_button)
                            Toast.makeText(this@LoginActivity, errorMsg, Toast.LENGTH_LONG).show()
                        }
                    }
                } catch (e: Exception) {
                    val netError = ApiErrorParser.parseThrowable(e, "Laravel Core (:8000)")
                    withContext(Dispatchers.Main) {
                        btnLogin.isEnabled = true
                        btnLogin.text = getString(R.string.login_button)
                        Toast.makeText(this@LoginActivity, netError, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        val socialPendingMessage = getString(R.string.social_pending_msg)
        btnGoogle.setOnClickListener {
            Toast.makeText(this, socialPendingMessage, Toast.LENGTH_SHORT).show()
        }
        btnFacebook.setOnClickListener {
            Toast.makeText(this, socialPendingMessage, Toast.LENGTH_SHORT).show()
        }
        btnApple.setOnClickListener {
            Toast.makeText(this, socialPendingMessage, Toast.LENGTH_SHORT).show()
        }

        tvForgot.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }
}
