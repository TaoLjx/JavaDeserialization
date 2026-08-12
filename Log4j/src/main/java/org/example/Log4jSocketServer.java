package org.example;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 模拟 Log4j SocketServer — 集中式日志收集服务.
 *
 * 生产场景:
 *   在微服务架构中,每个服务实例通过 Socket Appender 将日志事件
 *   序列化后发送到集中的 SocketServer,由 SocketServer 统一处理和存储。
 *
 * 漏洞 (CVE-2017-5645 / CVE-2019-17571):
 *   使用 Java 原生 ObjectInputStream 无过滤地反序列化输入流中的对象
 */
public class Log4jSocketServer {
    private static final Logger LOG = LogManager.getLogger(Log4jSocketServer.class);

    private final int port;
    private volatile boolean running;
    private ServerSocket serverSocket;
    private final ExecutorService pool;

    public Log4jSocketServer(int port) {
        this.port = port;
        this.pool = Executors.newCachedThreadPool();
    }

    public void start() {
        running = true;
        Thread serverThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                serverSocket.setReuseAddress(true);
                LOG.info("[SocketServer] 日志收集服务已启动: 0.0.0.0:{}", port);
                LOG.info("[SocketServer] 等待微服务日志连接...");

                while (running) {
                    try {
                        Socket client = serverSocket.accept();
                        LOG.info("[SocketServer] 新连接: {}", client.getRemoteSocketAddress());
                        pool.submit(() -> handleClient(client));
                    } catch (IOException e) {
                        if (running) {
                            LOG.error("[SocketServer] 接受连接失败", e);
                        }
                    }
                }
            } catch (IOException e) {
                if (running) {
                    LOG.error("[SocketServer] 启动失败: {}", e.getMessage());
                }
            }
        }, "socket-server-accept");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    private void handleClient(Socket client) {
        try (ObjectInputStream ois = new ObjectInputStream(client.getInputStream())) {
            Object obj = ois.readObject();
            LOG.info("[SocketServer] 收到日志事件: {} (type: {})", obj,
                    obj != null ? obj.getClass().getName() : "null");
        } catch (Exception e) {
            LOG.error("[SocketServer] 处理失败: {}", e.getMessage());
            LOG.error("[SocketServer] 异常类型: {}", e.getClass().getName());
            // 打印完整堆栈以调试 CC chain
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            LOG.error("[SocketServer] 堆栈: {}", sw.toString());
        } finally {
            try { client.close(); } catch (IOException ignored) {}
        }
    }

    public void stop() {
        running = false;
        pool.shutdown();
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {}
        LOG.info("[SocketServer] 日志收集服务已停止");
    }
}
