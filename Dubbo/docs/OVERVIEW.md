# Dubbo Security Vulnerability Lab — Overview

## Purpose

This project is a comprehensive, production-realistic Apache Dubbo security vulnerability reproduction environment. It covers all major Dubbo CVEs (8 critical RCE vulnerabilities) plus registry, protocol, and governance security issues. Each vulnerability has vulnerable and patched versions for direct comparison.

**Educational purposes only. Do not use against systems you do not own.**

## Lab Architecture

```
┌──────────────────────────────────────────────────────┐
│                  Docker Infrastructure                │
│  ZooKeeper:2181 (no auth)  Nacos:8848 (no auth)      │
│  Dubbo Admin:38080 (default creds)                   │
│  Attacker Callback:9999 (HTTP) :5555 (DNS)           │
└──────────────────────────────────────────────────────┘
                            ▲
                            │
┌───────────────┬───────────┼───────────┬──────────────┐
│  CVE Modules  │           │           │   Scenarios   │
│  8 CVEs       │     Registry ZK/Nacos │  Protocol     │
│  vuln/fixed/  │     Rogue Provider    │  Telnet/Admin │
│  exploit      │     Registration      │  Governance   │
└───────────────┴───────────────────────┴──────────────┘
```

## Vulnerability Coverage

### Critical RCE via Deserialization

| CVE | Title | CVSS | Affected | Fixed |
|-----|-------|------|----------|-------|
| CVE-2019-17564 | HTTP Protocol Deserialization | 9.8 | 2.7.0-2.7.2 | 2.7.3 |
| CVE-2020-1948 | Dubbo Protocol Hessian2 Deserialization | 9.8 | 2.7.0-2.7.6 | 2.7.7 |
| CVE-2021-25641 | Kryo/FST Serialization RCE | 9.8 | 2.7.0-2.7.8 | 2.7.10 |
| CVE-2021-30179 | Generic Filter RCE | 9.8 | 2.7.0-2.7.8 | 2.7.9 |
| CVE-2021-30180 | Tag Routing YAML RCE | 9.8 | 2.7.0-2.7.8 | 2.7.9 |
| CVE-2021-30181 | Script Routing Nashorn RCE | 9.8 | 2.7.0-2.7.8 | 2.7.9 |
| CVE-2021-43297 | Deserialization Blacklist Bypass | 9.8 | 2.7.0-2.7.14 | 2.7.15 |
| CVE-2023-23638 | GenericService Deserialization | 9.8 | 2.7.x, 3.0.x | 2.7.21, 3.0.11 |

### Registry Security

- **ZooKeeper Unauthorized Access**: Default configuration has no authentication. Attackers can read/write all Dubbo service data, register rogue providers, and inject routing rules.
- **Nacos Unauthorized Access**: Authentication is disabled by default. HTTP API is fully open for service listing and instance registration.

### Protocol Security

- **No Default Authentication**: Dubbo has zero built-in authentication between consumer and provider.
- **No Default TLS**: All communication is plaintext.
- **Telnet Command Interface (port 2222)**: Administrative commands (ls, invoke, shutdown) without authentication.
- **Dubbo Admin Default Credentials**: root/root, guest/guest.

### Governance Abuse

- **Unauthenticated Generic Invocation**: Call any service method without compile-time dependency.
- **Service Discovery Poisoning**: Register fake providers that redirect consumers to attacker.
- **Route Rule Injection**: Persistently redirect or drop consumer traffic via ZK route rules.

## Common Attack Pattern (Deserialization CVEs)

```
1. Attacker connects to ZooKeeper (no auth) → discovers provider URLs
2. Attacker selects gadget chain based on provider classpath (CC, Rome, JDK7u21)
3. Attacker crafts serialized payload with Runtime.exec() chain
4. Attacker sends payload via protocol (HTTP POST / Dubbo TCP / Hessian2 / Kryo)
5. Provider deserializes → gadget chain fires → RCE
6. Verification: file creation on target or HTTP/DNS callback
```

## Why Dubbo Deserialization Is Especially Dangerous

1. **Dubbo is an RPC framework** — providers are reachable over the network by design
2. **No authentication by default** — any network entity can invoke services
3. **Complex classpath** — providers often have many libraries (gadget chains)
4. **Registry exposure** — ZooKeeper/Nacos often unauthenticated, making service discovery trivial
5. **Multiple protocols** — Dubbo, HTTP, REST, gRPC all expose deserialization surfaces
6. **Hessian2 is not safe** — even though it's "not Java serialization", Hessian2 can instantiate arbitrary Map/Collection implementations
