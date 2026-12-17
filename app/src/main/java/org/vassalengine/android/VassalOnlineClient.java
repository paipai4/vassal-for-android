package org.vassalengine.android;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import VASSAL.android.player.Seq;

/**
 * Client for VASSAL's original Node chat/game server protocol
 * (game.vassalengine.org:5050 and compatible VassalNode servers).
 * Callbacks are invoked on the reader/background thread.
 */
public class VassalOnlineClient {
    public static final String DEFAULT_HOST = "game.vassalengine.org";
    public static final int DEFAULT_PORT = 5050;
    public static final String DEFAULT_ROOM = "Main Room";
    public static final String CLIENT_VERSION = "3.8.5";

    public interface Listener {
        void onStatus(String message, boolean connected);
        void onLobbyUpdated();
        void onRoomChanged(String roomName, String ownerId, String ownerName, boolean isOwner, boolean needSync);
        void onCommand(String stream);
    }

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;
    private volatile boolean connected;
    private volatile boolean closed;
    private final Object writeLock = new Object();
    private final java.util.concurrent.BlockingQueue<String> writeQueue =
        new java.util.concurrent.LinkedBlockingQueue<String>();
    private Thread writerThread;

    private String host = DEFAULT_HOST;
    private int port = DEFAULT_PORT;
    private String myId = "";
    private String playerId = "";
    private String moduleName = "";
    private String moduleVersion = "";
    private String playerName = "";
    private String playerSide = "";
    private Listener listener;

    private final List<VassalNetCodec.NetPlayer> players = new ArrayList<>();
    private final Map<String, Map<String, String>> roomInfos = new LinkedHashMap<>();
    private volatile String currentRoom;
    private String announcedRoom;
    private boolean roomAnnounced;
    private boolean syncRequested;

    public void connect(String host, int port, String moduleName, String moduleVersion,
                        String playerId, String playerName, String playerSide, Listener l) {
        close();
        this.host = host == null || host.trim().isEmpty() ? DEFAULT_HOST : host.trim();
        this.port = port <= 0 ? DEFAULT_PORT : port;
        this.moduleName = moduleName == null ? "" : moduleName;
        this.moduleVersion = moduleVersion == null ? "" : moduleVersion;
        this.playerId = playerId;
        this.myId = playerId == null ? "" : playerId;
        this.playerName = playerName == null ? "" : playerName;
        this.playerSide = playerSide == null ? "" : playerSide;
        this.listener = l;
        this.closed = false;
        this.connected = false;
        this.currentRoom = null;
        this.announcedRoom = null;
        this.roomAnnounced = false;
        this.syncRequested = false;
        writeQueue.clear();
        synchronized (writeLock) {
            this.players.clear();
            this.roomInfos.clear();
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                readerLoop();
            }
        }, "vassal-node-client").start();
    }

    private String myId() {
        if (myId == null || myId.isEmpty()) {
            myId = "and" + Long.toHexString(System.currentTimeMillis())
                + Long.toHexString(System.nanoTime() & 0xfffff);
        }
        return myId;
    }

    private void readerLoop() {
        String lastError = "";
        boolean wasConnected = false;
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, port), 9000);
            s.setKeepAlive(true);
            s.setTcpNoDelay(true);
            synchronized (writeLock) {
                if (closed) {
                    try { s.close(); } catch (Throwable ignored) {}
                    return;
                }
                socket = s;
                in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                connected = true;
                wasConnected = true;
            }
            writerThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    writerLoop();
                }
            }, "vassal-node-writer");
            writerThread.start();
            sendRegister();
            notifyStatus("已连接 VASSAL 服务器 " + host + ":" + port + "，正在注册到模块「" + moduleName + "」…", true);
            String line;
            while ((line = in.readLine()) != null) {
                if (closed) break;
                handleServerLine(line);
            }
        } catch (Throwable t) {
            lastError = String.valueOf(t.getMessage() == null ? t.toString() : t.getMessage());
        } finally {
            boolean had = connected || wasConnected;
            writeQueue.clear();
            synchronized (writeLock) {
                connected = false;
                try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
                socket = null;
                in = null;
                out = null;
            }
            if (!closed) {
                notifyStatus("与 VASSAL 服务器的连接已断开" + (lastError.isEmpty() ? "" : "：" + lastError), false);
            }
        }
    }

    private void notifyStatus(String msg, boolean conn) {
        if (listener != null) {
            try { listener.onStatus(msg, conn); } catch (Throwable ignored) {}
        }
    }

    private void notifyLobby() {
        if (listener != null) {
            try { listener.onLobbyUpdated(); } catch (Throwable ignored) {}
        }
    }

    private void sendRegister() {
        String info = VassalNetCodec.encodePlayerInfo(myId(), playerName, playerSide, moduleVersion,
            CLIENT_VERSION);
        sendRaw(VassalNetCodec.encodeRegister(myId(), moduleName, DEFAULT_ROOM, info));
    }

    private void writerLoop() {
        while (connected) {
            String line;
            try {
                line = writeQueue.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                return;
            }
            if (line == null) continue;
            if (!connected) break;
            synchronized (writeLock) {
                if (!connected || out == null) break;
                try {
                    out.write(line);
                    out.write(10);
                    out.flush();
                } catch (Throwable t) {
                    try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
                    break;
                }
            }
        }
        writeQueue.clear();
    }

    private boolean sendRaw(String line) {
        if (line == null || !connected) return false;
        return writeQueue.offer(line);
    }

    private void handleServerLine(String line) {
        if (line == null || line.isEmpty()) return;
        if (line.startsWith("LIST")) {
            List<VassalNetCodec.NetPlayer> parsed = VassalNetCodec.parseList(line, moduleName);
            synchronized (writeLock) {
                players.clear();
                players.addAll(parsed);
            }
            evaluateRoomState();
            notifyLobby();
            return;
        }
        if (line.startsWith("ROOM_INFO")) {
            Map<String, Map<String, String>> infos = VassalNetCodec.parseRoomsInfo(line);
            synchronized (writeLock) {
                roomInfos.clear();
                roomInfos.putAll(infos);
            }
            evaluateRoomState();
            notifyLobby();
            return;
        }
        if (line.equals("REG_REQUEST") || line.startsWith("REG_REQUEST	")) {
            sendRegister();
            return;
        }
        if (line.startsWith("KICK	")) {
            notifyStatus("你已被服务器移出当前房间", true);
            return;
        }
        String msg = VassalNetCodec.decompressIfNeeded(line);
        if (listener != null) {
            try { listener.onCommand(msg); } catch (Throwable ignored) {}
        }
    }

    private String resolveOwner(String room) {
        synchronized (writeLock) {
            Map<String, String> info = roomInfos.get(room);
            if (info != null) {
                String o = info.get("owner");
                if (o != null && !o.isEmpty()) return o;
            }
            for (VassalNetCodec.NetPlayer p : players) {
                if (room.equals(p.room)) return p.id;
            }
        }
        return "";
    }

    private String playerNameById(String id) {
        if (id == null || id.isEmpty()) return "";
        synchronized (writeLock) {
            for (VassalNetCodec.NetPlayer p : players) {
                if (id.equals(p.id)) return p.name == null ? "" : p.name;
            }
        }
        return id;
    }

    private void evaluateRoomState() {
        String meRoom = null;
        synchronized (writeLock) {
            for (VassalNetCodec.NetPlayer p : players) {
                if (myId().equals(p.id)) {
                    meRoom = p.room;
                    break;
                }
            }
        }
        if (meRoom == null) return;
        boolean changed = !meRoom.equals(currentRoom);
        if (changed) {
            currentRoom = meRoom;
            announcedRoom = null;
            roomAnnounced = false;
            syncRequested = false;
        }
        String ownerId = resolveOwner(meRoom);
        boolean isDefault = DEFAULT_ROOM.equals(meRoom);
        boolean isOwner = isDefault || ownerId == null || ownerId.isEmpty() || myId().equals(ownerId);
        boolean needSync = !isDefault && !isOwner;
        if (!roomAnnounced) {
            roomAnnounced = true;
            announcedRoom = meRoom;
            String ownerName = playerNameById(ownerId);
            if (listener != null) {
                try {
                    listener.onRoomChanged(meRoom, ownerId == null ? "" : ownerId, ownerName, isOwner, needSync);
                } catch (Throwable ignored) {}
            }
            if (needSync && ownerId != null && !ownerId.isEmpty()) {
                syncRequested = true;
                notifyStatus("已进入房间「" + meRoom + "」，正在向房主 "
                    + (ownerName.isEmpty() ? ownerId : ownerName) + " 请求同步…", true);
                sendSyncRequest(ownerId);
            }
        }
    }

    private void sendSyncRequest(String ownerId) {
        String info = VassalNetCodec.encodePlayerInfo(myId(), playerName, playerSide, moduleVersion,
            CLIENT_VERSION);
        String path = new Seq.Encoder('/').append(moduleName).append("*").append(ownerId).getValue();
        forward(path, "SYNC" + info);
    }

    public void sendPrivate(String recipientId, String message) {
        if (!connected || recipientId == null || recipientId.isEmpty() || message == null || message.isEmpty()) {
            return;
        }
        String path = new Seq.Encoder('/').append(moduleName).append("*").append(recipientId).getValue();
        forward(path, message);
    }

    private boolean forward(String recipientPath, String message) {
        if (!connected || recipientPath == null || message == null) return false;
        String payload = VassalNetCodec.compressIfNeeded(message, 1000);
        return sendRaw(VassalNetCodec.encodeForward(recipientPath, payload));
    }

    private boolean sendToRoom(String message, boolean allowMainRoom) {
        if (!connected || currentRoom == null || message == null) return false;
        if (DEFAULT_ROOM.equals(currentRoom) && !allowMainRoom) {
            return false;
        }
        String path = new Seq.Encoder('/').append(moduleName).append(currentRoom)
            .append("~" + myId()).getValue();
        return forward(path, message);
    }

    public boolean sendChat(String text) {
        if (text == null || text.isEmpty()) return false;
        String msg = "CHAT" + "&lt;" + (playerName == null ? "" : playerName) + "&gt; - " + text;
        return sendToRoom(msg, true);
    }

    /** Send a raw VASSAL DisplayText report (already formatted) to the current room. */
    public boolean sendDisplayText(String report) {
        if (report == null || report.isEmpty()) return false;
        return sendToRoom("CHAT" + report, true);
    }

    public boolean sendAudio(String clipName) {
        if (clipName == null || clipName.isEmpty()) return false;
        return sendToRoom("AUDIO" + (char) 9 + clipName, false);
    }

    public boolean sendGameCommands(String stream) {
        if (stream == null || stream.isEmpty()) return false;
        return sendToRoom(stream, false);
    }

    /** Send a VASSAL PRIV_CHAT command to a single player in any room of this module. */
    public boolean sendPrivateChat(String recipientId, String text) {
        if (!connected || recipientId == null || recipientId.isEmpty() || text == null || text.isEmpty()) {
            return false;
        }
        String msg = VassalNetCodec.encodePrivateChatCommand(myId(), playerName, playerSide,
            moduleVersion, text);
        String path = new Seq.Encoder('/').append(moduleName).append("*").append(recipientId).getValue();
        return forward(path, msg);
    }

    /** Ask the Node server to move a player from the current room to Main Room (owner only). */
    public boolean kickPlayer(String playerId) {
        if (!connected || playerId == null || playerId.isEmpty() || currentRoom == null
            || DEFAULT_ROOM.equals(currentRoom)) {
            return false;
        }
        return sendRaw("KICK" + (char) 9 + playerId);
    }

    /** Send VASSAL InviteCommand privately to a player in another room. */
    public boolean invitePlayer(String recipientId, String roomName) {
        if (!connected || recipientId == null || recipientId.isEmpty()
            || roomName == null || roomName.isEmpty()) {
            return false;
        }
        String msg = VassalNetCodec.encodeInviteCommand(playerName, myId(), roomName);
        String path = new Seq.Encoder('/').append(moduleName).append("*").append(recipientId).getValue();
        return forward(path, msg);
    }

    public void joinRoom(String roomName) {
        joinRoom(roomName, "");
    }

    public void joinRoom(String roomName, String password) {
        if (!connected || roomName == null || roomName.trim().isEmpty()) return;
        String target = roomName.trim();
        String line = password != null && !password.isEmpty()
            ? VassalNetCodec.encodeJoin(moduleName, target, password)
            : VassalNetCodec.encodeJoin(moduleName, target);
        if (sendRaw(line)) {
            notifyStatus("正在进入房间「" + target + "」…", true);
        }
    }

    public void joinMainRoom() {
        if (!connected) return;
        if (sendRaw(VassalNetCodec.encodeJoin(moduleName, DEFAULT_ROOM))) {
            notifyStatus("正在返回主房间…", true);
        }
    }

    public void disconnect() {
        closed = true;
        writeQueue.clear();
        Socket s;
        synchronized (writeLock) {
            connected = false;
            s = socket;
            socket = null;
            out = null;
            in = null;
        }
        if (s != null) {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    public void close() {
        disconnect();
    }

    public boolean isConnected() { return connected; }

    public String getHost() { return host; }

    public int getPort() { return port; }

    public String getMyId() { return myId(); }

    public String getMyName() { return playerName; }

    public String getModuleName() { return moduleName; }

    public String getCurrentRoom() { return currentRoom; }

    public List<String> getRoomNames() {
        Set<String> set = new LinkedHashSet<String>();
        set.add(DEFAULT_ROOM);
        synchronized (writeLock) {
            for (VassalNetCodec.NetPlayer p : players) {
                if (p.room != null && !p.room.isEmpty()) set.add(p.room);
            }
            for (String k : roomInfos.keySet()) {
                if (k != null && !k.isEmpty()) set.add(k);
            }
        }
        return new ArrayList<String>(set);
    }

    public List<VassalNetCodec.NetPlayer> getPlayersInRoom(String room) {
        List<VassalNetCodec.NetPlayer> out = new ArrayList<VassalNetCodec.NetPlayer>();
        synchronized (writeLock) {
            for (VassalNetCodec.NetPlayer p : players) {
                if (room != null && room.equals(p.room)) out.add(p);
            }
        }
        return out;
    }

    public List<VassalNetCodec.NetPlayer> getAllPlayers() {
        List<VassalNetCodec.NetPlayer> out = new ArrayList<VassalNetCodec.NetPlayer>();
        synchronized (writeLock) {
            out.addAll(players);
        }
        return out;
    }

    public String getRoomOwnerId(String room) {
        return resolveOwner(room);
    }

    public String getRoomOwnerName(String room) {
        String id = resolveOwner(room);
        String n = playerNameById(id);
        return n == null ? "" : n;
    }

    public boolean isRoomLocked(String room) {
        synchronized (writeLock) {
            Map<String, String> info = roomInfos.get(room);
            return info != null && "true".equals(info.get("locked"));
        }
    }

    /** Owner toggles the current room's locked flag via a ROOM_INFO update. */
    public boolean toggleRoomLock() {
        if (!connected || currentRoom == null || DEFAULT_ROOM.equals(currentRoom)) return false;
        if (!isRoomOwner(currentRoom)) return false;
        boolean locked = !isRoomLocked(currentRoom);
        Map<String, String> inner = new LinkedHashMap<String, String>();
        inner.put("owner", myId());
        if (locked) inner.put("locked", "true");
        Map<String, String> outer = new LinkedHashMap<String, String>();
        outer.put(currentRoom, VassalNetCodec.encodeProps(inner));
        return sendRaw("ROOM_INFO" + (char) 9 + VassalNetCodec.encodeProps(outer));
    }

    public boolean isRoomOwner(String room) {
        String id = resolveOwner(room);
        return id != null && !id.isEmpty() && id.equals(myId());
    }

    public VassalNetCodec.NetPlayer findPlayer(String id) {
        if (id == null) return null;
        synchronized (writeLock) {
            for (VassalNetCodec.NetPlayer p : players) {
                if (id.equals(p.id)) return p;
            }
        }
        return null;
    }
}
