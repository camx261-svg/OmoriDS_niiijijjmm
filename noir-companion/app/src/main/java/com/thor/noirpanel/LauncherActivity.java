package com.thor.noirpanel;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.view.Display;

/** Puts the panel on the bottom screen (or on the only one there is). */
public final class LauncherActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        startActivity(new Intent(this, PanelActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeBasic().setLaunchDisplayId(bottomDisplay()).toBundle());
        finish();
    }

    private int bottomDisplay() {
        DisplayManager dm = getSystemService(DisplayManager.class);
        Display[] presentation = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
        if (presentation.length > 0) return presentation[0].getDisplayId();
        for (Display d : dm.getDisplays()) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY) return d.getDisplayId();
        }
        return Display.DEFAULT_DISPLAY;
    }
}
