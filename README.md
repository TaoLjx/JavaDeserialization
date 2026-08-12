# Java 安全漏洞复现实验室

Java 反序列化 / RCE 漏洞的复现环境集合，涵盖 CommonsCollections、JNDI 注入、Log4Shell、Dubbo RCE、WebLogic RCE、Fastjson、Shiro、Hessian 等经典漏洞，每个子项目提供**漏洞靶场 + Payload 生成 + 分步文档**，仅供安全研究及教育用途。

## 项目结构

| 项目 | 入口 | 覆盖漏洞 |
|---|---|---|
| `CB1` | `mvn exec:java` | CommonsBeanutils1 gadget chain |
| `CC/BlblCC1~7` | `mvn exec:java` | CommonsCollections 1–7 gadget chains |
| `Dubbo` | `docker-compose up` + Spring Boot | 8 个 Dubbo CVE（反序列化/协议/注册中心/治理） |
| `Fastjson` | `mvn spring-boot:run` | Fastjson 1.2.24 autoType RCE |
| `Hessian` | `mvn exec:java`（`.bat` 脚本） | Hessian 4.0.66 反序列化 RCE（Rome 链） |
| `Jndi` | 靶场 + 攻击服务分别启动 | JNDI 注入（RMI/LDAP/DNS）、Log4j `${jndi:...}` 插值 |
| `Log4j` | `mvn exec:java` | Log4Shell（CVE-2021-44228/45046/45105/44832） |
| `Log4j1` | `mvn exec:java` | Log4j 1.2.17 SocketServer 反序列化（CVE-2019-17571） |
| `Shiro550` | `mvn package` → 部署 WAR | Shiro rememberMe 反序列化（CVE-2016-4437） |
| `Weblogic` | `mvn spring-boot:run`（6 模块） | XMLDecoder / T3 / IIOP / Coherence（7 个 CVE） |
| `Weblogic2` | `docker compose up` + Python | CVE-2015-4852 / CVE-2017-3506（真实 WebLogic 10.3.6.0） |

## 环境要求

- **JDK 8**（`1.8.0_65`，项目路径 `D:\environment\java8u65\jdk`）—— 低版本 JDK 的 `trustURLCodebase` 默认开启，JNDI 利用才能生效
- **Maven** 3.9+
- **Docker / Docker Compose**（Dubbo、Weblogic2 需要）
- **Python 3**（Weblogic、Weblogic2 的 exploit 脚本需要）

> JNDI 模块需预先导入 ISRG Root X1 证书到 JDK 8 cacerts，否则 Maven Central HTTPS 拉包失败，详见 `Jndi/README.md`。

## 快速开始

```bash
# 通用构建命令（在任一子项目目录下执行）
mvn clean package -DskipTests

# Spring Boot 项目直接运行
mvn spring-boot:run

# 无框架项目用 exec-maven-plugin 启动
mvn exec:java -Dexec.mainClass="xxx.Main"
```

### 各项目启动方式

**Log4j / Log4j1 / CB1 / CC**
```bash
cd Log4j
mvn clean compile exec:java -Dexec.mainClass="org.example.VulnApplication"
```

**Fastjson**
```bash
cd Fastjson
mvn spring-boot:run
```

**Jndi**（两个终端）
```bash
# 终端 1：靶场应用（8080）
cd Jndi/vulnerable-app && mvn spring-boot:run

# 终端 2：攻击服务（RMI :1099 / LDAP :1389 / HTTP :8088）
cd Jndi/attack-server && mvn compile assembly:single
java -cp "target\classes;%CP%" com.jndilab.attack.AttackServerMain
```

**Dubbo**
```bash
cd Dubbo/docker && docker-compose up -d   # ZooKeeper + Nacos
cd Dubbo && mvn -pl common clean install
mvn -pl CVE-2020-1948/vuln,CVE-2020-1948/exploit clean package
java -jar CVE-2020-1948/vuln/target/*.jar
java -jar CVE-2020-1948/exploit/target/*.jar
```

**Weblogic**（6 个模块需分别启终端）
```bash
cd Weblogic && mvn clean package
mvn -pl business-crm spring-boot:run    # 8080
mvn -pl wls-wsat-demo spring-boot:run   # 8081
# ... 其他模块类推 8082–8085

# Exploit 脚本
cd exploits && python cve-2017-10271.py -t http://127.0.0.1:8081 -c "calc.exe"
```

**Weblogic2**
```bash
cd Weblogic2 && docker compose up -d
pip install -r requirements.txt
python cve-2015-4852/exploit.py 127.0.0.1 7001 "touch /tmp/pwned"
```

**Hessian**
```bash
cd Hessian
mvn clean compile exec:java -Dexec.mainClass="org.hessianlab.server.OrderServer"
# 或双击 .bat 脚本
```

**Shiro550**
```bash
cd Shiro550 && mvn package
# 将 target/Shiro550.war 部署到 Servlet 容器
```

## 文档索引

每个子项目都有详细的中文文档，从源码层面分析漏洞根因：

- `Dubbo/README.md` — 最详尽（955 行），含架构总览 + 每 CVE 的 vuln vs fixed diff 分析 + 13 篇专题文档
- `Jndi/README.md` — JNDI 攻击向量汇总 + 批量脚本
- `Log4j/README.md` — Log4Shell 完整链分析（含 `javap` 字节码追踪）
- `Weblogic/README.md` / `Weblogic2/README.md` — WebLogic 多 CVE 漏洞原理
- `Hessian/README.md` — Hessian 反序列化 + Rome gadget chain 构造
- `Fastjson/fastjson.md` — Fastjson autoType 源码级审计

## 免责声明

本项目**仅用于安全研究和教育目的**。使用者须遵守当地法律法规，在获得授权的前提下进行测试。作者不对任何滥用行为承担责任。
