package com.example.gatecontroller;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.RelativeLayout;
import android.widget.TextView;
// Toast was removed from usage, but kept import just in case you need it later
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    // --- Configurations ---
    private static final UUID BT_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final String TARGET_DEVICE_NAME = "YINON";

    // --- Variables ---
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket btSocket = null;
    private OutputStream outStream = null;
    private InputStream inStream = null;
    private static final int PERMISSION_REQUEST_CODE = 1;
    private boolean isConnected = false;

    // --- UI Elements ---
    private TextView lblStatus;
    private View viewStatusDot;
    private ImageButton btnConnect;
    private Button btnOpen, btnClose, btnStop, btnReset;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Link to UI elements
        lblStatus = findViewById(R.id.lblStatus);
        viewStatusDot = findViewById(R.id.viewStatusDot);
        btnConnect = findViewById(R.id.btnConnect);
        btnOpen = findViewById(R.id.btnOpen);
        btnClose = findViewById(R.id.btnClose);
        btnStop = findViewById(R.id.btnStop);
        btnReset = findViewById(R.id.btnReset);

        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        // Check permissions on start
        checkPermissions();

        // Connect button listener
        btnConnect.setOnClickListener(v -> {
            // Check connection status FIRST
            if (!isConnected) {
                // Only trigger ripple animation if NOT connected
                triggerSingleRipple(btnConnect);
                new Handler().postDelayed(() -> triggerSingleRipple(btnConnect), 300);
                new Handler().postDelayed(() -> triggerSingleRipple(btnConnect), 600);

                // Attempt to connect
                connectToDevice();
            }
            // Else block removed: No Toast message if already connected
        });

        // Action Buttons
        btnOpen.setOnClickListener(v -> sendData("O"));
        btnClose.setOnClickListener(v -> sendData("C"));
        btnStop.setOnClickListener(v -> sendData("S"));
        btnReset.setOnClickListener(v -> sendData("R"));
    }

    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, PERMISSION_REQUEST_CODE);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, PERMISSION_REQUEST_CODE);
            }
        }
    }

    private void connectToDevice() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return;
        }

        lblStatus.setText("CONNECTING...");
        lblStatus.setTextColor(getResources().getColor(android.R.color.darker_gray));

        new Thread(() -> {
            BluetoothDevice targetDevice = null;
            try {
                Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();
                if (pairedDevices.size() > 0) {
                    for (BluetoothDevice device : pairedDevices) {
                        if (device.getName().equals(TARGET_DEVICE_NAME)) {
                            targetDevice = device;
                            break;
                        }
                    }
                }

                if (targetDevice == null) {
                    handleConnectionFailure();
                    return;
                }

                btSocket = targetDevice.createRfcommSocketToServiceRecord(BT_UUID);
                btSocket.connect();
                outStream = btSocket.getOutputStream();
                inStream = btSocket.getInputStream();
                isConnected = true;

                runOnUiThread(() -> {
                    lblStatus.setText("CONNECTED");
                    lblStatus.setTextColor(getResources().getColor(android.R.color.holo_green_light));
                    viewStatusDot.setBackgroundResource(R.drawable.dot_green);
                    // Toast removed: Clean UI
                });

                // Start listening for disconnections
                startListeningForDisconnect();

            } catch (IOException e) {
                handleConnectionFailure();
            }
        }).start();
    }

    private void startListeningForDisconnect() {
        new Thread(() -> {
            byte[] buffer = new byte[1024];
            while (isConnected) {
                try {
                    // This blocks until data is received or connection is lost
                    int bytes = inStream.read(buffer);
                    if (bytes == -1) {
                        throw new IOException("Disconnected");
                    }
                } catch (IOException e) {
                    handleConnectionFailure();
                    break;
                }
            }
        }).start();
    }

    private void handleConnectionFailure() {
        isConnected = false;
        try {
            if (btSocket != null) btSocket.close();
        } catch (IOException closeException) {}

        runOnUiThread(() -> {
            lblStatus.setText("CONNECTION FAILED");
            lblStatus.setTextColor(getResources().getColor(android.R.color.holo_red_light));
            viewStatusDot.setBackgroundResource(R.drawable.dot_red);

            // Timer to reset status text after 2 seconds
            new Handler().postDelayed(() -> {
                if (!isConnected) {
                    lblStatus.setText("DISCONNECTED");
                    lblStatus.setTextColor(android.graphics.Color.parseColor("#B0C4DE"));
                }
            }, 2000);
        });
    }

    private void sendData(String message) {
        if (btSocket != null && outStream != null && isConnected) {
            try {
                outStream.write(message.getBytes());
            } catch (IOException e) {
                handleConnectionFailure();
            }
        }
        // Else block removed: No Toast if not connected (silently ignored)
    }

    // --- Sonar/Ripple Animation Function (Ultimate Fix) ---
    private void triggerSingleRipple(final View targetView) {
        // Validation check
        if (!(targetView.getParent() instanceof ViewGroup)) {
            return;
        }

        final ViewGroup directParent = (ViewGroup) targetView.getParent();

        // Recursively disable clipping on ALL ancestors
        View currentAncestor = directParent;
        while (currentAncestor instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) currentAncestor;
            vg.setClipChildren(false);
            vg.setClipToPadding(false);

            if (currentAncestor.getParent() instanceof View) {
                currentAncestor = (View) currentAncestor.getParent();
            } else {
                break;
            }
        }

        final View rippleView = new View(this);
        rippleView.setBackgroundResource(R.drawable.shape_ripple_circle);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                targetView.getWidth(),
                targetView.getHeight()
        );

        params.addRule(RelativeLayout.ALIGN_TOP, targetView.getId());
        params.addRule(RelativeLayout.ALIGN_LEFT, targetView.getId());

        directParent.addView(rippleView, 0, params);

        rippleView.animate()
                .scaleX(4.0f)
                .scaleY(4.0f)
                .alpha(0f)
                .setDuration(1000)
                .withEndAction(() -> {
                    directParent.removeView(rippleView);
                })
                .start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}