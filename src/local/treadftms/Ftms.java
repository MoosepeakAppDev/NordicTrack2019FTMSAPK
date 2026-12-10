package local.treadftms;

import android.app.Notification;
import android.app.Service;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.ParcelUuid;
import android.os.SystemClock;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Read-only FTMS treadmill: reads iFit's log, never controls the machine. */
public class Ftms extends Service {
    static final String TAG = "TreadFTMS";
    static volatile String state = "starting", reading = "no data yet";
    private static final File DIR = new File("/sdcard/.wolflogs");

    private static UUID u(int id) { return UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", id)); }
    private static final UUID SERVICE = u(0x1826), FEATURE = u(0x2ACC), DATA = u(0x2ACD), CCCD = u(0x2902);

    private final Handler handler = new Handler();
    private final Set<BluetoothDevice> subscribers = new HashSet<BluetoothDevice>();
    private final Log2 parsed = new Log2();
    private BluetoothGattServer server;
    private BluetoothGattCharacteristic data;
    private BluetoothLeAdvertiser advertiser;
    private boolean withName = true;
    private File file;
    private long offset, last, idleMs;
    private double metres, seconds;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }

    @Override public void onCreate() {
        super.onCreate();
        startForeground(1, new Notification.Builder(this).setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Treadmill FTMS running").build());
        last = SystemClock.elapsedRealtime();
        handler.post(tick);
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            try { if (server == null) startBle(); } catch (Exception e) { say("Bluetooth error: " + e); }
            try { readLog(); } catch (Exception e) { Log.w(TAG, "log read: " + e); }
            publish();
            handler.postDelayed(this, 1000);
        }
    };

    private static void say(String s) { if (!s.equals(state)) Log.i(TAG, s); state = s; }

    private void startBle() {
        BluetoothManager m = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter a = m.getAdapter();
        if (a == null) { say("FAIL: no Bluetooth adapter"); return; }
        if (!a.isEnabled()) { say("turning Bluetooth on"); a.enable(); return; }
        advertiser = a.getBluetoothLeAdvertiser();
        if (advertiser == null) { say("FAIL: this console cannot advertise over Bluetooth LE"); return; }

        server = m.openGattServer(this, gatt);
        BluetoothGattService s = new BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        s.addCharacteristic(new BluetoothGattCharacteristic(FEATURE,
                BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ));
        data = new BluetoothGattCharacteristic(DATA, BluetoothGattCharacteristic.PROPERTY_NOTIFY, 0);
        data.addDescriptor(new BluetoothGattDescriptor(CCCD,
                BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE));
        s.addCharacteristic(data);
        server.addService(s);
        say("starting Bluetooth");
    }

    private void advertise() {
        AdvertiseSettings set = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true).setTimeout(0).build();
        AdvertiseData ad = new AdvertiseData.Builder()
                .addServiceUuid(new ParcelUuid(SERVICE))
                .addServiceData(new ParcelUuid(SERVICE), new byte[]{1, 1, 0}) // available, treadmill
                .build();
        AdvertiseData scan = new AdvertiseData.Builder().setIncludeDeviceName(withName).build();
        advertiser.startAdvertising(set, ad, scan, callback);
    }

    private final AdvertiseCallback callback = new AdvertiseCallback() {
        @Override public void onStartSuccess(AdvertiseSettings s) {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            say("OK: advertising as " + (withName ? a.getName() : "unnamed FTMS treadmill"));
        }
        @Override public void onStartFailure(int code) {
            if (code == ADVERTISE_FAILED_DATA_TOO_LARGE && withName) { withName = false; advertise(); }
            else say("FAIL: advertising error " + code);
        }
    };

    private final BluetoothGattServerCallback gatt = new BluetoothGattServerCallback() {
        @Override public void onServiceAdded(int status, BluetoothGattService s) {
            handler.post(new Runnable() { public void run() { advertise(); } });
        }
        @Override public void onConnectionStateChange(final BluetoothDevice d, int status, int newState) {
            Log.i(TAG, "connection " + newState);
            if (newState != BluetoothProfile.STATE_CONNECTED)
                handler.post(new Runnable() { public void run() { subscribers.remove(d); } });
        }
        @Override public void onCharacteristicReadRequest(BluetoothDevice d, int id, int off, BluetoothGattCharacteristic c) {
            // total distance, inclination, elapsed time; no control targets
            byte[] v = {0x0C, 0x10, 0, 0, 0, 0, 0, 0};
            reply(d, id, off, v);
        }
        @Override public void onDescriptorReadRequest(BluetoothDevice d, int id, int off, BluetoothGattDescriptor desc) {
            reply(d, id, off, new byte[]{(byte) (subscribers.contains(d) ? 1 : 0), 0});
        }
        @Override public void onDescriptorWriteRequest(final BluetoothDevice d, int id, BluetoothGattDescriptor desc,
                boolean prepared, boolean needsReply, int off, final byte[] value) {
            handler.post(new Runnable() { public void run() {
                if (value.length > 0 && value[0] != 0) subscribers.add(d); else subscribers.remove(d);
                Log.i(TAG, "subscribers " + subscribers.size());
            } });
            if (needsReply) server.sendResponse(d, id, BluetoothGatt.GATT_SUCCESS, off, value);
        }
        private void reply(BluetoothDevice d, int id, int off, byte[] v) {
            byte[] out = new byte[Math.max(0, v.length - off)];
            System.arraycopy(v, v.length - out.length, out, 0, out.length);
            server.sendResponse(d, id, BluetoothGatt.GATT_SUCCESS, off, out);
        }
    };

    private void readLog() throws Exception {
        File newest = null;
        File[] all = DIR.listFiles();
        if (all == null) { reading = "cannot read iFit log folder"; return; }
        for (File f : all)
            if (f.getName().startsWith("FitPro_") && (newest == null || f.lastModified() > newest.lastModified())) newest = f;
        if (newest == null) { reading = "no iFit log file yet"; return; }
        if (!newest.equals(file) || newest.length() < offset) { file = newest; offset = 0; }
        RandomAccessFile r = new RandomAccessFile(file, "r");
        try {
            long len = r.length();
            if (len <= offset) return;
            byte[] b = new byte[(int) Math.min(len - offset, 2000000)];
            r.seek(len - b.length);
            r.readFully(b);
            // only consume complete lines
            int end = b.length;
            while (end > 0 && b[end - 1] != '\n') end--;
            for (String line : new String(b, 0, end, "ISO-8859-1").split("\n")) parsed.line(line);
            offset = len - (b.length - end);
        } finally { r.close(); }
    }

    private static void le(ByteArrayOutputStream o, long v, int bytes) {
        for (int i = 0; i < bytes; i++) o.write((int) (v >> (8 * i)) & 0xff);
    }

    private void publish() {
        long now = SystemClock.elapsedRealtime(), dt = now - last;
        last = now;
        if (parsed.kph > 0) {
            if (idleMs > 300000) { metres = 0; seconds = 0; } // new run after 5 idle minutes
            idleMs = 0;
            metres += parsed.kph / 3.6 * dt / 1000.0;
            seconds += dt / 1000.0;
        } else idleMs += dt;
        double mph = parsed.kph / 1.609344;
        long perMile = mph > 0 ? Math.round(3600 / mph) : 0;
        String pace = mph > 0 ? String.format("%d:%02d /mi", perMile / 60, perMile % 60) : "--:-- /mi";
        reading = String.format("%.1f mph\nPace %s\nIncline %.1f %%\nDistance %.2f mi\nTime %d:%02d",
                mph, pace, parsed.grade, metres / 1609.344, (long) seconds / 60, (long) seconds % 60);
        if (server == null || subscribers.isEmpty()) return;

        ByteArrayOutputStream o = new ByteArrayOutputStream();
        le(o, 0x040C, 2);                                      // distance, incline, elapsed time
        le(o, Math.round(parsed.kph * 100), 2);
        le(o, (long) metres, 3);
        le(o, Math.round(parsed.grade * 10), 2);
        le(o, Math.round(Math.toDegrees(Math.atan(parsed.grade / 100)) * 10), 2);
        le(o, (long) seconds, 2);
        data.setValue(o.toByteArray());
        for (BluetoothDevice d : subscribers) server.notifyCharacteristicChanged(d, data, false);
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (advertiser != null) advertiser.stopAdvertising(callback);
        if (server != null) server.close();
    }
}
