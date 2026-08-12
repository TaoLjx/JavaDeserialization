package org.example;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.apache.log4j.net.SocketNode;

import java.net.ServerSocket;
import java.net.Socket;

/**
 * Simulates a centralized log collection server using Log4j 1.x SocketServer.
 * Vulnerable to CVE-2019-17571: SocketNode deserializes LoggingEvent objects
 * via Java native serialization without any validation, allowing RCE.
 */
public class VulnerableServer {

    private static final Logger logger = Logger.getLogger(VulnerableServer.class);

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 4560;

        System.out.println("==============================================");
        System.out.println("  Centralized Log Collection Server");
        System.out.println("  Powered by Apache Log4j 1.2.17");
        System.out.println("==============================================");
        System.out.println("[*] Listening on port: " + port);
        System.out.println("[*] Accepting LoggingEvent via Java serialization");
        System.out.println();

        @SuppressWarnings("resource")
        ServerSocket serverSocket = new ServerSocket(port);

        while (true) {
            logger.info("Waiting for log client connections on port " + port + "...");
            Socket socket = serverSocket.accept();
            logger.info("Connected: " + socket.getInetAddress().getHostAddress());
            SocketNode node = new SocketNode(socket, LogManager.getLoggerRepository());
            new Thread(node).start();
        }
    }
}
