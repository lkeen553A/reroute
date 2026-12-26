package dev.reroute.pack;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Minimal launcher activity for bundled Reroute icon packs. */
public final class OpenPack extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intent open = new Intent();
            open.setClassName("dev.reroute.app", "dev.reroute.app.PersonalizationActivity");
            open.putExtra("studio_pack", getPackageName());
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(open);
        } catch (Throwable ignored) {
            Toast.makeText(this, "Select this icon pack in your launcher's icon settings", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
