package in.techgium.drive;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.os.SystemClock;
import java.util.Arrays;
import java.util.HashSet;

/** Android 12+ BLE central. Event callbacks from older connections are ignored. */
@SuppressLint("MissingPermission")
@SuppressWarnings("deprecation")
final class Radio {
    interface Listener { void changed(); }
    private final Context context;
    private final Listener view;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback scan;
    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic control;
    private boolean subscribed;
    private final HashSet<BluetoothDevice> skipped = new HashSet<>();
    private boolean legacyPending;
    boolean legacy;
    private long lastRedraw;
    private long deadline;
    private int epoch;
    String message = "Turn on Bluetooth to connect.";
    V2V pair=new V2V();
    DriveSession session = new DriveSession();

    Radio(Context context, Listener view) {
        this.context = context;
        this.view = view;
    }
    static long now() { return SystemClock.elapsedRealtime(); }
    boolean active() { return scan != null || gatt != null; }

    void start() {
        if (active()) return;
        skipped.clear();
        search();
    }
    private void search() {
        legacyPending = false;
        final int attempt = ++epoch;
        try {
            BluetoothManager mgr = context.getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = mgr == null ? null : mgr.getAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                close("Turn on Bluetooth, then tap Connect.");
                return;
            }
            scanner = adapter.getBluetoothLeScanner();
            if (scanner == null) { close("Bluetooth scanner unavailable."); return; }
            scan = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult result) {
                    ui.post(() -> {
                        if (attempt != epoch || scan != this || skipped.contains(result.getDevice())) return;
                        ScanRecord record=result.getScanRecord();
                        if (record==null || record.getServiceUuids()==null) return;
                        if (record.getServiceUuids().contains(new ParcelUuid(BoardLink.SERVICE))) {
                            connect(result.getDevice());
                        } else if (!legacyPending && record.getServiceUuids().contains(new ParcelUuid(Protocol.SERVICE))) {
                            // Prefer a dedicated board. Only probe an older, shared service after a short wait.
                            legacyPending=true;
                            ui.postDelayed(()->{
                                if (attempt==epoch && scan==this) connect(result.getDevice());
                            },1200);
                        }
                    });
                }
                @Override public void onScanFailed(int code) {
                    ui.post(() -> {
                        if (attempt == epoch && scan == this) close("Scan failed. Retry in 30 seconds.");
                    });
                }
            };
            ScanFilter exact = new ScanFilter.Builder().setServiceUuid(new ParcelUuid(BoardLink.SERVICE)).build();
            ScanFilter filter = new ScanFilter.Builder().setServiceUuid(new ParcelUuid(Protocol.SERVICE)).build();
            ScanSettings settings = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
            deadline = now()+12000;
            message = skipped.isEmpty()?"Searching for "+Board.MODEL+"…":"Skipped another board. Looking for "+Board.MODEL+"…";
            scanner.startScan(Arrays.asList(exact,filter), settings, scan);
            view.changed();
            ui.post(ticker);
        } catch (RuntimeException e) { close("Check Bluetooth and Nearby devices access."); }
    }

    private void stopScan() {
        ScanCallback old = scan;
        scan = null;
        try { if (old != null && scanner != null) scanner.stopScan(old); }
        catch (RuntimeException ignored) {}
        scanner = null;
    }
    private void connect(BluetoothDevice device) {
        stopScan();
        try {
            message = "Checking "+Board.MODEL+"…";
            deadline = now()+12000;
            gatt = device.connectGatt(context,false,callbacks,BluetoothDevice.TRANSPORT_LE);
            if (gatt == null) { close("Connection failed. Retry."); return; }
            view.changed();
        } catch (RuntimeException e) { close("Cannot connect. Check Bluetooth access."); }
    }

    private void event(BluetoothGatt source, Runnable action) {
        ui.post(() -> {
            if (source != gatt) return;
            try { action.run(); }
            catch (RuntimeException e) { close("Check the matching BLE sketch and reconnect."); }
        });
    }
    private final BluetoothGattCallback callbacks = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g,int status,int state) {
            event(g, () -> {
                if (status != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                    close("Connection lost. Tap Connect to retry.");
                } else if (state == BluetoothProfile.STATE_CONNECTED && !g.discoverServices()) {
                    close("Could not read Bluetooth services.");
                }
            });
        }
        @Override public void onServicesDiscovered(BluetoothGatt g,int status) {
            event(g, () -> {
                BluetoothGattService service = g.getService(BoardLink.SERVICE);
                legacy = service == null;
                if (legacy) service = g.getService(Protocol.SERVICE);
                if (status != BluetoothGatt.GATT_SUCCESS || service == null) {
                    close("Upload the matching BLE sketch."); return;
                }
                control = service.getCharacteristic(Protocol.COMMAND);
                BluetoothGattCharacteristic info = service.getCharacteristic(Protocol.REPORT);
                if (info == null || control == null || !g.setCharacteristicNotification(info,true)) {
                    close("No telemetry channel. Reconnect."); return;
                }
                BluetoothGattDescriptor cccd = info.getDescriptor(Protocol.CCCD);
                if (cccd == null || !cccd.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    || !g.writeDescriptor(cccd)) {
                    close("Cannot enable telemetry. Reconnect."); return;
                }
                message = "Checking the stop signal…";
                view.changed();
            });
        }
        @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int status) {
            event(g, () -> {
                if (status != BluetoothGatt.GATT_SUCCESS) { close("Telemetry unavailable. Reconnect."); return; }
                subscribed = true;
                try { g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH); } catch(RuntimeException ignored) { /* keep negotiated interval */ }
                deadline = now()+4000;
            });
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            byte[] value=c.getValue();
            if (value!=null) data(g,c,value.clone());
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            data(g,c,value.clone());
        }
        private void data(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            event(g, () -> {
                if (!subscribed || !Protocol.REPORT.equals(c.getUuid())) return;
                if (value.length==20 && value[0]==0x21) {
                    close("Use the matching EtaDrive 7 firmware for this board."); return;
                }
                // Do not arm the session, send any control packet or record readings until
                // the advertised board type is confirmed by its status packet.
                if (value.length!=20) {close("Invalid report. Check firmware.");return;}
                if (value[0]==0x22 && !BoardLink.matches(value)) {
                    if (session.report==null && legacy && skipped.size()<2) {
                        skipped.add(g.getDevice());
                        close("Skipping another EtaDrive board.");
                        search();
                    } else {
                        close("Wrong board. Use the app for your ESP32 model.");
                    }
                    return;
                }
                if (session.report==null && !BoardLink.matches(value)) return;
                long at=now();
                if(value[0]==64||value[0]==65||value[0]==66){pair.accept(value,at);if(value[0]==64){lastRedraw=at;view.changed();}return;}
                session.accept(value, at);
                if(session.live(at)) {
                    session.lastKind=value[0];
                    session.lastSampleUtc=System.currentTimeMillis();
                    if (value[0]==0x22) session.trend.add(session,at);
                    session.readingNo++;
                }
                pump();
                if(value[0]!=0x32){lastRedraw=at;view.changed();}
            });
        }
        @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int status) {
            event(g, () -> {
                if (status != BluetoothGatt.GATT_SUCCESS) { close("Command failed. Reconnect."); return; }
                session.completed();
                pump();
            });
        }
    };

    private void write(byte[] packet) {
        control.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        if (!control.setValue(packet) || !gatt.writeCharacteristic(control))
            throw new IllegalStateException("Bluetooth write failed");
    }
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!active()) return;
            if (session.report == null && now() >= deadline) {
                close(scan != null ? (Board.MODEL+" not found. Check power and the BLE sketch.") :
                    "Connection timed out. Check the ESP32.");
                return;
            }
            pump();
            if (session.report!=null && now()-lastRedraw>=200) {
                lastRedraw=now();
                view.changed();
            }
            if (active()) ui.postDelayed(this, 25);
        }
    };
    void pump() {
        if (!subscribed || gatt == null) return;
        try {
            char before = session.held;
            byte[] p = session.poll(now());
            if (p != null) write(p);
            if (before != session.held) view.changed();
        } catch (RuntimeException e) {
            close("Signal interrupted. Reconnect and press again.");
        }
    }
    void close(String why) {
        pair=new V2V();
        ++epoch;
        ui.removeCallbacks(ticker);
        stopScan();
        if (gatt != null) {
            try {
                session.stop();
                byte[] stop = session.poll(now());
                if (stop != null && control != null) write(stop);
            } catch (RuntimeException ignored) {}
            final BluetoothGatt old = gatt;
            gatt = null;
            try { old.disconnect(); } catch (RuntimeException ignored) {}
            try { old.close(); } catch (RuntimeException ignored) {}
        }
        legacy = false;
        control = null;
        subscribed = false;
        session = new DriveSession();
        message = why;
        view.changed();
    }
}
