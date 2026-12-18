package br.gamepadpc;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

public class MainActivity extends Activity {

    static final int PORT = 7878;

    private GamepadView view;
    private GamepadServer server;
    private volatile boolean connected = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            updateStatus();
            handler.postDelayed(this, 3000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        view = new GamepadView(this);
        setContentView(view);
        hideBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        server = new GamepadServer(PORT, new GamepadServer.StatusListener() {
            @Override
            public void onStatus(boolean isConnected) {
                connected = isConnected;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        updateStatus();
                    }
                });
            }
        });
        view.setListener(new GamepadView.Listener() {
            @Override
            public void onState(int lx, int ly, int rx, int ry, int lt, int rt, int buttons) {
                if (server != null) {
                    server.setState(lx + " " + ly + " " + rx + " " + ry + " " + lt + " " + rt + " " + buttons);
                }
            }
        });
        server.start();
        handler.post(refresh);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
        view.setListener(null);
        if (server != null) {
            server.stop();
            server = null;
        }
        connected = false;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    private void hideBars() {
        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LOW_PROFILE);
    }

    private void updateStatus() {
        if (connected) {
            view.setStatus("Conectado ao PC", true);
        } else {
            view.setStatus("Aguardando PC  -  IP: " + localIps() + "  porta " + PORT, false);
        }
    }

    private String localIps() {
        StringBuilder sb = new StringBuilder();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!a.isLoopbackAddress() && a instanceof Inet4Address) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(a.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return sb.length() == 0 ? "sem rede" : sb.toString();
    }
}
