package com.omepikya.commandcenter;

import android.annotation.TargetApi;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Optional Android Quick Settings shortcut to open Focus Space directly.
 * The user adds or removes this tile from Android's Quick Settings editor.
 */
@TargetApi(Build.VERSION_CODES.N)
public class FocusQuickSettingsTile extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        refreshTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        Intent intent = new Intent(this, FocusActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivityAndCollapse(intent);
        refreshTile();
    }

    private void refreshTile() {
        Tile tile = getQsTile();
        if (tile == null) return;

        android.content.SharedPreferences prefs =
                getSharedPreferences("omepikya_focus", MODE_PRIVATE);
        boolean active = prefs.getBoolean("running", false)
                && prefs.getLong("end_at", 0L) > System.currentTimeMillis();

        tile.setLabel("Focus");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(active ? "Session active" : "Open Focus Space");
        }
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
