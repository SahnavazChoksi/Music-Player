package com.justjhoom.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(JJMediaPlugin.class);
        super.onCreate(savedInstanceState);
        // Serve phone songs to the web view with seeking support, and let playback continue without extra taps.
        bridge.setWebViewClient(new JJWebViewClient(bridge));
        bridge.getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false);
        // Back goes to the previous screen (or closes a dialog); on the first screen it sends the app
        // to the background so the music keeps playing.
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (bridge.getWebView().canGoBack()) bridge.getWebView().goBack();
                else moveTaskToBack(true);
            }
        });
    }
}
