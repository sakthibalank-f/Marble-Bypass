package in.sakthi.marblebypass;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

public final class BypassTile extends TileService {
    private boolean listening;
    private boolean working, checking, tapPending;
    private void show(int mode, String detail) {
        if (!listening) return;
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(mode == Policy.BYPASS ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("Bypass charging");
        tile.setSubtitle(detail);
        tile.setStateDescription(detail);
        tile.updateTile();
    }
    @Override public void onStartListening() {
        super.onStartListening();
        listening = true;
        if (working) return;
        if (!Controller.ready(this)) show(-1,"Set up in app");
        else if (isLocked()) show(-1,"Unlock to check");
        else act(Controller.Action.CHECK);
    }
    @Override public void onStopListening() {
        listening = false;
        tapPending = false;
        super.onStopListening();
    }
    @Override public void onClick() {
        super.onClick();
        if (working) {
            if (checking && !isLocked()) tapPending = true;
            return;
        }
        if (!Controller.ready(this)) {
            Toast.makeText(this, "Open Marble Bypass and check access first.", Toast.LENGTH_LONG).show();
            return;
        }
        if (isLocked()) unlockAndRun(() -> act(Controller.Action.TOGGLE));
        else act(Controller.Action.TOGGLE);
    }
    private void act(Controller.Action action) {
        if (working) return;
        working = true;
        checking = action == Controller.Action.CHECK;
        show(-1, action == Controller.Action.CHECK ? "Checking…" : "Switching…");
        Controller.run(this, action, r -> {
            working = false;
            checking = false;
            if (tapPending) {
                tapPending = false;
                if (listening && !isLocked() && r.mode != Policy.UNKNOWN) {
                    act(Controller.Action.TOGGLE);
                    return;
                }
            }
            show(r.mode, r.mode == 2 ? "Bypass requested" : r.mode == 0 ? "Off" : "Unknown · check app");
            if (action == Controller.Action.TOGGLE) {
                String info = r.mode == 2 ? "Bypass requested" : r.mode == 0 ? "Bypass off" : r.message;
                Toast.makeText(getApplicationContext(), info, Toast.LENGTH_LONG).show();
            }
        });
    }
}
