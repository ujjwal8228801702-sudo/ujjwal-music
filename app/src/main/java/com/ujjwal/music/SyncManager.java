package com.ujjwal.music;

import android.content.Context;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class SyncManager {
    public interface MessageListener { void onMessage(JSONObject message); }
    public interface ConnectCallback { void onResult(boolean connected); }

    private final Context context;
    private final MessageListener listener;
    private final ExecutorService io = Executors.newCachedThreadPool();
    private final List<PrintWriter> clients = Collections.synchronizedList(new ArrayList<>());
    private volatile ServerSocket server;
    private volatile Socket clientSocket;
    private volatile boolean host = false;
    private volatile boolean running = false;
    private volatile String lastMessage = null;

    public SyncManager(Context context, MessageListener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public boolean isHost() { return host; }

    public String startHost() {
        stop();
        try {
            server = new ServerSocket(8988);
            host = true;
            running = true;
            io.execute(() -> {
                while (running && server != null && !server.isClosed()) {
                    try {
                        Socket socket = server.accept();
                        socket.setKeepAlive(true);
                        PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
                        clients.add(writer);
                        String latest = lastMessage;
                        if (latest != null) writer.println(latest);
                        io.execute(() -> readMessages(socket));
                    } catch (IOException e) { if (running) e.printStackTrace(); }
                }
            });
            String ip = getLocalIpv4Address();
            if (ip == null || ip.equals("0.0.0.0")) {
                stop();
                return null;
            }
            return ip;
        } catch (Exception e) {
            stop();
            return null;
        }
    }

    private String getLocalIpv4Address() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                if (!network.isUp() || network.isLoopback()) continue;
                Enumeration<InetAddress> addresses = network.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()
                            && address.isSiteLocalAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public void join(String address, ConnectCallback callback) {
        io.execute(() -> {
            try {
                Socket socket = new Socket();
                socket.connect(new InetSocketAddress(address, 8988), 5000);
                socket.setKeepAlive(true);
                clientSocket = socket;
                host = false;
                running = true;
                if (callback != null) callback.onResult(true);
                readMessages(socket);
                return;
            } catch (Exception ignored) {
                running = false;
            }
            if (callback != null) callback.onResult(false);
        });
    }

    private void readMessages(Socket socket) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            String line;
            while (running && (line = reader.readLine()) != null) {
                try { listener.onMessage(new JSONObject(line)); } catch (Exception ignored) {}
            }
        } catch (IOException ignored) {
        } finally {
            if (socket == clientSocket) clientSocket = null;
        }
    }

    public void send(JSONObject message) {
        if (!host || !running) return;
        String data = message.toString();
        lastMessage = data;
        synchronized (clients) {
            Iterator<PrintWriter> it = clients.iterator();
            while (it.hasNext()) {
                PrintWriter writer = it.next();
                writer.println(data);
                if (writer.checkError()) it.remove();
            }
        }
    }

    public void stop() {
        running = false;
        host = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        try { if (clientSocket != null) clientSocket.close(); } catch (Exception ignored) {}
        server = null;
        clientSocket = null;
        clients.clear();
        lastMessage = null;
    }
}