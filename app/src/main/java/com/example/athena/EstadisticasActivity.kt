package com.example.athena

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.util.StatsUiController

class EstadisticasActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estadisticas)

        val rootView = findViewById<android.view.View>(android.R.id.content)
        StatsUiController(
            context = this,
            rootView = rootView,
            scope = lifecycleScope,
            onOpenPracticasGeneral = {
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra("OPEN_TAB", "practicas")
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
                finish()
            }
        ).init()
    }
}
