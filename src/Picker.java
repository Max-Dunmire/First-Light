package org.firstlight.sunrise;

import android.app.AlertDialog;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Intent;
import android.os.*;
import android.widget.*;
import java.util.*;

final class Picker {
    private final Home home;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback callback;
    private AlertDialog dialog;

    Picker(Home home) { this.home = home; }

    void show() {
        String saved = Daily.prefs(home).getString("address", null);
        AlertDialog.Builder builder = new AlertDialog.Builder(home)
            .setTitle(saved == null ? "Find your lamp" : "Selected lamp · " + saved)
            .setMessage("Plug in your lamp and close MeRGBW. Scan nearby or enter its Bluetooth address. Selecting a new lamp turns off the schedule.")
            .setPositiveButton("Scan", (d, i) -> requestScan())
            .setNeutralButton("Enter address", (d, i) -> manual());
        if (saved != null) builder.setNegativeButton("Forget", (d, i) -> {
            home.stopService(new Intent(home, Lamp.class));
            Daily.prefs(home).edit().remove("address").putBoolean("riseEnabled",false).putBoolean("setEnabled",false)
                .putString("status", "Lamp forgotten").apply();
            Daily.schedule(home);
        });
        builder.show();
    }

    private void requestScan() {
        String permission = Build.VERSION.SDK_INT >= 31 ?
            "android.permission.BLUETOOTH_SCAN" : "android.permission.ACCESS_FINE_LOCATION";
        if (home.checkSelfPermission(permission) != 0)
            home.requestPermissions(new String[]{permission}, 2);
        else scan();
    }

    void manual() {
        EditText field = new EditText(home);
        field.setHint("AA:BB:CC:DD:EE:FF");
        field.setSingleLine();
        AlertDialog box = new AlertDialog.Builder(home).setTitle("Bluetooth address")
            .setView(field).setPositiveButton("Check lamp", null)
            .setNegativeButton("Cancel", null).show();
        box.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = field.getText().toString().trim().toUpperCase(Locale.ROOT);
            if (!BluetoothAdapter.checkBluetoothAddress(value)) {
                field.setError("Use six pairs of hexadecimal digits separated by colons");
                return;
            }
            box.dismiss();
            probe(value);
        });
    }

    private void probe(String address) {
        home.startForegroundService(new Intent(home, Lamp.class)
            .setAction("probe").putExtra("candidate", address));
    }

    void scan() {
        BluetoothAdapter adapter = home.getSystemService(BluetoothManager.class).getAdapter();
        if (adapter == null || (scanner = adapter.getBluetoothLeScanner()) == null) {
            Toast.makeText(home, "Turn on Bluetooth and try again", Toast.LENGTH_LONG).show();
            return;
        }
        List<String> addresses = new ArrayList<>();
        ArrayAdapter<String> rows = new ArrayAdapter<>(home, android.R.layout.simple_list_item_1);
        dialog = new AlertDialog.Builder(home).setTitle("Looking for lamps…")
            .setAdapter(rows, (d, index) -> {
                close();
                probe(addresses.get(index));
            }).setNegativeButton("Cancel", null)
            .setNeutralButton("Enter address", (d, i) -> manual()).create();
        dialog.setOnDismissListener(d -> close());
        dialog.show();
        callback = new ScanCallback() {
            public void onScanResult(int type, ScanResult result) {
                if (this != callback || result.getScanRecord() == null) return;
                String name = result.getScanRecord().getDeviceName();
                String address = result.getDevice().getAddress();
                if (!Plan.matches(name) || addresses.contains(address)) return;
                addresses.add(address);
                rows.add(name + "   " + address);
                dialog.setTitle("Choose your lamp");
            }
            public void onScanFailed(int code) {
                if (this == callback) end("Scan failed • Try again");
            }
        };
        scanner.startScan(callback);
        handler.postDelayed(() -> end(addresses.isEmpty() ?
            "No lamps found • Check power" : "Choose your lamp"), 12000);
    }

    private void end(String title) {
        dialog.setTitle(title);
        stop();
    }

    private void stop() {
        handler.removeCallbacksAndMessages(null);
        if (callback != null) {
            try { scanner.stopScan(callback); }
            catch (IllegalStateException | SecurityException ignored) {}
            callback = null;
        }
    }

    void close() {
        stop();
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }
}
