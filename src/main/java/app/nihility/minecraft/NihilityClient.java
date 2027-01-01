package app.nihility.minecraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

/**
 * Talks to Nihility. This is the only class that uses the internet.
 * It makes two kinds of requests: one to send events to Discord, and one that waits for new Discord messages.
 */
final class NihilityClient {
    // The property is only there to test the plugin against a local copy of the bot.
    private static final String URL = System.getProperty("nihility.url", "https://nihility.app/api");

    private static final int MAX_BATCH = 50;
    private static final int MAX_WAITING = 200;
    private static final long MAX_EVENT_AGE_MS = 2 * 60 * 1000;
    private static final long SEND_INTERVAL_MS = 1000;
    private static final long MIN_RETRY_MS = 5 * 1000;
    private static final long MAX_RETRY_MS = 60 * 1000;

    private final String code;
    private final String version;
    private final Logger logger;
    private final BiConsumer<String, String> onDiscordMessage;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final Deque<Event> waiting = new ArrayDeque<>();

    private volatile boolean running;
    private Thread sendThread;
    private Thread receiveThread;

    NihilityClient(String code, String version, Logger logger, BiConsumer<String, String> onDiscordMessage) {
        this.code = code;
        this.version = version;
        this.logger = logger;
        this.onDiscordMessage = onDiscordMessage;
    }

    void start() {
        running = true;
        sendThread = startThread("Nihility send", this::sendLoop);
        receiveThread = startThread("Nihility receive", this::receiveLoop);
    }

    void stop() {
        boolean wasRunning = running;
        running = false;
        sendThread.interrupt();
        receiveThread.interrupt();
        try {
            sendThread.join(1000);
            if (wasRunning) sendWaiting(Duration.ofSeconds(3));
        } catch (IOException | InterruptedException e) {
            logger.fine("Couldn't send the last messages: " + e);
        }
    }

    void send(String type, String player, String text) {
        synchronized (waiting) {
            if (waiting.size() >= MAX_WAITING) waiting.removeFirst();
            waiting.addLast(new Event(type, player, text));
        }
    }

    private void sendLoop() {
        long retryDelay = MIN_RETRY_MS;
        while (running) {
            try {
                int status = sendWaiting(Duration.ofSeconds(15));
                if (status == 401) {
                    rejectCode();
                    return;
                }
                boolean failed = status == 429 || status >= 500;
                Thread.sleep(failed ? retryDelay : SEND_INTERVAL_MS);
                retryDelay = failed ? Math.min(retryDelay * 2, MAX_RETRY_MS) : MIN_RETRY_MS;
            } catch (IOException e) {
                if (!sleep(retryDelay)) return;
                retryDelay = Math.min(retryDelay * 2, MAX_RETRY_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /** Sends up to 50 waiting events and returns the HTTP status. Events stay in the queue if Nihility can't be reached. */
    private int sendWaiting(Duration timeout) throws IOException, InterruptedException {
        List<Event> batch = new ArrayList<>();
        synchronized (waiting) {
            long oldest = System.currentTimeMillis() - MAX_EVENT_AGE_MS;
            while (!waiting.isEmpty() && batch.size() < MAX_BATCH) {
                Event event = waiting.removeFirst();
                if (event.createdAt >= oldest) batch.add(event);
            }
        }
        if (batch.isEmpty()) return 200;

        JsonArray events = new JsonArray();
        for (Event event : batch) events.add(event.toJson());
        JsonObject body = new JsonObject();
        body.add("events", events);

        HttpRequest request = request("/minecraft/events", timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        try {
            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 429 || status >= 500) putBack(batch);
            return status;
        } catch (IOException | InterruptedException e) {
            putBack(batch);
            throw e;
        }
    }

    private void putBack(List<Event> batch) {
        synchronized (waiting) {
            for (int i = batch.size() - 1; i >= 0; i--) waiting.addFirst(batch.get(i));
        }
    }

    private void receiveLoop() {
        long retryDelay = MIN_RETRY_MS;
        boolean connected = false;
        while (running) {
            try {
                String path = connected ? "/minecraft/messages" : "/minecraft/messages?wait=0";
                HttpRequest request = request(path, Duration.ofSeconds(40)).GET().build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 401) {
                    rejectCode();
                    return;
                }
                if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());

                if (!connected) logger.info("Connected to Nihility.");
                connected = true;
                retryDelay = MIN_RETRY_MS;
                showMessages(response.body());
            } catch (IOException | RuntimeException e) {
                if (!running) return;
                if (connected || retryDelay == MIN_RETRY_MS) logger.warning("Can't reach Nihility, trying again: " + e);
                connected = false;
                if (!sleep(retryDelay)) return;
                retryDelay = Math.min(retryDelay * 2, MAX_RETRY_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void showMessages(String json) {
        for (JsonElement element : new JsonParser().parse(json).getAsJsonObject().getAsJsonArray("messages")) {
            JsonObject message = element.getAsJsonObject();
            onDiscordMessage.accept(message.get("author").getAsString(), message.get("text").getAsString());
        }
    }

    private synchronized void rejectCode() {
        if (!running) return;
        running = false;
        logger.severe("Nihility doesn't accept the code in config.yml. Get a new one from /guild-settings > Minecraft in Discord and restart the server.");
    }

    private HttpRequest.Builder request(String path, Duration timeout) {
        return HttpRequest.newBuilder(URI.create(URL + path))
                .timeout(timeout)
                .header("Authorization", "Bearer " + code)
                .header("User-Agent", "Nihility-Minecraft/" + version);
    }

    private static Thread startThread(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static boolean sleep(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            return false;
        }
    }

    private static final class Event {
        private final String type;
        private final String player;
        private final String text;
        private final long createdAt = System.currentTimeMillis();

        private Event(String type, String player, String text) {
            this.type = type;
            this.player = player;
            this.text = text;
        }

        private JsonObject toJson() {
            JsonObject json = new JsonObject();
            json.addProperty("type", type);
            json.addProperty("player", player);
            json.addProperty("text", text);
            return json;
        }
    }
}
