package org.example.server;

import com.caucho.hessian.server.HessianServlet;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.example.service.IOrderService;
import org.example.service.OrderServiceImpl;

/**
 * 基于嵌入式的 Hessian RPC 服务器
 *
 * 架构模拟：
 *   在真实生产环境中，Hessian 通常嵌入在 Tomcat / Jetty / WebLogic 等
 *   Servlet 容器中，作为微服务间的 RPC 协议。本示例使用 Jetty 内嵌服务器
 *   启动一个 Hessian 端点，模拟生产环境中的订单服务。
 *
 * 关键配置：
 *   - 监听端口: 8080 (可通过 -Dhessian.port 自定义)
 *   - 服务路径: /hessian/order
 *   - 无任何反序列化安全配置 (类型白名单 / 黑名单均未启用)
 *     这是漏洞得以利用的前提 —— 生产环境中很多"祖传"服务也是如此。
 */
public class HessianServer {

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getProperty("hessian.port", "8080"));

        Server server = new Server(port);
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");
        server.setHandler(context);

        // 创建 HessianServlet，绑定订单服务
        HessianServlet hessianServlet = new HessianServlet();
        hessianServlet.setHomeAPI(IOrderService.class);
        hessianServlet.setService(new OrderServiceImpl());

        // 注意：这里未设置 SerializerFactory 的类型白名单
        // hessianServlet.setSerializerFactory(...) 可用于添加类型过滤器
        // 在生产环境中，很多服务为了"兼容性"而省略了此配置

        ServletHolder holder = new ServletHolder(hessianServlet);
        context.addServlet(holder, "/hessian/order");

        server.start();
        System.out.println("============================================");
        System.out.println("  Hessian 订单服务已启动");
        System.out.println("  监听端口: " + port);
        System.out.println("  服务地址: http://localhost:" + port + "/hessian/order");
        System.out.println("  注意: 本服务未配置反序列化类型白名单");
        System.out.println("============================================");
        server.join();
    }
}
