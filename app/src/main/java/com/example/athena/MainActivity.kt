package com.example.athena

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.data.api.ApiClient
import com.example.athena.data.api.SessionManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNavigationView: BottomNavigationView
    private var suppressNavListener = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sessionManager = SessionManager.getInstance(this)
        if (!sessionManager.isLoggedIn()) {
            redirectToLogin(expired = false)
            return
        }

        setContentView(R.layout.activity_main)

        val mainRoot = findViewById<View>(R.id.main)
        val fragmentContainer = findViewById<View>(R.id.fragment_container)
        bottomNavigationView = findViewById(R.id.bottomNavigationView)

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            fragmentContainer.setPadding(0, systemBars.top, 0, 0)

            val lp = bottomNavigationView.layoutParams as ViewGroup.MarginLayoutParams
            val baseMargin = resources.getDimensionPixelSize(R.dimen.bottom_nav_margin_bottom)
            lp.bottomMargin = systemBars.bottom + baseMargin
            bottomNavigationView.layoutParams = lp

            insets
        }

        bottomNavigationView.setOnItemSelectedListener { item ->
            if (suppressNavListener) return@setOnItemSelectedListener true
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_inicio -> FragmentInicio()
                R.id.nav_simulacros -> FragmentSimulacros()
                R.id.nav_practicas -> FragmentPracticas()
                R.id.nav_tutor -> FragmentTutor()
                R.id.nav_perfil -> FragmentPerfil()
                else -> FragmentInicio()
            }
            loadFragment(fragment)
            true
        }

        if (savedInstanceState == null) {
            verifyActiveSession(sessionManager)

            val openTab = intent.getStringExtra("OPEN_TAB")
            val (defaultItemId, defaultFragment) = when (openTab) {
                "tutor" -> Pair(R.id.nav_tutor, FragmentTutor())
                "practicas" -> Pair(R.id.nav_practicas, FragmentPracticas())
                "simulacros" -> Pair(R.id.nav_simulacros, FragmentSimulacros())
                "estadisticas" -> Pair(R.id.nav_perfil, FragmentEstadisticas())
                else -> Pair(R.id.nav_inicio, FragmentInicio())
            }

            if (bottomNavigationView.selectedItemId != defaultItemId) {
                suppressNavListener = true
                bottomNavigationView.selectedItemId = defaultItemId
                suppressNavListener = false
            }
            loadFragment(defaultFragment)
        }
    }

    private fun verifyActiveSession(sessionManager: SessionManager) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = ApiClient.getCoreService(this@MainActivity).getMe()
                if (response.isSuccessful) {
                    response.body()?.resolveUser()?.let { freshUser ->
                        sessionManager.saveUser(freshUser)
                    }
                } else if (response.code() == 401 || response.code() == 403) {
                    sessionManager.clearSession()
                    withContext(Dispatchers.Main) {
                        if (!isFinishing && !isDestroyed) {
                            val blockedMsg = if (response.code() == 403) {
                                "Tu cuenta ha sido bloqueada o suspendida por administración."
                            } else {
                                "Tu sesión ha expirado. Inicia sesión nuevamente."
                            }
                            Toast.makeText(this@MainActivity, blockedMsg, Toast.LENGTH_LONG).show()
                            redirectToLogin(expired = false)
                        }
                    }
                }
            } catch (_: Exception) {
                // Si no hay red temporalmente al abrir, se conserva la sesión local hasta reconectar
            }
        }
    }

    private fun redirectToLogin(expired: Boolean) {
        val loginIntent = Intent(this, LoginActivity::class.java).apply {
            if (expired) putExtra("SESSION_EXPIRED", true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(loginIntent)
        finish()
    }

    fun selectFragment(fragment: Fragment) {
        val navId = when (fragment) {
            is FragmentInicio -> R.id.nav_inicio
            is FragmentSimulacros -> R.id.nav_simulacros
            is FragmentPracticas -> R.id.nav_practicas
            is FragmentTutor -> R.id.nav_tutor
            is FragmentPerfil -> R.id.nav_perfil
            else -> null
        }

        if (navId != null) {
            if (bottomNavigationView.selectedItemId == navId) {
                loadFragment(fragment)
            } else {
                bottomNavigationView.selectedItemId = navId
            }
        } else {
            loadFragment(fragment)
        }
    }

    fun loadFragment(fragment: Fragment) {
        if (isFinishing || isDestroyed) return
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commitAllowingStateLoss()
    }
}
