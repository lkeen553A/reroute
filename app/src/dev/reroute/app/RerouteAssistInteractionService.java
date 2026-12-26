package dev.reroute.app;

import android.service.voice.VoiceInteractionService;

/**
 * System Digital Assistant (VoiceInteractionService) integration.
 * When the user selects "Reroute" as the default assistant in Android
 * settings, holding the system navigation pill / Home button invokes
 * RerouteAssistSession -> unified Circle to Search entry point.
 *
 * Note: On Chinese OriginOS ROMs where Google must remain the default assistant
 * for native Google Circle to Search & Gemini FloatyActivity, use the built-in
 * TYPE_ACCESSIBILITY_OVERLAY bottom pill mode alongside Google.
 */
public class RerouteAssistInteractionService extends VoiceInteractionService {

    @Override
    public void onReady() {
        super.onReady();
    }
}
