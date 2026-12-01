package com.example.athena

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.athena.util.MockConfigUiController

class MockConfigActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mock_config)

        val rootView = findViewById<android.view.View>(android.R.id.content)
        MockConfigUiController(
            context = this,
            rootView = rootView,
            scope = lifecycleScope,
            onCancel = { finish() },
            onLaunched = { finish() }
        ).init()
    }
}
