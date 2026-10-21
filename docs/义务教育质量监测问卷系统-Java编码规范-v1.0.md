# Java 开发手册（AI 编码专用 · 基于嵩山版）

> **蓝本**：《阿里巴巴 Java 开发手册（嵩山版）》。章节体系、规则条目与级别标记严格对齐手册。
> **规则级别**：【强制】必须遵守，违反即打回；【推荐】提倡遵守，特殊情况需说明；【参考】供理解方向。
> **使用方式**：AI 生成/修改代码前扫第十章自查清单；拿不准回查对应章节。
> 项目个性化约定（持久层分流、DTO/VO 写法等）集中在第八章，微服务的服务边界与跨服务调用规则集中在第九章，其余章节均为手册原文规则的提炼。

---

## 一、编程规约

### （一）命名风格

1. 【强制】代码中的命名严禁使用拼音与英文混合的方式，更不允许直接使用中文。正确的英文拼写和语法可以让阅读者易于理解，避免歧义。即使是纯拼音命名方式也要避免采用。
   - 正例：`ali` / `taobao` / `youku` / `hangzhou` 等国际通用的名称，可视同英文。
   - 反例：`DaZhePromotion`（打折）/ `getPingfenByName()`（评分）/ `String 汉字`。
2. 【强制】类名使用 UpperCamelCase 风格，但以下情形例外：DO / BO / DTO / VO / AO / PO / UID 等。
3. 【强制】方法名、参数名、成员变量、局部变量统一使用 lowerCamelCase 风格。
4. 【强制】常量命名全部大写，单词间用下划线隔开，力求语义表达完整清楚，不要嫌名字长。
   - 正例：`MAX_STOCK_COUNT`；反例：`MAX_COUNT`。
5. 【强制】抽象类命名使用 Abstract 或 Base 开头；异常类命名使用 Exception 结尾；测试类命名以它要测试的类名开始，以 Test 结尾。
6. 【强制】类型与中括号紧挨相连来表示数组。正例：`int[] arrayDemo`；反例：`int arrayDemo[]`。
7. 【强制】POJO 类中的布尔类型变量，都不要加 is 前缀，否则部分框架解析会引起序列化错误。
8. 【强制】包名统一使用小写，点分隔符之间有且仅有一个自然语义的英语单词。包名统一使用单数形式，但是类名如果有复数含义，类名可以使用复数形式。
9. 【强制】避免在子父类的成员变量之间、或者不同代码块的局部变量之间采用完全相同的命名，使可读性降低。子类与父类同名变量必须显式区分。
10. 【强制】杜绝完全不规范的缩写，避免望文不知义。反例：`AbstractClass` 缩写成 `AbsClass`。
11. 【推荐】为了达到代码自解释的目标，任何自定义编程元素在命名时，使用尽量完整的单词组合来表达其意。反例：`int a;` 的随意命名方式。
12. 【推荐】在常量与变量的命名时，表示类型的名词放在词尾，以提升辨识度。正例：`startTime` / `workQueue` / `nameList` / `TERMINATED_THREAD_COUNT`。
13. 【推荐】如果模块、接口、类、方法使用了设计模式，在命名时需体现出具体模式。正例：`public class OrderFactory;` `public class LoginProxy;`。
14. 【推荐】接口类中的方法和属性不要加任何修饰符号（public 也不要加），保持代码的简洁性，并加上有效的 Javadoc 注释。
15. 【参考】接口和实现类的命名规则：对于 Service 和 DAO 类，实现类用 Impl 后缀与接口区别，如 `CacheService` 与 `CacheServiceImpl`；如果是形容能力的接口名称，取对应的形容词，如 `AbstractTranslator` 实现 `Translatable` 接口。

### （二）常量定义

1. 【强制】不允许任何魔法值（即未经预先定义的常量）直接出现在代码中。
2. 【强制】在 long 或者 Long 赋值时，数值后使用大写的 L，不能是小写的 l，小写容易跟数字 1 混淆，造成误解。
3. 【推荐】不要使用一个常量类维护所有常量，要按常量功能进行归类，分开维护。
4. 【推荐】常量的复用层次有五层：跨应用共享常量、应用内共享常量、子工程内共享常量、包内共享常量、类内共享常量。根据使用范围放置在对应层次。
5. 【推荐】如果变量值仅在一个固定范围内变化用 enum 类型来定义。

### （三）代码格式

1. 【强制】如果是大括号内为空，则简洁地写成 `{}` 即可，大括号中间无需换行和空格；如果是非空代码块则：左大括号前不换行，左大括号后换行；右大括号前换行；右大括号后还有 else 等代码则不换行，表示终止的右大括号后必须换行。
2. 【强制】左小括号和右边相邻字符之间不出现空格；右小括号和左边相邻字符之间也不出现空格；而左大括号前需要加空格。
3. 【强制】if / for / while / switch / do 之间的缩进规则：任何二目、三目运算符的左右两边都需要加一个空格。
4. 【强制】采用 4 个空格缩进，禁止使用 tab 字符。
5. 【强制】单行字符数限制不超过 120 个，超出需要换行：第二行相对第一行缩进 4 个空格，从第三行开始不再继续缩进；运算符与下文一起换行；方法调用的点符号与下文一起换行；括号中的参数逗号后换行。
6. 【强制】IDE 的 text file encoding 设置为 UTF-8；IDE 中文件的换行符使用 Unix 格式，不要使用 Windows 格式。
7. 【推荐】单个方法的总行数不超过 80 行。
8. 【推荐】不同逻辑、不同语义、不同业务的代码之间插入一个空行分隔开来以提升可读性。任何情形，没有必要插入多个空行进行隔开。
9. 【强制】方法体内的执行语句组、变量的定义语句组、不同的业务逻辑之间或者不同的语义之间插入一个空行。相同业务逻辑和语义之间不需要插入空行。

### （四）OOP 规约

1. 【强制】避免通过一个类的对象引用访问此类的静态变量或静态方法，直接用类名来访问即可。
2. 【强制】所有的覆写方法，必须加 `@Override` 注解。
3. 【强制】相同参数类型，相同业务含义，才可以使用 Java 的可变参数，避免使用 Object。可变参数必须放置在参数列表的最后。
4. 【强制】外部正在调用或者二方库依赖的接口，不允许修改方法签名，避免对接口调用方产生影响。接口过时必须加 `@Deprecated` 注解，并清晰地说明采用的新接口或者新服务是什么。
5. 【强制】不能使用过时的类或方法。
6. 【强制】Object 的 equals 方法容易抛空指针异常，应使用常量或确定有值的对象来调用 equals。正例：`"test".equals(object);` 推荐使用 JDK7 引入的 `java.util.Objects#equals`。
7. 【强制】所有整型包装类对象之间值的比较，全部使用 equals 方法比较。Integer 缓存了 -128 至 127 的数值，`==` 比较在此区间外会失效。
8. 【强制】任何货币金额，均以最小货币单位且整型类型来进行存储；浮点数之间的等值判断，基本数据类型不能用 == 来比较，包装数据类型不能用 equals 来判断。
9. 【强制】BigDecimal 的等值比较应使用 `compareTo()` 方法，而不是 `equals()` 方法（equals 会比较值和精度，1.0 与 1.00 返回 false）。
10. 【强制】禁止使用构造方法 `BigDecimal(double)` 的方式把 double 值转化为 BigDecimal 对象，存在精度损失风险。优先推荐入参为 String 的构造方法，或使用 `BigDecimal.valueOf`。
11. 【强制】定义 POJO 类（DO / DTO / VO 等）时，不要设定任何属性默认值；不要对属性默认值进行假设，序列化时默认值可能被忽略。
12. 【强制】序列化类新增属性时，请不要修改 serialVersionUID 字段，避免反序列失败；如果完全不兼容升级，为了避免反序列化混乱，那么请修改 serialVersionUID 值。
13. 【强制】构造方法里面禁止加入任何业务逻辑，如果有初始化逻辑，请放在 init 方法中。
14. 【强制】POJO 类必须写 toString 方法。使用 IDE 中的工具自动生成即可。如果继承了另一个 POJO 类，注意在前面加一下 super.toString()。
15. 【推荐】使用索引访问用 String 的 split 方法得到的数组时，需做最后一个分隔符后有无内容的检查，否则会有抛 IndexOutOfBoundsException 的风险。
16. 【推荐】当一个类有多个构造方法，或者多个同名方法，这些方法应该按顺序放置在一起，便于阅读。
17. 【推荐】类内方法定义的顺序依次是：公有方法或保护方法 > 私有方法 > getter / setter 方法。
18. 【推荐】setter 方法中，参数名称与类成员变量名称一致，this.成员名 = 参数名。在 getter / setter 方法中，不要增加业务逻辑，增加排查问题的难度。
19. 【推荐】循环体内，字符串的连接方式，使用 StringBuilder 的 append 方法进行扩展。
20. 【推荐】final 可以声明类、成员变量、方法及本地变量。下列情况使用 final 关键字：不允许被继承的类；不允许修改引用的域对象；不允许被覆写的方法；不允许运行过程中重新赋值的局部变量。
21. 【推荐】慎用 Object 的 clone 方法来拷贝对象，对象的 clone 方法默认是浅拷贝。
22. 【推荐】类成员与方法访问控制从严：如果不允许外部直接通过 new 来创建对象，那么构造方法必须是 private；工具类不允许有 public 或 default 构造方法；类非 static 成员变量并且与子类共享，必须是 protected；类非 static 成员变量并且仅在本类使用，必须是 private；类 static 成员变量如果仅在本类使用，必须是 private；若是 static 成员变量，考虑是否为 final。

### （五）日期时间

1. 【强制】日期格式化时，传入 pattern 中表示年份统一使用小写的 y，大写 Y 表示 week year（当天所在的周属于的年份，跨年周会出错）。正例：`yyyy-MM-dd HH:mm:ss`。
2. 【强制】在日期格式中分清楚大写的 M 和小写的 m，大写的 H 和小写的 h 分别指代意义：表示月份用大写的 M；表示分钟则用小的 m；24 小时制用大写的 H；12 小时制的用小写的 h。
3. 【强制】获取当前毫秒数：`System.currentTimeMillis()`；而不是 `new Date().getTime()`。获取纳秒级时间用 `System.nanoTime()`。
4. 【强制】不允许在程序任何地方中使用：1）`java.sql.Date`；2）`java.sql.Time`；3）`java.sql.Timestamp`。一律使用 JDK8 的 `java.time` 包：`LocalDateTime` / `LocalDate` / `LocalTime` / `Instant`。
5. 【强制】禁止在程序中写死一年为 365 天，避免在公历闰年时出现日期转换错误或程序逻辑错误。
6. 【推荐】DateTimeFormatter 是线程安全的，可以定义为 static 使用；SimpleDateFormat 是线程不安全的类，一般不要定义为 static 变量，如果定义为 static，必须加锁，或者使用 DateUtils 工具类。

### （六）集合处理

1. 【强制】关于 hashCode 和 equals 的处理，遵循如下规则：只要覆写 equals，就必须覆写 hashCode；因为 Set 存储的是不重复的对象，依据 hashCode 和 equals 进行判断，所以 Set 存储的对象必须覆写这两种方法；如果自定义对象作为 Map 的键，那么必须覆写 hashCode 和 equals。
2. 【强制】判断所有集合内部的元素是否为空，使用 `isEmpty()` 方法，而不是 `size()==0` 的方式。
3. 【强制】在使用 `java.util.stream.Collectors` 类的 `toMap()` 方法转为 Map 集合时，一定要使用含有参数类型为 BinaryOperator、参数名为 mergeFunction 的方法，否则当出现相同 key 值时会抛出 IllegalStateException 异常。
4. 【强制】在使用 `java.util.stream.Collectors` 类的 `toMap()` 方法转为 Map 集合时，一定要注意当 value 为 null 时会抛 NPE 异常。
5. 【强制】ArrayList 的 subList 结果不可强转成 ArrayList，否则会抛出 ClassCastException 异常：subList 返回的是 ArrayList 的内部类 SubList。
6. 【强制】使用 Map 的方法 keySet() / values() / entrySet() 返回集合对象时，不可以对其进行添加元素操作，否则会抛出 UnsupportedOperationException 异常。
7. 【强制】Collections 类返回的对象，如 emptyList() / singletonList() 等都是 immutable list，不可对其进行添加或者删除元素的操作。
8. 【强制】在 subList 场景中，高度注意对父集合元素的增加或删除，均会导致子列表的遍历、增加、删除产生 ConcurrentModificationException 异常。
9. 【强制】使用集合转数组的方法，必须使用集合的 `toArray(T[] array)`，传入的是类型完全一致、长度为 0 的空数组。
10. 【强制】使用工具类 `Arrays.asList()` 把数组转换成集合时，不能使用其修改集合相关的方法，它的 add / remove / clear 方法会抛出 UnsupportedOperationException 异常。
11. 【强制】不要在 foreach 循环里进行元素的 remove / add 操作。remove 元素请使用 Iterator 方式（或 `removeIf`），如果并发操作，需要对 Iterator 对象加锁。
12. 【强制】在 JDK7 版本及以上，Comparator 实现类要满足自反性、传递性、对称性三个条件，不然 Arrays.sort、Collections.sort 会报 IllegalArgumentException 异常。
13. 【推荐】集合泛型定义时，在 JDK7 及以上，使用 diamond 语法或全省略。正例：`Map<String, String> userCache = new HashMap<>(16);`
14. 【推荐】集合初始化时，指定集合初始值大小。HashMap 使用 `new HashMap((int)(expectedSize / 0.75f) + 1)`，避免扩容。
15. 【推荐】使用 entrySet 遍历 Map 类集合 KV，而不是 keySet 方式进行遍历。keySet 其实是遍历了 2 次。
16. 【推荐】高度注意 Map 类集合 K / V 能不能存储 null 值的情况：HashMap（K、V 都可为 null）、Hashtable、ConcurrentHashMap、TreeMap（均不允许 null）。

### （七）并发处理

1. 【强制】获取单例对象需要保证线程安全，其中的方法也要保证线程安全。
2. 【强制】创建线程或线程池时请指定有意义的线程名称，方便出错时回溯。
3. 【强制】线程资源必须通过线程池提供，不允许在应用中自行显式创建线程。
4. 【强制】线程池不允许使用 Executors 去创建，而是通过 ThreadPoolExecutor 的方式，这样的处理方式让写的同学更加明确线程池的运行规则，规避资源耗尽的风险。FixedThreadPool 和 SingleThreadPool 允许的请求队列长度为 Integer.MAX_VALUE；CachedThreadPool 允许创建的线程数量为 Integer.MAX_VALUE。
5. 【强制】SimpleDateFormat 是线程不安全的类，一般不要定义为 static 变量，如果定义为 static，必须加锁，或者使用 DateUtils 工具类。
6. 【强制】必须回收自定义的 ThreadLocal 变量，尤其在线程池场景下，线程经常会被复用，如果不清理自定义的 ThreadLocal 变量，可能会影响后续业务逻辑和造成内存泄露等问题。尽量在代理中使用 try-finally 块进行回收。
7. 【强制】高并发时，同步调用应该去考量锁的性能损耗。能用无锁数据结构，就不要用锁；能锁区块，就不要锁整个方法体；能用对象锁，就不要用类锁。
8. 【强制】对多个资源、数据库表、对象同时加锁时，需要保持一致的加锁顺序，否则可能会造成死锁。
9. 【强制】在使用阻塞等待获取锁的方式中，必须在 try 代码块之外加锁，并且在加锁方法与 try 代码块之间没有任何可能抛出异常的方法调用，避免加锁成功后，在 finally 中无法解锁。
10. 【强制】在使用尝试机制来获取锁的方式中，进入业务代码块之前，必须先判断当前线程是否持有锁。锁的释放规则与锁的阻塞等待方式相同。
11. 【强制】并发修改同一记录时，避免更新丢失，需要加锁。要么在应用层加锁，要么在缓存加锁，要么在数据库层使用乐观锁，使用 version 作为更新依据。如果每次访问冲突概率小于 20%，推荐使用乐观锁，否则使用悲观锁。
12. 【强制】多线程并行处理定时任务时，Timer 运行多个 TimeTask 时，只要其中之一没有捕获抛出的异常，其它任务便会自动终止运行。使用 ScheduledExecutorService 则没有这个问题。
13. 【推荐】资金相关的金融敏感信息，使用悲观锁策略。乐观锁在获得锁的同时已经完成了更新操作，校验逻辑容易出现漏洞。
14. 【推荐】使用 CountDownLatch 进行异步转同步操作，每个线程退出前必须调用 countDown 方法，线程执行代码注意 catch 异常，确保 countDown 方法被执行到，避免主线程无法执行至 await 方法，直到超时才返回结果。
15. 【推荐】避免 Random 实例被多线程使用，虽然共享该实例是线程安全的，但会因竞争同一 seed 导致的性能下降。在 JDK7 之后，可以直接使用 API ThreadLocalRandom。
16. 【推荐】通过双重检查锁（double-checked locking）实现延迟初始化存在隐患，需要将目标属性声明为 volatile 型。
17. 【参考】volatile 解决多线程内存不可见问题。对于一写多读，是可以解决变量同步问题，但是如果多写，同样无法解决线程安全问题。
18. 【参考】HashMap 在容量不够进行 resize 时由于高并发可能出现死链，导致 CPU 飙升，在开发过程中注意规避该风险。
19. 【参考】ThreadLocal 对象使用 static 修饰，ThreadLocal 无法解决共享对象的更新问题。

### （八）控制语句

1. 【强制】在一个 switch 块内，每个 case 要么通过 continue / break / return 等来终止，要么注释说明程序将继续执行到哪一个 case 为止；在一个 switch 块内，都必须包含一个 default 语句并且放在最后，即使它什么代码也没有。
2. 【强制】当 switch 括号内的变量类型为 String 并且此变量为外部参数时，必须先进行 null 判断。
3. 【强制】在 if / else / for / while / do 语句中必须使用大括号。即使只有一行代码，避免采用单行的编码方式：`if (condition) statements;`。
4. 【强制】在高并发场景中，避免使用"等于"判断作为中断或退出的条件，如果并发控制没有处理好，容易产生等值判断被"击穿"的情况，应使用大于或小于的区间判断条件来代替。
5. 【推荐】表达异常的分支时，少用 if-else 方式，可以改写成卫语句（guard clauses）：
   ```java
   if (condition) { ... return obj; }
   // 接着写 else 的业务逻辑代码;
   ```
   说明：如果非使用 `if()...else if()...else...` 方式表达逻辑，避免后续代码维护困难，【强制】请勿超过 3 层。
6. 【推荐】除常用方法（如 getXxx / isXxx）等外，不要在条件判断中执行其它复杂的语句，将复杂逻辑判断的结果赋值给一个有意义的布尔变量名，以提高可读性。
7. 【推荐】不要在其它表达式（尤其是条件表达式）中，插入赋值语句。
8. 【推荐】循环体中的语句要考量性能，以下操作尽量移至循环体外处理：定义对象、变量；获取数据库连接；进行不必要的 try-catch 操作。
9. 【参考】下列情形，需要进行参数校验：调用频次低的方法；执行时间开销很大的方法；需要极高稳定性和可用性的方法；对外提供的开放接口；敏感权限入口。
10. 【参考】下列情形，不需要进行参数校验：极有可能被循环调用的方法（但在方法说明里必须注明）；底层调用频度比较高的方法；声明成 private 只会被自己代码所调用的方法。

### （九）注释规约

1. 【强制】类、类属性、类方法的注释必须使用 Javadoc 规范，使用 `/** 内容 */` 格式，不得使用 `// xxx` 方式。
2. 【强制】所有的抽象方法（包括接口中的方法）必须要用 Javadoc 注释、除了返回值、参数、异常说明外，还必须指出该方法做什么事情，实现什么功能。
3. 【强制】所有的类都必须添加创建者和创建日期。
4. 【强制】方法内部单行注释，在被注释语句上方另起一行，使用 `//` 注释。方法内部多行注释使用 `/* */` 注释，注意与代码对齐。
5. 【强制】所有的枚举类型字段必须要有注释，说明每个数据项的用途。
6. 【推荐】与其"半吊子"英文来注释，不如用中文注释把问题说清楚。专有名词与关键字保持英文原文即可。
7. 【推荐】代码修改的同时，注释也要进行相应的修改，尤其是参数、返回值、异常、核心逻辑等的修改。
8. 【参考】谨慎注释掉代码。在上方详细说明，而不是简单地注释掉。如果无用，则删除。
9. 【参考】对于注释的要求：第一、能够准确反映设计思想和代码逻辑；第二、能够描述业务含义，使别的程序员能够迅速了解到代码背后的信息。好的命名、代码结构是自解释的，注释力求精简准确、表达到位。
10. 【参考】特殊注释标记，请注明标记人与标记时间：`// TODO: (姓名, 时间) 待办事项`、`// FIXME: (姓名, 时间) 待修复问题`。

### （十）前后端规约

1. 【强制】前后端交互的 API，需要明确协议、域名、路径、请求方法、请求内容、状态码、响应体。
2. 【强制】前后端数据列表相关的接口返回，如果为空，则返回空数组 `[]` 或空集合 `{}`，以此减少前端很多琐碎的 null 判断。
3. 【强制】服务端发生错误时，返回给前端的响应信息必须包含 HTTP 状态码，errorCode、errorMessage、用户提示信息四个部分。
4. 【强制】在前后端交互的 JSON 格式数据中，所有的 key 必须为小写字母开始的 lowerCamelCase 风格，符合英文表达习惯，且表意完整。
5. 【强制】errorMessage 是前后端错误追踪机制的体现，可以在前端输出到 type="hidden" 文字类控件中，或者自定义系统的日志中，方便快速定位问题。
6. 【强制】对于需要使用超大整数的场景，服务端一律使用 String 字符串类型返回，禁止使用 Long 类型（JS 的 Number 只能安全表示 -2^53 到 2^53）。
7. 【强制】HTTP 请求通过 body 传递内容时，必须控制长度，超出后头的部分就会被截掉。
8. 【推荐】服务端返回的数据，使用 JSON 而非 XML 格式。
9. 【推荐】前后端的时间格式统一为 `"yyyy-MM-dd HH:mm:ss"`，统一为 GMT。

### （十一）其它

1. 【强制】在使用正则表达式时，利用好其预编译功能，可以有效加快正则匹配速度。不要在方法体内定义：`Pattern pattern = Pattern.compile("规则");`。
2. 【强制】避免用 Apache Beanutils 进行属性的 copy（性能差）。优先使用 cglib 的 BeanCopier 或 MapStruct。
3. 【强制】velocity 调用 POJO 类的属性时，直接使用属性名取值即可，模板引擎会自动按规范调用 POJO 的 getXxx()，如果是 boolean 基本数据类型变量，会自动调用 isXxx() 方法。
4. 【强制】后台输送给页面的变量必须加 `$!{var}` —— 中间的感叹号（若 var 为 null 或不存在，显示为空字符串而非 `$var`）。
5. 【强制】注意 `Math.random()` 这个方法返回是 double 类型，注意取值的范围 0 ≤ x < 1（能够取到零值，注意除零异常）。
6. 【推荐】不要捕获 Java 类库中定义的继承自 RuntimeException 的运行时异常类，如 IndexOutOfBoundsException / NullPointerException，这类异常完全可预检，应通过预检查来规避。
7. 【推荐】接口入参保护，这种场景适用于：用于批量操作、远程调用的入口。

---

## 二、异常日志

### （一）错误码

1. 【强制】错误码的制定原则：快速溯源、沟通标准化。错误码不体现版本号和错误等级信息。
2. 【强制】错误码为字符串类型，共 5 位，分成两个部分：错误产生来源 + 四位数字编号。错误产生来源分为 A/B/C：A 表示错误来源于用户；B 表示错误来源于当前系统；C 表示错误来源于第三方服务。
3. 【强制】编号不与公司业务架构，不与组织架构挂钩，以先到先得的方式进行申请。
4. 【强制】错误码使用者避免随意定义新的错误码。尽可能在原有错误码附表中找到语义相同或者相近的错误码在代码中使用即可。
5. 【强制】错误码不能直接输出给用户作为提示信息使用，需进行脱敏加工。

### （二）异常处理

1. 【强制】Java 类库中定义的可以通过预检查方式规避的 RuntimeException 异常不应该通过 catch 的方式来处理，比如：NullPointerException、IndexOutOfBoundsException 等等。
2. 【强制】异常不要用来做流程控制，条件控制。异常设计的初衷是解决程序运行中的各种意外情况，且异常的处理效率比条件判断方式要低很多。
3. 【强制】catch 时请分清稳定代码和非稳定代码，稳定代码指的是无论如何不会出错的代码。对于非稳定代码的 catch 尽可能进行区分异常类型，再做对应的异常处理。
4. 【强制】捕获异常是为了处理它，不要捕获了却什么都不处理而抛弃之，如果不想处理它，请将该异常抛给它的调用者。最外层的业务使用者，必须处理异常，将其转化为用户可以理解的内容。
5. 【强制】事务场景中，抛出异常被 catch 后，如果需要回滚，一定要注意手动回滚事务。
6. 【强制】finally 块必须对资源对象、流对象进行关闭，有异常也要做 try-catch。如果 JDK7 及以上，可以使用 try-with-resources 方式。
7. 【强制】不要在 finally 块中使用 return（return 会丢弃异常信息，且会导致 try 块中的 return 不生效）。
8. 【强制】捕获异常与抛异常，必须是完全匹配，或者捕获异常是抛异常的父类。
9. 【强制】在调用 RPC、二方包、或动态生成类的相关方法时，捕捉异常必须使用 Throwable 类来进行拦截。
10. 【推荐】方法的返回值可以为 null，不强制返回空集合，或者空对象等，必须添加注释充分说明什么情况下会返回 null 值。防止 NPE 是调用方的责任。
11. 【推荐】防止 NPE，是程序员的基本修养，注意 NPE 产生的场景：返回类型为基本数据类型，return 包装数据类型的对象时，自动拆箱有可能产生 NPE；数据库的查询结果可能为 null；集合里的元素即使 isNotEmpty，取出的数据元素也可能为 null；远程调用返回对象时，一律要求进行空指针判断，防止 NPE；对于 Session 中获取的数据，建议进行 NPE 检查；级联调用 `obj.getA().getB().getC()` 易产生 NPE。
12. 【推荐】定义时区分 unchecked / checked 异常，避免直接抛出 `new RuntimeException()`，更不允许抛出 Exception 或者 Throwable，应使用有业务含义的自定义异常。推荐业界已定义过的自定义异常，如 DAOException / ServiceException 等。
13. 【参考】在代码中使用"抛异常"还是"返回错误码"，对于公司外的 http / api 开放接口必须使用"错误码"；而应用内部推荐异常抛出；跨应用间 RPC 调用优先考虑使用 Result 方式，封装 isSuccess() 方法、"错误码"、"错误简短信息"；而应用内部推荐异常抛出。

### （三）日志规约

1. 【强制】应用中不可直接使用日志系统（Log4j、Logback）中的 API，而应依赖使用日志框架（SLF4J、JCL——Jakarta Commons Logging）中的 API，使用门面模式的日志框架，有利于维护和各个类的日志处理方式统一。
2. 【强制】所有日志文件至少保存 15 天，因为有些异常具备以"周"为频次发生的特点。
3. 【强制】应用中的扩展日志（如打点、临时监控、访问日志等）命名方式：appName_logType_logName.log。
4. 【强制】在日志输出时，字符串变量之间的拼接使用占位符的方式。正例：`logger.debug("Processing trade with id: {} and symbol: {}", id, symbol);`
5. 【强制】对于 trace / debug / info 级别的日志输出，必须进行日志级别的开关判断。
6. 【强制】避免重复打印日志，浪费磁盘空间，务必在日志配置文件中设置 additivity=false。
7. 【强制】生产环境禁止直接使用 System.out 或 System.err 输出日志或使用 e.printStackTrace() 打印异常堆栈。
8. 【强制】异常信息应该包括两类信息：案发现场信息和异常堆栈信息。如果不处理，那么通过关键字 throws 往上抛出。正例：`logger.error("inputParams:{} and errorMessage:{}", 各类参数或者对象 toString(), e);`
9. 【推荐】谨慎地记录日志。生产环境禁止输出 debug 日志；有选择地输出 info 日志；如果使用 warn 来记录刚上线时的业务行为信息，一定要注意日志输出量的问题，避免把服务器磁盘撑爆，并记得及时删除这些观察日志。
10. 【推荐】可以使用 warn 日志级别来记录用户输入参数错误的情况，避免用户投诉时，无所适从。注意日志输出的级别，error 级别只记录系统逻辑出错、异常等重要的错误信息。如非必要，请不要在此场景打出 error 级别。
11. 【推荐】尽量用英文来描述日志错误信息，如果日志中的错误信息用英文描述不清楚的话使用中文描述即可，否则容易产生歧义。

---

## 三、单元测试

1. 【强制】好的单元测试必须遵守 AIR 原则：Automatic（自动化）、Independent（独立性）、Repeatable（可重复）。
2. 【强制】单元测试应该是全自动执行的，并且非交互式的。测试用例通常是被定期执行的，执行过程必须完全自动化才有意义。
3. 【强制】保持单元测试的独立性。为了保证单元测试稳定可靠且便于维护，单元测试用例之间决不能互相调用，也不能依赖执行的先后次序。
4. 【强制】单元测试是可以重复执行的，不能受到外界环境的影响。单元测试通常会被放到持续集成中，每次有代码 check in 时单元测试都会被执行。
5. 【强制】对于单元测试，要保证测试粒度足够小，有助于精确定位问题。单测粒度至多是类级别，一般是方法级别。
6. 【强制】核心业务、核心应用、核心模块的增量代码确保单元测试通过。
7. 【强制】单元测试代码必须写在如下工程目录：`src/test/java`，不允许写在业务代码目录下。
8. 【推荐】单元测试的基本目标：语句覆盖率达到 70%；核心模块的语句覆盖率和分支覆盖率都要达到 100%。
9. 【推荐】编写单元测试代码遵守 BCDE 原则：Border（边界值）、Correct（正确的输入）、Design（与设计文档相结合）、Error（强制错误信息输入）。
10. 【推荐】对于数据库相关的查询、更新、删除等操作，不能假设数据库里的数据是存在的，或者直接操作数据库把数据插入进去，请使用程序插入或者导入数据的方式来准备数据。
11. 【推荐】和数据库相关的单元测试，可以设定自动回滚机制，不给数据库造成脏数据。
12. 【推荐】对于不可测的代码在适当的时机做必要的重构，使代码变得可测，避免为了达到测试要求而书写不规范的测试代码。
13. 【推荐】在设计评审阶段，开发人员需要和测试人员一起确定单元测试范围，单元测试最好覆盖所有测试用例（UC）。
14. 【推荐】单元测试作为一种质量保障手段，在项目提测前完成单元测试，不建议项目发布后补充单元测试用例。
15. 【参考】不要对单元测试存在如下误解：那是测试同学干的事情；单元测试代码是多余的；单元测试代码不需要维护；单元测试与线上故障没有辩证关系。

---

## 四、安全规约

1. 【强制】隶属于用户个人的页面或者功能必须进行权限控制校验。防止没有做水平权限校验就可随意访问、修改、删除别人的数据。
2. 【强制】用户敏感数据禁止直接展示，必须对展示数据进行脱敏。如：手机号码需显示为 `158****9119`，隐藏中间 4 位。
3. 【强制】用户输入的 SQL 参数严格使用参数绑定或者 METADATA 字段值限定，防止 SQL 注入，禁止字符串拼接 SQL 访问数据库。
4. 【强制】用户请求传入的任何参数必须做有效性验证。忽略参数校验可能导致：page size 过大导致内存溢出、恶意 order by 导致数据库慢查询、缓存击穿、SSRF、任意重定向、SQL 注入、反序列化注入、正则输入源串拒绝服务 ReDoS。
5. 【强制】禁止向 HTML 页面输出未经安全过滤或未正确转义的用户数据。
6. 【强制】表单、AJAX 提交必须执行 CSRF 安全验证。
7. 【强制】URL 外部重定向传入的目标地址必须执行白名单过滤。
8. 【强制】在使用平台资源，譬如短信、邮件、电话、下单、支付，必须实现正确的防重放的机制，如数量限制、疲劳度控制、验证码校验，避免被滥刷而导致资损。
9. 【推荐】发贴、评论、发送即时消息等用户生成内容的场景必须实现防刷、文本内容违禁词过滤等风控策略。

---

## 五、MySQL 数据库

### （一）建表规约

1. 【强制】表达是与否概念的字段，必须使用 is_xxx 的方式命名，数据类型是 unsigned tinyint（1 表示是，0 表示否）。注意：POJO 类中的任何布尔类型的变量，都不要加 is 前缀，需要在 `<resultMap>` 中设置 is_xxx 到 xxx 的映射关系。
2. 【强制】表名、字段名必须使用小写字母或数字，禁止出现数字开头，禁止两个下划线中间只出现数字。说明：MySQL 在 Windows 下不区分大小写，但在 Linux 下默认是区分大小写。
3. 【强制】表名不使用复数名词。
4. 【强制】禁用保留字，如 desc、range、match、delayed 等。
5. 【强制】主键索引名为 pk_字段名；唯一索引名为 uk_字段名；普通索引名则为 idx_字段名。
6. 【强制】小数类型为 decimal，禁止使用 float 和 double（float 和 double 在存储的时候存在精度损失的问题）。
7. 【强制】如果存储的字符串长度几乎相等，使用 char 定长字符串类型。
8. 【强制】varchar 是可变长字符串，不预先分配存储空间，长度不要超过 5000，如果存储长度大于此值，定义字段类型为 text，独立出来一张表，用主键来对应，避免影响其它字段索引效率。
9. 【强制】表必备三字段：id（必为主键，类型为 bigint unsigned，单表时自增、步长为 1）、create_time、update_time（类型均为 datetime，前者主动式创建，后者被动式更新）。
10. 【强制】在数据库中不能使用物理删除操作，要使用逻辑删除（is_deleted）。
11. 【推荐】表的命名最好是遵循"业务名称_表的作用"。正例：alipay_task / force_project / trade_config。
12. 【推荐】库名与应用名称尽量一致。
13. 【推荐】如果修改字段含义或对字段表示的状态追加时，需要及时更新字段注释。
14. 【推荐】字段允许适当冗余，以提高查询性能，但必须考虑数据一致。冗余字段应遵循：不是频繁修改的字段；不是唯一索引的字段；不是 varchar 超长字段，更不能是 text 字段。
15. 【推荐】单表行数超过 500 万行或者单表容量超过 2GB，才推荐进行分库分表。
16. 【参考】合适的字符存储长度，不但节约数据库表空间、节约索引存储，更重要的是提升检索速度。

### （二）索引规约

1. 【强制】业务上具有唯一特性的字段，即使是组合字段，也必须建成唯一索引。
2. 【强制】超过三个表禁止 join。需要 join 的字段，数据类型保持绝对一致；多表关联查询时，保证被关联的字段需要有索引。
3. 【强制】在 varchar 字段上建立索引时，必须指定索引长度，没必要对全字段建立索引，根据实际文本区分度决定索引长度。
4. 【强制】页面搜索严禁左模糊或者全模糊，如果需要请走搜索引擎来解决。
5. 【推荐】如果有 order by 的场景，请注意利用索引的有序性。order by 最后的字段是组合索引的一部分，并且放在索引组合顺序的最后，避免出现 file_sort 的情况，影响查询性能。
6. 【推荐】利用覆盖索引来进行查询操作，避免回表。
7. 【推荐】利用延迟关联或者子查询优化超多分页场景。MySQL 并不是跳过 offset 行，而是取 offset+N 行，然后返回放弃前 offset 行，返回 N 行。正例：`SELECT a.* FROM 表1 a, (SELECT id FROM 表1 WHERE 条件 LIMIT 100000,20) b WHERE a.id=b.id`。
8. 【推荐】SQL 性能优化的目标：至少要达到 range 级别，要求是 ref 级别，如果可以是 consts 最好。
9. 【推荐】建组合索引的时候，区分度最高的在最左边。存在非等号和等号混合判断条件时，在建索引时，请把等号条件的列前置。
10. 【推荐】防止因字段类型不同造成的隐式转换，导致索引失效。
11. 【参考】创建索引时避免有如下极端误解：索引越多越好（索引会拖慢更新和插入）；过早优化，在不了解系统的情况下进行优化。

### （三）SQL 语句

1. 【强制】不要使用 count(列名) 或 count(常量) 来替代 count(*)，count(*) 是 SQL92 定义的标准统计行数的语法，跟数据库无关，跟 NULL 和非 NULL 无关。
2. 【强制】count(distinct col) 计算该列除 NULL 之外的不重复行数，注意 count(distinct col1, col2) 如果其中一列全为 NULL，那么即使另一列有不同的值，也返回为 0。
3. 【强制】当某一列的值全是 NULL 时，count(col) 的返回结果为 0，但 sum(col) 的返回结果为 NULL，因此使用 sum() 时需注意 NPE 问题。
4. 【强制】使用 ISNULL() 来判断是否为 NULL 值。NULL 与任何值的直接比较都为 NULL。
5. 【强制】代码中写分页查询逻辑时，若 count 为 0 应直接返回，避免执行后面的分页语句。
6. 【强制】不得使用外键与级联，一切外键概念必须在应用层解决。外键与级联更新适用于单机低并发，不适合分布式、高并发集群；级联更新是强阻塞，存在数据库更新风暴的风险；外键影响数据库的插入速度。
7. 【强制】禁止使用存储过程，存储过程难以调试和扩展，更没有移植性。
8. 【强制】对于数据库中表记录的查询和变更，只要涉及多个表，都需要在列名前加表的别名（或表名）进行限定。对多表进行查询记录、更新记录、删除记录时，如果出现操作列名限定不明确的情况，MySQL 会抛出异常。
9. 【推荐】SQL 语句中表的别名前应加 as（虽然不加也可以执行，但不推荐），并且别名应带有明确业务含义。
10. 【推荐】in 操作能避免则避免，若实在避免不了，需要仔细评估 in 后边的集合元素数量，控制在 1000 个之内。
11. 【参考】如果有国际化需要，所有的字符存储与表示，均采用 utf8 字符集（注意与 utf8mb4 的区别），那么字符计数方法需要注意。
12. 【参考】TRUNCATE TABLE 比 DELETE 速度快，且使用的系统和事务日志资源少，但 TRUNCATE 无事务且不触发 trigger，有可能造成事故，故不建议在开发代码中使用此语句。

### （四）ORM 映射

1. 【强制】在表查询中，一律不要使用 * 作为查询的字段列表，需要哪些字段必须明确写明。
2. 【强制】POJO 类的布尔属性不能加 is，而数据库字段必须加 is_，要求在 resultMap 中进行字段与属性之间的映射。
3. 【强制】不要用 resultClass 当返回参数，即使所有类属性名与数据库字段一一对应，也需要定义 `<resultMap>`；反过来，每一个表也必然有一个与之对应的 POJO 类。
4. 【强制】sql.xml 配置参数使用：`#{}`、`#param#`，不要使用 `${}`（此种方式容易出现 SQL 注入）。
5. 【强制】iBATIS 自带的 queryForList(String statementName, int start, int size) 不推荐使用（取出所有记录再截取），应改造为在 sql.xml 中用 limit 实现分页。
6. 【强制】不允许直接拿 HashMap 与 Hashtable 作为查询结果集的输出。
7. 【强制】更新数据表记录时，必须同时更新记录对应的 update_time 字段值为当前时间。
8. 【推荐】不要写一个大而全的数据更新接口。传入为 POJO 类时，不管是不是自己的目标更新字段，都进行 update table set c1=value1,c2=value2... 这是不对的。执行 SQL 时，不要更新无改动的字段，一是易出错；二是效率低；三是增加 binlog 存储。
9. 【参考】`@Transactional` 事务不要滥用。事务会影响数据库的 QPS，另外使用事务的地方需要考虑各方面的回滚方案，包括缓存回滚、搜索引擎回滚、消息补偿、统计修正等。
10. 【参考】`<isEqual>` 中的 compareValue 是与属性值对比的常量，一般是数字，表示相等时带上此条件；`<isNotEmpty>` 表示不为空且不为 null 时执行；`<isNotNull>` 表示不为 null 值时执行。

---

## 六、工程结构

### （一）应用分层

1. 【推荐】图中默认上层依赖于下层，箭头关系表示可直接依赖：开放接口层 → Web 层 → Service 层 → Manager 层 → DAO 层 → 外部接口或平台。
2. 【参考】分层领域模型规约：
   - DO（Data Object）：此对象与数据库表结构一一对应，通过 DAO 层向上传输数据源对象。
   - DTO（Data Transfer Object）：数据传输对象，Service 或 Manager 向外传输的对象。
   - BO（Business Object）：业务对象，可以由 Service 层输出的封装业务逻辑的对象。
   - Query：数据查询对象，各层接收上层的查询请求。注意超过 2 个参数的查询封装，禁止使用 Map 类来传输。
   - VO（View Object）：显示层对象，通常是 Web 向模板渲染引擎层传输的对象。
   - AO（Application Object）：应用对象，在 Web 层与 Service 层之间抽象的复用对象模型，极为贴近展示层，复用度不高。

### （二）二方库依赖

1. 【强制】定义 GAV 遵从以下规则：GroupID 格式 `com.{公司/BU}.业务线.[子业务线]`，最多 4 级；ArtifactID 格式 `产品线名-模块名`；Version 见下条。
2. 【强制】二方库版本号命名方式：主版本号.次版本号.修订号。
3. 【强制】线上应用不要依赖 SNAPSHOT 版本（安全类除外）；正式发布的类库必须先去中央仓库进行查证，使版本号有延续性，且正式版本号不允许覆盖升级。
4. 【强制】二方库里的配置项变更，至少需要提前 24 小时通知调用方。
5. 【推荐】所有 pom 文件中的依赖声明放在 `<dependencies>` 语句块中，所有版本仲裁放在 `<dependencyManagement>` 语句块中。
6. 【推荐】二方库不要有配置项，最低限度不要再增加配置项。

### （三）服务器

1. 【推荐】高并发服务器建议调小 TCP 协议的 time_wait 超时时间。
2. 【推荐】调大服务器所支持的最大文件句柄数（File Descriptor，简写为 fd）。
3. 【推荐】给 JVM 环境参数设置 `-XX:+HeapDumpOnOutOfMemoryError` 参数，让 JVM 碰到 OOM 场景时输出 dump 信息。
4. 【参考】服务器内部重定向必须使用 forward；外部重定向地址必须使用 URL Broker 生成，否则线上维护成本极高，且有安全风险。

---

## 七、设计规约

1. 【强制】存储方案和底层数据结构的设计获得评审一致通过，并沉淀成为文档。
2. 【强制】在需求分析阶段，如果与系统交互的 User 超过一类并且相关的 Use Case 超过 5 个，使用用例图来表达更加清晰的结构化需求。
3. 【强制】如果某个业务对象的状态超过 3 个，使用状态图来表达并且明确状态变化的各个触发条件。
4. 【强制】如果系统中某个功能的调用链路上的涉及对象超过 3 个，使用时序图来表达并且明确各环节的输入与输出。
5. 【强制】如果系统中模型类超过 5 个，并且存在复杂的依赖关系，使用类图来表达并且明确类之间的关系。
6. 【强制】如果系统中超过 2 个对象之间存在协作关系，并且需要表示复杂的处理流程，使用活动图来表示。
7. 【推荐】系统设计时要准确识别出弱依赖，并针对性地设计降级和应急预案，保证核心系统正常可用。
8. 【推荐】系统架构设计时，充分利用现有的开源组件和云服务，避免重复造轮子。
9. 【推荐】系统架构设计时，警惕瀑布式需求造成的系统建设不可持续，要有预见性地设计。
10. 【参考】设计文档的终极目标是：系统的总体设计、模块的划分、接口的输入输出、数据模型、核心算法以及未来的可扩展性。好的设计文档一定是层次清晰、图文并茂、文字精简。

---

## 八、项目定制规约（在手册之上叠加的本项目硬性约定）

> 以下四条为项目个性化约定，优先级高于手册的通用表述，与手册不冲突。

1. 【强制】**简洁优先，拒绝过度防御**：入口校验一次（参数合法性由 Bean Validation 在 Controller 边界完成），内部信任调用，不重复判空；不写"以防万一"的防御性死代码；不为"以后可能用到"预留抽象。允许的防御仅两类：业务规则校验（抛业务异常）、外部不可信输入。
2. 【强制】**持久层分流**：单表增删改查一律使用 MyBatis-Plus（`LambdaQueryWrapper` / `selectById` / `updateById` / `saveBatch` / `Page`）；SQL 中出现 JOIN 时必须手写 MyBatis，且**一律写入 `resources/mapper/*.xml`**，Mapper 接口上禁止 `@Select` / `@Insert` / `@Update` / `@Delete` 注解。
3. 【强制】**DTO / VO 写法**：
   - DTO：类名 `XxxRequestDTO`，`@Data` + 逐字段 Bean Validation 注解（`@NotNull` / `@NotBlank` / `@Size` / `@Pattern`），message 写用户可读的提示；Controller 入参必须 `@Valid`。
   - VO：类名 `XxxVO`，字段少且固定用 `@Data + @AllArgsConstructor`，字段多用 `@Data + @Builder`；VO 中禁止出现 Entity 类型字段。
   - Entity（DO）禁止作为接口出入参对外暴露。
4. 【强制】**禁止随意抽取私有方法**：一段逻辑只被调用一次时，直接写在调用处的方法体内，保持代码从上往下一次读完，不要为了"看起来整齐"把方法拆成一堆只被调用一次的私有方法，强迫阅读者来回跳转。**只有出现真正的重复代码（两处及以上相同逻辑）时，才允许抽取私有方法**；另一个例外是逻辑块过长且能用一个动词短语准确命名、抽走能让主流程一眼看清的情况——此时必须配注释说明为什么拆。

---

## 九、微服务开发规约

> 后端已按业务拆为 gateway + auth / question / exam / report 五个可部署进程，业务域在 `server/` 下各占一个 `survey-{域}-service/`，下分 client 与 server。
> 数据库仍是一个库。下表是判定归属的唯一依据，越界即打回。

**模块与服务归属**

| 模块 | 端口 | 拥有的表 |
|---|---|---|
| survey-gateway-service | 8190 | 无（只做鉴权与路由） |
| survey-auth-service-server | 8191 | sys_user、exam_user、exam_role、exam_role_questionnaire |
| survey-question-service-server | 8192 | questionnaire、question、question_rule |
| survey-exam-service-server | 8193 | answer |
| survey-report-service-server | 8194 | 无（只调别人的聚合接口） |

### （一）服务边界与数据归属

1. 【强制】**一表一主**：一张表只能有一个服务读写。其他服务不得直连该表、不得复制它的 Entity / Mapper、不得写针对它的 SQL。需要数据就调对方接口。
2. 【强制】本服务的 SQL 只碰自己的表；不许为了"顺手查一下"去 JOIN 别人的表。需要别人的数据就调对方接口。
3. 【强制】服务只扫自己的包（`com.guizhou.survey.{模块}`），禁止 `scanBasePackages = "com.guizhou.survey"` —— 那等于把别的服务的 Controller 一起装进来，边界当场失效。

### （二）跨服务调用

4. 【强制】跨服务调用只能用对方的 `xxx-client` 模块里的 Feign Client（如 `QuestionClient` / `AuthClient` / `AnswerClient`），禁止自建 RestTemplate / WebClient / HttpClient 绕过契约。
5. 【强制】**聚合下沉**：统计、汇总类需求由数据所属服务提供 `/inner/**` 聚合接口，调用方不得把明细全量拉回本地再算。反例：把 27 万行 answer 拉到 report 服务里循环。
6. 【强制】`/inner/**` 不配网关路由（外部不可达），且必须由 `InnerAuthInterceptor` 成对校验 `X-Internal-Caller`（调用方身份名）+ `X-Internal-Token`（凭据表 `survey.inner.tokens` 里该 caller 的条目）；凭据由 `FeignInnerRequestInterceptor` 自动注入，业务代码不手写这两个头。
7. 【强制】Feign 必须配 `connect-timeout` / `read-timeout`（见各服务 `application.yml`）。不配等于默认无限等待，一个卡死的上游能拖垮整条调用链。重试策略用 `survey-common` 的 `SurveyRetryer`（只对 GET 重试、最多 3 次，写请求直接抛错走降级）—— Feign 默认策略会对**所有**请求重试 5 次，写操作重试就是重复提交，禁止恢复默认。
8. 【强制】跨服务返回值一律是 `Result<T>`，调用方用 `Result#orThrow()` 取数据 —— 上游的错误码与提示原样穿透，不要在调用点各写一遍 if 判断。
9. 【推荐】单个请求的跨服务调用不超过 2 跳；超过说明边界划错了，回来重新划。

### （三）身份传递

10. 【强制】**JWT 只在网关解析**。下游服务一律从 `X-User-Info` 头还原身份（`UserContextInterceptor` 已自动完成），禁止在服务里再解析 Authorization、再连一次 Redis 验会话。
11. 【强制】网关必须先删除客户端传入的 `X-User-Info` / `X-Internal-Token`，再写入自己的值。漏了这一步，任何人加一个请求头就能冒充管理员。
12. 【强制】端隔离（答卷者只能访问 `/api/exam/**`）在网关执行；服务内部不得以"反正网关卡住了"为由省略 `role` 判断 —— 涉及主键语义的地方（`sys_user.id` 与 `exam_user.id` 会重号）照样要判。

### （四）代码结构

13. 【强制】**出入参全部放在 `xxx-client` 模块**：Feign 接口、`dto/`（`XxxRequestDTO` 与跨服务 `XxxDTO`）、`vo/`（`XxxVO`）都在里面，server 只留 Entity / Mapper / Service / Controller。理由：契约先行 —— 别人看一个 client 模块就知道这个服务能给他什么；server 只负责实现，不重复定义形状。
14. 【强制】**命名按"是不是可部署单元"分**：
    - 可部署的进程一律以 `-service` 结尾 —— 网关 `survey-gateway-service`，业务域 `survey-{域}-service/{域}-service-client` 与 `survey-{域}-service-server`（如 `survey-auth-service/survey-auth-service-server`）；各域平铺在 `server/` 下，不建中间分组目录。
    - 库不以 `-service` 结尾 —— 公共库就叫 `survey-common`。
    - 包名 `com.guizhou.survey.{模块}`（client 在 `.client` 子包，出入参在 `.client.dto` / `.client.vo`）；`spring.application.name` 与 `@FeignClient` 的 `name` 必须与模块名一字不差。
15. 【强制】三种模型按用途分开命名，不许混用：跨服务传参 `XxxDTO`（不带 Request/Response 后缀，只放调用方真正需要的字段）；前端入参 `XxxRequestDTO`（带 Bean Validation 注解与中文 message）；前端出参 `XxxVO`。三者都放在 client 模块里，server 里不再出现 `dto/` `vo/` 目录。
16. 【强制】client 模块对第三方依赖保持最小：校验注解只引 `jakarta.validation:jakarta.validation-api`、序列化注解只引 `jackson-annotations`，**不要引 `spring-boot-starter-*`** —— 那是给 server 的，引进来等于把自动装配强推给每个引用契约的服务。
17. 【强制】新增业务域必须同时建 `-client` 与 `-server`；`-client` 只在真有上游要调时才建（report 目前就没有），不为"将来可能"预先铺路。

### （五）一致性与配置

18. 【强制】不引入分布式事务（Seata 等）。跨服务的写操作靠"本地事务 + 业务幂等 + 补偿"解决；确实需要强一致的场景，说明边界是不是拆错了。
19. 【强制】配置分两层，不许混：
    - **本地只留引导**。`application.yml` 放端口、服务名、`spring.profiles.active`、`spring.cloud.nacos.{discovery,config}`；网关额外放 Sentinel 规则数据源坐标。`application-dev.yml` 只放 `spring.config.import` 和 Nacos 密码，**必须被 `.gitignore` 排除**。`application-prod.yml` 同样只放这两项，密码走 `${NACOS_PASSWORD}`，**仓库里不得出现任何凭据**。
    - **其余全在 Nacos**：数据源、Redis、JWT 密钥、内部 token、Feign 超时、MyBatis、日志级别、网关路由，一律不写在本地 yml 里。
    - **Nacos 里的配置分三层**，新增一项先判断属于哪层，**不许复制到 5 个文件**：`survey-common.yaml` 给 5 个服务（jackson、日志、Sentinel 地址、Feign 连接超时、Redis 地址）；`survey-service.yaml` 给 4 个业务服务（Tomcat、数据源、Hikari 超时、MyBatis 公共项、内部 token），网关不读；`${spring.application.name}.yaml` 只放该服务独有的值（包名、池大小、读超时、JWT 密钥）。
20. 【强制】五个可部署模块的 Nacos 注册**必须落在同一环境、同一分组**：dev 用命名空间 `survey-dev`，prod 用 `survey-prod`，分组 `survey`。命名空间由环境变量 `NACOS_NAMESPACE` 决定（默认 `survey-dev`），**生产必须显式设成 `survey-prod`**，否则会连上 dev 的库。配错命名空间的症状是 503，且 Nacos 控制台里"看起来都起来了"（因为默认看的是 public）。
21. 【强制】`spring.cloud.nacos` 的地址/用户名/密码必须在 `discovery` 与 `config` 下**各写一份**，不能只写父级：SCA 2025 的配置中心不读父级的凭据，症状是服务注册成功、但拉配置报 `403 user not found`。
22. 【强制】`spring.config.import` 只能写在 `application-{profile}.yml` 里，**不许写在 `application.yml`**：配置导入在 profile 文档之前解析，那时读不到 profile 里的 Nacos 密码。
23. 【强制】需要热更新的 bean 必须标 `@RefreshScope`；没标的 bean 在 Nacos 改完配置后仍是启动时的旧值，而且**不会报任何错**。
24. 【强制】**不启用 Java 代码热部署**（不加 `spring-boot-devtools`）。改 Java 代码必须重新构建并重启进程；只有配置走 Nacos 热更新。理由：devtools 的重启行为在 multipart、Feign 代理、WebFlux 上有一堆边界问题，排查成本高于收益。
25. 【强制】内部凭据按调用方校验：服务间请求必须成对带 `X-Internal-Caller`（调用方身份名，配在各服务的 `survey.inner.caller`）和 `X-Internal-Token`（必须与共享凭据表 `survey.inner.tokens.<caller>` 里的条目一致）；JWT 用 RS256，auth 独占私钥（`survey.jwt.private-key`）、网关只配公钥（`survey.jwt.public-key`），两边不再共享任何秘密。这两处配错的症状都是"莫名 403/401"，排查成本极高。

### （六）限流与熔断

26. 【强制】**限流只放在网关**，用 `GatewayFlowRule` 按路由 id 做总额限流；**不设 `paramItem`** —— 设了就变成按 IP / Header 的热点参数限流，那不是本项目的需求。
27. 【强制】Sentinel 规则**只能存在 Nacos**（`rule-type: gw-flow` / `degrade`），不许写死在代码里，也不许指望从 yml 读 —— Sentinel 的 yml 只配"去哪拉规则"。
28. 【强制】Sentinel 数据源的分组属性名是 **`group-id`**，不是 `group`。写成 `group` 不报错但会静默退回 `DEFAULT_GROUP`，表现是"规则发了却没生效"。
29. 【强制】限流与熔断的响应必须与鉴权失败一致：**HTTP 200 + body 里的 code**。限流 `429`、熔断 `503`，且必须经过 `SentinelFallbacks` 统一翻译 —— 网关和 Feign 两个入口共用一个实现，不许各写一份。
30. 【强制】判断 Sentinel 异常时，`ParamFlowException` **必须与 `FlowException` 一起判成 429**。网关的 `gw-flow` 规则会被 Sentinel 转成热点参数规则，抛的是前者；漏判就会掉进兜底分支变成 503，前端把"点太快了"错当成"服务挂了"。
31. 【强制】过滤器顺序：限流（`SentinelGatewayFilter`，order 最小）→ 鉴权（`AuthGlobalFilter`，order 0）→ 兜底异常（`GatewayExceptionHandler`，order -2 但只处理未捕获异常）。**限流必须在鉴权之前**，否则洪峰会先打爆 Redis。
32. 【强制】服务间调用必须配 `fallbackFactory`，并继承 `survey-common` 的 `AbstractFallbackFactory` —— 它用动态代理统一降级成 `Result`，不用手写实现类。没配 fallback 的 Feign 接口，下游超时会直接把异常抛到前端。

---

## 十、AI 执行自查清单

提交代码前逐项过（全部源自手册强制项与项目定制项）：

- [ ] 命名无拼音混用；常量全大写下划线；POJO 布尔变量无 is 前缀；无魔法值
- [ ] 缩进 4 空格、单行 ≤120 字符、if/for/while 必带大括号、switch 必有 default
- [ ] 覆写方法有 `@Override`；包装类型比较用 equals；金额用整型最小单位或 BigDecimal（compareTo 比较、String 构造）
- [ ] 时间用 `java.time`；日期格式 `yyyy-MM-dd HH:mm:ss`；未定义 static SimpleDateFormat
- [ ] 集合遍历删除用 `removeIf`；HashMap 初始化指定容量；Map 遍历用 entrySet
- [ ] 线程池用 ThreadPoolExecutor 创建；ThreadLocal 已回收；锁顺序一致
- [ ] 类/方法有 Javadoc；注释写"为什么"；代码修改同步改注释
- [ ] 异常不用于流程控制；catch 后必处理或抛出；finally 无 return；资源用 try-with-resources
- [ ] 日志用 SLF4J 占位符；生产无 System.out / printStackTrace；error 日志带案发现场与堆栈
- [ ] SQL 无 `${}` 拼接；无 `SELECT *`；无三表以上 JOIN；in 集合 ≤1000；更新带 update_time
- [ ] 分页查询 count 为 0 直接返回；无外键、无存储过程、无物理删除
- [ ] 敏感数据已脱敏；用户输入已校验；无水平越权漏洞
- [ ] 单表走 MyBatis-Plus，多表 SQL 全部在 XML，Mapper 接口无 SQL 注解（项目定制）
- [ ] DTO/VO/Entity 分层正确，Entity 未外泄，DTO 有校验注解和中文 message（项目定制）
- [ ] 无重复判空、无防御性死代码、无过早抽象（项目定制）
- [ ] 无私有方法乱拆分：只被调用一次的逻辑写在调用处，仅真正重复的代码才抽取（项目定制）
- [ ] 入参出参全部在 `xxx-client` 模块（`client/dto`、`client/vo`），server 里没有 `dto/` `vo/` 目录（微服务）
- [ ] client 模块只引 `jakarta.validation-api` / `jackson-annotations`，没有引 `spring-boot-starter-*`（微服务）
- [ ] 跨服务调用走对方 `xxx-client` 的 Feign Client，无跨服务 SQL、无跨服务 JOIN、无自建 HTTP 客户端（微服务）
- [ ] 新增/修改的表只在自己的服务里读写，未复制他人 Entity / Mapper（微服务）
- [ ] `/inner/**` 已校验 `X-Internal-Token`，且没有出现在网关路由里（微服务）
- [ ] 聚合逻辑落在数据所属服务，未把明细全量拉回本地计算（微服务）
- [ ] 服务未解析 JWT、未重复验 Redis 会话，身份只从 `X-User-Info` 取（微服务）
- [ ] 本地 yml 里没有业务配置：数据源、Redis、密钥、超时、日志级别都在 Nacos 里（微服务）
- [ ] `application.yml` / `application-prod.yml` 无凭据，新增的本地配置项只加在 `application-dev.yml`（微服务）
- [ ] 本模块的 `spring.cloud.nacos.discovery` 带 `group: survey` 与 `namespace: ${NACOS_NAMESPACE:survey-dev}`（微服务）
- [ ] 新增的 Nacos 配置放对了层（common / service / 本服务），没有复制到多个 Data ID（微服务）
- [ ] 没有引入 `spring-boot-devtools`；需要热更新的配置项对应 bean 已标 `@RefreshScope`（微服务）
- [ ] 限流/熔断规则只在 Nacos 里，没有写死在代码或 yml（微服务）
- [ ] Sentinel 异常经 `SentinelFallbacks` 统一翻译，`ParamFlowException` 判成了 429（微服务）
- [ ] Feign 接口配了 `fallbackFactory`，继承 `AbstractFallbackFactory`（微服务）
- [ ] `spring.cloud.nacos` 的地址/用户名/密码在 `discovery` 与 `config` 下各写了一份（微服务）
- [ ] `spring.config.import` 写在 profile 文件里，没写在 `application.yml`（微服务）
- [ ] 新增的、需要热更新的配置项，对应 bean 已标 `@RefreshScope`（微服务）

---

## 附：参考来源

- 《阿里巴巴 Java 开发手册（嵩山版）》全文规则提炼，章节与原书一一对应：编程规约 / 异常日志 / 单元测试 / 安全规约 / MySQL 数据库 / 工程结构 / 设计规约。
- 第八章为本项目在手册基础上的叠加约定，其余章节不涉及任何特定项目代码。
