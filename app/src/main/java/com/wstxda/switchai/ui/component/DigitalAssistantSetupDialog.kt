package com.wstxda.switchai.ui.component

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceFragmentCompat
import com.wstxda.switchai.R
import com.wstxda.switchai.databinding.DialogAssistantSetupBinding
import com.wstxda.switchai.preference.DigitalAssistantPreference
import com.wstxda.switchai.utils.Constants

class DigitalAssistantSetupDialog : BaseDialog<DialogAssistantSetupBinding>() {

    companion object {
        /** Sent to the fragment manager the dialog is shown in when the user confirms. */
        const val REQUEST_OPEN_SETTINGS = "digital_assistant_setup_open_settings"

        fun show(fragmentManager: FragmentManager) {
            DigitalAssistantSetupDialog().showSafely(
                fragmentManager, Constants.DIGITAL_ASSISTANT_DIALOG
            )
        }
    }

    override fun inflateBinding(inflater: LayoutInflater) =
        DialogAssistantSetupBinding.inflate(inflater)

    override fun onSetupDialog(savedInstanceState: Bundle?) {
        binding.apply {
            dialogIcon.setImageResource(R.mipmap.ic_launcher)
            dialogTitle.text = getString(R.string.digital_assistant_setup_title)
            dialogMessage.text = getString(R.string.digital_assistant_setup_message)
            dialogButtonPositive.text = getString(R.string.digital_assistant_setup_button)
            dialogButtonNegative.text = getString(android.R.string.cancel)

            dialogButtonPositive.setOnClickListener { onPositiveClicked() }
            dialogButtonNegative.setOnClickListener { dismiss() }
        }
    }

    private fun onPositiveClicked() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            (parentFragment as? PreferenceFragmentCompat)?.let {
                DigitalAssistantPreference(it).setDigitalAssistSetupStatus(true)
            }
        }
        // The host opens the settings: its launcher survives a rotation, a reference kept here doesn't.
        parentFragmentManager.setFragmentResult(REQUEST_OPEN_SETTINGS, Bundle.EMPTY)
        dismiss()
    }
}