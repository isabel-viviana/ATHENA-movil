package com.example.athena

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FragmentEstadisticas : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.activity_estadisticas, container, false)

        val btnDeepAnalysis = view.findViewById<Button>(R.id.btnDeepAnalysis)
        val lineChart = view.findViewById<LineChartView>(R.id.lineChart)
        val btnPracticarIngles = view.findViewById<Button>(R.id.btnPracticarIngles)

        // Carga inicial por defecto
        lineChart?.setData(listOf(275f, 290f, 310f, 305f, 325f, 340f))

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val api = ApiClient.getApiService(requireContext())
                val historyResponse = api.getHistory()

                withContext(Dispatchers.Main) {
                    if (historyResponse.isSuccessful && !historyResponse.body()?.data.isNullOrEmpty()) {
                        val historyItems = historyResponse.body()!!.data!!
                        val scores = historyItems.mapNotNull { it.porcentaje?.toFloat() }.reversed()
                        if (scores.size >= 2) {
                            lineChart?.setData(scores)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        btnDeepAnalysis?.setOnClickListener {
            Toast.makeText(requireContext(), "Análisis pedagógico ATHENA sincronizado", Toast.LENGTH_SHORT).show()
        }

        btnPracticarIngles?.setOnClickListener {
            if (activity is MainActivity) {
                (activity as MainActivity).loadFragment(FragmentPracticas())
            }
        }

        return view
    }
}
