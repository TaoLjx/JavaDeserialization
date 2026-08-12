# Dubbo Security Lab — Quick Start

## Prerequisites

- JDK 8 (required — all Dubbo versions 2.7.x and 3.0.x work with JDK 8)
- Maven 3.6+
- Docker & Docker Compose
- Git Bash or WSL (on Windows)

## 5-Minute Setup

### Step 1: Start Infrastructure

```bash
cd docker
docker-compose up -d
```

Wait for all services to be healthy:
```bash
docker-compose ps
# All services should show "healthy" or "running"
```

Verify:
- ZooKeeper: `echo ruok | nc localhost 2181` → should return `imok`
- Nacos: `curl http://localhost:8848/nacos/v1/console/health/readiness` → `ok`
- Dubbo Admin: `curl http://localhost:38080` → login page

### Step 2: Build Common Module

```bash
mvn -pl common clean install -DskipTests
```

### Step 3: Build a CVE Module (Example: CVE-2019-17564)

```bash
# Build vulnerable provider and exploit
mvn -pl CVE-2019-17564/vuln,CVE-2019-17564/exploit clean package -DskipTests

# Terminal 1: Start the vulnerable provider
java -jar CVE-2019-17564/vuln/target/cve-2019-17564-vuln.jar

# Terminal 2: Run the exploit
java -jar CVE-2019-17564/exploit/target/cve-2019-17564-exploit.jar \
  --target localhost \
  --port 8080 \
  --command "touch /tmp/exploited"

# Verify: check if /tmp/exploited was created on the provider machine
```

### Step 4: Compare with Fixed Version

```bash
# Build and start the fixed provider (on a different port)
mvn -pl CVE-2019-17564/fixed clean package -DskipTests
java -jar CVE-2019-17564/fixed/target/cve-2019-17564-fixed.jar

# Re-run exploit against the fixed version - should FAIL
java -jar CVE-2019-17564/exploit/target/cve-2019-17564-exploit.jar \
  --target localhost \
  --port 8082
```

## Running Other CVEs

Each CVE follows the same pattern. Port assignments:

| CVE | Vuln Port | Fixed Port | Exploit Type |
|-----|-----------|------------|--------------|
| 2019-17564 | Dubbo HTTP:8080 | Dubbo HTTP:8082 | HTTP POST |
| 2020-1948 | Dubbo:20880 | Dubbo:20881 | Dubbo TCP + Hessian2 |
| 2021-25641 | Dubbo:20882 | Dubbo:20883 | Dubbo TCP + Kryo |
| 2021-30179 | Dubbo:20884 | Dubbo:20885 | Generic invoke |
| 2021-30180 | Dubbo:20886 | Dubbo:20887 | ZK route injection |
| 2021-30181 | Dubbo:20888 | Dubbo:20889 | ZK script injection |
| 2021-43297 | Dubbo:20890 | Dubbo:20891 | Dubbo TCP + HashMap bypass |
| 2023-23638 | Dubbo:20892 | Dubbo:20893 | GenericService API |

## Running Scenarios

### Registry Security Scenario
```bash
mvn -pl scenario-registry clean package -DskipTests
java -cp scenario-registry/scenario-registry-test/target/scenario-registry-test.jar \
  org.dubbo.sec.lab.registry.test.RegistrySecurityScenarioRunner
```

### Protocol Security Scenario
```bash
mvn -pl scenario-protocol clean package -DskipTests
java -cp scenario-protocol/scenario-protocol-test/target/scenario-protocol-test.jar \
  org.dubbo.sec.lab.protocol.test.ProtocolSecurityScenarioRunner
```

### Telnet Exploit
```bash
java -cp scenario-protocol/telnet-exploit/target/telnet-exploit.jar \
  org.dubbo.sec.lab.protocol.telnet.TelnetProbe localhost 2222
```

## Cleanup

```bash
# Stop all Docker services
cd docker && docker-compose down -v

# Clean build artifacts
mvn clean
```
