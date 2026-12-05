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
    }
}
