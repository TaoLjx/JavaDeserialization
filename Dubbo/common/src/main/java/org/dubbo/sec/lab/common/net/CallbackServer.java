package org.dubbo.sec.lab.common.net;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/**
 * Lightweight HTTP callback server for blind RCE verification.
 * The attacker starts this server, sends an exploit payload with a callback URL,
 * and waits for the compromised target to connect back.
 */
public class CallbackServer {
    private final int port;
    private HttpServer server;
    private final List<String> receivedCallbacks = new ArrayList<>();
    private final AtomicBoolean callbackReceived = new AtomicBoolean(false);

    public CallbackServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new CallbackHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("[CallbackServer] Listening on port " + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public boolean waitForCallback(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (callbackReceived.get()) return true;
            try { Thread.sleep(200); } catch (InterruptedException e) { break; }
        }
        return callbackReceived.get();
    }

    public List<String> getCallbacks() {
        return new ArrayList<>(receivedCallbacks);
    }

    private class CallbackHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getQuery();
            String remote = exchange.getRemoteAddress().getHostString();

            String entry = "[" + remote + "] " + path + (query != null ? "?" + query : "");
            receivedCallbacks.add(entry);
            callbackReceived.set(true);

            System.out.println("[CallbackServer] Received: " + entry);

            String response = "ok";
            exchange.sendResponseHeaders(200, response.length());
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes());
            os.close();
        }
    }
}
