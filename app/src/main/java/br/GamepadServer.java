package br.gamepadpc;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Servidor TCP no tablet. O PC conecta nele (por Wi-Fi ou por USB via "adb forward")
 * e recebe uma linha de texto com o estado do controle:
 *   "lx ly rx ry lt rt botoes\n"
 * Os botoes seguem a mascara do XInput (Xbox 360).
 */
public class GamepadServer {

    public interface StatusListener {
        void onStatus(boolean connected);
    }

    private final int port;
    private final StatusListener statusListener;
    private final Object lock = new Object();
    private volatile boolean running = false;
    private volatile ServerSocket server;
    private Thread thread;
    private String state = "0 0 0 0 0 0 0";
    private long version = 0;

    public GamepadServer(int port, StatusListener statusListener) {
        this.port = port;
        this.statusListener = statusListener;
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "gamepad-server");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        try {
            ServerSocket s = server;
            if (s != null) s.close();
        } catch (IOException ignored) {
        }
        if (thread != null) thread.interrupt();
    }

    public void setState(String s) {
        synchronized (lock) {
            state = s;
            version++;
            lock.notifyAll();
        }
    }

    private void loop() {
        while (running) {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(port));
                server = s;
                while (running) {
                    Socket client = s.accept();
                    serve(client);
                }
            } catch (IOException e) {
                // porta ocupada ou servidor fechado: tenta de novo
            } finally {
                try {
                    ServerSocket s = server;
                    if (s != null) s.close();
                } catch (IOException ignored) {
                }
            }
            if (running) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    private void serve(Socket client) {
        try {
            client.setTcpNoDelay(true);
            client.setKeepAlive(true);
            statusListener.onStatus(true);
            OutputStream out = client.getOutputStream();
            long sent = -1;
            while (running) {
                String s;
                synchronized (lock) {
                    if (version == sent) {
                        lock.wait(200); // sem mudanca: reenvia o estado como "batimento"
                    }
                    s = state;
                    sent = version;
                }
                out.write((s + "\n").getBytes("US-ASCII"));
                out.flush();
            }
        } catch (Exception ignored) {
            // PC desconectou ou app foi pausado
        } finally {
            try {
                client.close();
            } catch (IOException ignored) {
            }
            statusListener.onStatus(false);
        }
    }
}
