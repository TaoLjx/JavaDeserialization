package org.example;

/**
 * 统一入口 —— Hessian 反序列化漏洞复现环境
 *
 * 用法:
 *   mvn compile exec:java -Dexec.mainClass="org.example.server.HessianServer"     # 启动服务端
 *   mvn compile exec:java -Dexec.mainClass="org.example.client.NormalClient"      # 正常客户端
 *   mvn compile exec:java -Dexec.mainClass="org.example.exploit.ExploitClient"    # 漏洞利用
 *
 * 或直接运行各模块的 main 方法。
 */
public class Main {
    public static void main(String[] args) {
        System.out.println("==============================================");
        System.out.println(" Hessian 反序列化漏洞复现环境");
        System.out.println("==============================================");
        System.out.println();
        System.out.println("请选择运行模式:");
        System.out.println();
        System.out.println("  1. 启动服务端:");
        System.out.println("     org.example.server.HessianServer");
        System.out.println();
        System.out.println("  2. 正常运行客户端:");
        System.out.println("     org.example.client.NormalClient");
        System.out.println();
        System.out.println("  3. 漏洞利用 (需要先启动服务端):");
        System.out.println("     org.example.exploit.ExploitClient");
        System.out.println();
        System.out.println("详细说明请阅读 README.md");
        System.out.println("==============================================");
    }
}
