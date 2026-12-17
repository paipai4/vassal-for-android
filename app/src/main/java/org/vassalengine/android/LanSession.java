package org.vassalengine.android;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Simple LAN multiplayer session for the native Android player.
 * One device hosts a TCP room (default port 5050); clients join by IP:port.
 * Game state snapshots (same JSON as local autosave) are gzip+base64 framed;
 * host relays state and chat between all connected peers.
 */
public final class LanSession {
    public static final int DEFAULT_PORT = 5050;
    private static final String TAG = "VassalLan";

    public interface Listener {
        void onState(String json);
        void onChat(String from, String text);
        void onStatus(String message, boolean connected);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Peer> peers = new CopyOnWriteArrayList<>();
    private volatile boolean running;
    private volatile boolean host;
    private ServerSocket server;
    private Peer clientPeer;
    private Thread acceptThread;
    private String moduleKey = "";
    private String playerName = "";
    private String side = "";
    private String hostAddr = "";
    private int port = DEFAULT_PORT;
    private Listener listener;
    private volatile String lastStateEncoded;

    private static String b64(String s) {
        return Base64.encodeToString((s == null ? "" : s).getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private static String unb64(String s) {
        try {
            return new String(Base64.decode(s, Base64.NO_WRAP), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    public static String encodeState(String json) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
                gz.write((json == null ? "" : json).getBytes(StandardCharsets.UTF_8));
            }
            return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable t) {
            return b64(json);
        }
    }

    public static String decodeState(String text) {
        try {
            byte[] raw = Base64.decode(text, Base64.NO_WRAP);
            try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(raw))) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = gz.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                return new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            return unb64(text);
        }
    }

    public static List<String> localIps() {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress()) {
                        out.add(addr.getHostAddress());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private class Peer {
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        volatile String name = "";

        Peer(Socket s) throws Exception {
            socket = s;
            socket.setTcpNoDelay(true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)), true);
        }

        synchronized void send(String line) {
            try {
                if (!socket.isClosed()) {
                    out.println(line);
                    out.flush();
                }
            } catch (Throwable t) {
                Log.w(TAG, "send failed", t);
            }
        }

        void close() {
            try {
                socket.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public void host(int port, String moduleKey, String playerName, String side, Listener l) {
        closeInternal(false);
        this.host = true;
        this.port = port <= 0 ? DEFAULT_PORT : port;
        this.moduleKey = moduleKey == null ? "" : moduleKey;
        this.playerName = playerName == null ? "" : playerName;
        this.side = side == null ? "" : side;
        this.listener = l;
        try {
            server = new ServerSocket();
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(this.port));
        } catch (Throwable t) {
            running = false;
            status("创建房间失败：" + t.getMessage(), false);
            return;
        }
        running = true;
        status("房间已创建，监听端口 " + this.port, true);
        acceptThread = new Thread(() -> {
            while (running) {
                try {
                    final Socket s = server.accept();
                    final Peer p = new Peer(s);
                    peers.add(p);
                    startReader(p);
                } catch (Throwable t) {
                    if (running) {
                        Log.w(TAG, "accept failed", t);
                    }
                    break;
                }
            }
        }, "lan-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    public void join(final String hostAddr, final int port, final String moduleKey,
                     final String playerName, final String side, final Listener l) {
        closeInternal(false);
        this.host = false;
        this.hostAddr = hostAddr == null ? "" : hostAddr.trim();
        this.port = port <= 0 ? DEFAULT_PORT : port;
        this.moduleKey = moduleKey == null ? "" : moduleKey;
        this.playerName = playerName == null ? "" : playerName;
        this.side = side == null ? "" : side;
        this.listener = l;
        running = true;
        new Thread(() -> {
            try {
                Socket s = new Socket();
                s.connect(new InetSocketAddress(this.hostAddr, this.port), 6000);
                final Peer p = new Peer(s);
                clientPeer = p;
                startReader(p);
                p.send("HELLO|" + b64(this.playerName) + "|" + b64(this.side) + "|" + b64(this.moduleKey));
                status("已连接主机 " + this.hostAddr + ":" + this.port, true);
            } catch (Throwable t) {
                running = false;
                status("连接失败：" + t.getMessage(), false);
            }
        }, "lan-connect").start();
    }

    private void startReader(final Peer p) {
        Thread th = new Thread(() -> {
            try {
                String line;
                while (running && (line = p.in.readLine()) != null) {
                    if (line.isEmpty()) {
                        continue;
                    }
                    try {
                        handleLine(p, line);
                    } catch (Throwable t) {
                        Log.w(TAG, "handle line failed", t);
                    }
                }
            } catch (Throwable ignored) {
            }
            onPeerClosed(p);
        }, "lan-reader");
        th.setDaemon(true);
        th.start();
    }

    private void onPeerClosed(Peer p) {
        if (host) {
            peers.remove(p);
            p.close();
            if (running) {
                final String nm = p.name == null || p.name.isEmpty() ? "玩家" : p.name;
                deliverChat("系统", nm + " 离开了房间");
                broadcast("CHAT|" + b64("系统") + "|" + b64(nm + " 离开了房间"), null);
                status(getStatusText(), true);
            }
        } else if (p == clientPeer) {
            boolean wasRunning = running;
            running = false;
            closeInternal(false);
            if (wasRunning) {
                status("与主机断开连接", false);
            }
        }
    }

    public boolean isConnected() {
        return running && (host || (clientPeer != null && !clientPeer.socket.isClosed()));
    }

    public boolean isHost() {
        return host;
    }

    public String getStatusText() {
        if (!isConnected()) {
            return "未联机";
        }
        if (host) {
            int n = peers.size() + 1;
            return "主机 · 端口 " + port + " · " + n + " 人";
        }
        return "客户端 · " + hostAddr + ":" + port;
    }

    public void sendState(String json) {
        if (!isConnected() || json == null || json.isEmpty()) {
            return;
        }
        String enc = encodeState(json);
        lastStateEncoded = enc;
        String line = "STATE|" + enc;
        if (host) {
            broadcast(line, null);
        } else if (clientPeer != null) {
            clientPeer.send(line);
        }
    }

    public void sendChat(String text) {
        if (!isConnected() || text == null) {
            return;
        }
        String line = "CHAT|" + b64(playerName) + "|" + b64(text);
        if (host) {
            broadcast(line, null);
        } else if (clientPeer != null) {
            clientPeer.send(line);
        }
    }

    private void broadcast(String line, Peer except) {
        for (Peer peer : peers) {
            if (peer != except) {
                peer.send(line);
            }
        }
    }

    private void deliverChat(final String from, final String text) {
        final Listener l = listener;
        if (l != null) {
            main.post(() -> l.onChat(from, text));
        }
    }

    private void deliverState(String payload) {
        final String json = decodeState(payload);
        final Listener l = listener;
        if (l != null) {
            main.post(() -> l.onState(json));
        }
    }

    private void status(final String message, final boolean connected) {
        final Listener l = listener;
        if (l != null) {
            main.post(() -> l.onStatus(message, connected));
        }
    }

    public void close() {
        closeInternal(true);
    }

    private void closeInternal(boolean notify) {
        boolean wasRunning = running;
        running = false;
        try {
            if (server != null) {
                server.close();
            }
        } catch (Throwable ignored) {
        }
        server = null;
        for (Peer p : peers) {
            p.close();
        }
        peers.clear();
        if (clientPeer != null) {
            clientPeer.close();
            clientPeer = null;
        }
        host = false;
        lastStateEncoded = null;
        if (notify && wasRunning) {
            status("已断开联机", false);
        }
    }

    private void handleLine(Peer peer, String line) {
        if (line.startsWith("HELLO|") && host) {
            String[] p = line.split(java.util.regex.Pattern.quote("|"), -1);
            String name = p.length > 1 ? unb64(p[1]) : "玩家";
            if (name.isEmpty()) {
                name = "玩家";
            }
            String key = p.length > 3 ? unb64(p[3]) : "";
            if (!moduleKey.equals(key)) {
                peer.send("ERR|" + b64("模块不匹配，无法加入房间"));
                peers.remove(peer);
                peer.close();
                return;
            }
            peer.name = name;
            peer.send("WELCOME|" + b64("已加入房间"));
            if (lastStateEncoded != null) {
                peer.send("STATE|" + lastStateEncoded);
            }
            String joinMsg = name + " 加入了房间";
            deliverChat("系统", joinMsg);
            broadcast("CHAT|" + b64("系统") + "|" + b64(joinMsg), peer);
            status(getStatusText(), true);
            return;
        }
        if (line.startsWith("WELCOME|")) {
            status("已加入房间 · 主机 " + hostAddr + ":" + port, true);
        } else if (line.startsWith("ERR|")) {
            running = false;
            status(unb64(line.substring(4)), false);
            closeInternal(false);
        } else if (line.startsWith("STATE|")) {
            String payload = line.substring(6);
            if (host) {
                lastStateEncoded = payload;
                broadcast(line, peer);
            }
            deliverState(payload);
        } else if (line.startsWith("CHAT|")) {
            String[] p = line.split(java.util.regex.Pattern.quote("|"), -1);
            if (p.length >= 3) {
                if (host) {
                    broadcast(line, peer);
                }
                deliverChat(unb64(p[1]), unb64(p[2]));
            }
        }
    }
}
