package com.HojuNK.essent_all

import android.app.Activity
import android.os.Bundle
import android.util.Log

class HeadsetAssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("HeadsetAssistActivity", "VOICE_COMMAND intent received from headset!")
        EssentialKeyService.triggerHeadsetAssistAction(this)
        finish()
    }
}
