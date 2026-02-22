package com.example.gatecontroller;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

public class GateConnectionManager {

    private static final String TAG = "GateConnection";
    // Standard Serial Port Profile (SPP) UUID for Bluetooth Classic
    private static final UUID BT_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket socket;
    private OutputStream outputStream;
    private InputStream inputStream;
    private boolean isConnected = false;

    public GateConnectionManager() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    }

    /**
     * Connects to a Bluetooth device by MAC address.
     * Note: This method is blocking and should be called from a background thread.
     */
    public boolean connect(String address) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            return false;
        }

        try {
            BluetoothDevice device = bluetoothAdapter.getRemoteDevice(address);
            socket = device.createRfcommSocketToServiceRecord(BT_UUID);
            socket.connect();

            outputStream = socket.getOutputStream();
            inputStream = socket.getInputStream();
            isConnected = true;
            return true;

        } catch (IOException e) {
            Log.e(TAG, "Connection Failed", e);
            disconnect();
            return false;
        }
    }

    /**
     * Sends a string command to the device (e.g., "O", "S").
     */
    public void sendData(String data) {
        if (!isConnected || outputStream == null) return;
        try {
            outputStream.write(data.getBytes());
        } catch (IOException e) {
            Log.e(TAG, "Send Failed", e);
            disconnect();
        }
    }

    /**
     * Reads available data from the input stream.
     * Returns an empty string if no data is available.
     */
    public String readData() {
        if (!isConnected || inputStream == null) return "";

        try {
            if (inputStream.available() > 0) {
                byte[] buffer = new byte[1024];
                int bytes = inputStream.read(buffer);
                return new String(buffer, 0, bytes);
            }
        } catch (IOException e) {
            Log.e(TAG, "Read Failed", e);
            disconnect();
        }
        return "";
    }

    /**
     * Closes the connection and cleans up resources.
     */
    public void disconnect() {
        isConnected = false;
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException e) {
            Log.e(TAG, "Disconnect Error", e);
        }
    }

    public boolean isConnected() {
        return isConnected;
    }
}