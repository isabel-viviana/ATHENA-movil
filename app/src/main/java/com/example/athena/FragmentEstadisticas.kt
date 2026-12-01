package com.example.athena

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.util.StatsUiController

class FragmentEstadisticas : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.activity_estadisticas, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        StatsUiController(
            context = requireContext(),
            rootView = view,
            scope = viewLifecycleOwner.lifecycleScope,
            onOpenPracticasGeneral = {
                (activity as? MainActivity)?.selectFragment(FragmentPracticas())
            }
        ).init()
    }
}
