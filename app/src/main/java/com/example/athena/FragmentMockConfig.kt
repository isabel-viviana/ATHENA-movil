package com.example.athena

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.athena.util.MockConfigUiController

class FragmentMockConfig : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.activity_mock_config, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        MockConfigUiController(
            context = requireContext(),
            rootView = view,
            scope = viewLifecycleOwner.lifecycleScope,
            onCancel = {
                if (activity is MainActivity) {
                    (activity as MainActivity).selectFragment(FragmentSimulacros())
                }
            },
            onLaunched = {
                if (activity is MainActivity) {
                    (activity as MainActivity).selectFragment(FragmentSimulacros())
                }
            }
        ).init()
    }
}
