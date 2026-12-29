# Spring Boot 启动核心流程

基于 Spring Boot 2.6.6、Spring 5.3.18。

**一句话总结：创建容器 → 注册启动类 → 刷新容器。其中刷新容器是核心，自动装配、创建 Tomcat、实例化 Bean 都在这一步完成。**

> 编号【启动NN】与源码注释、控制台日志一致，在 IDEA 中全局搜索编号即可定位。
> 行号写作"项目行号（官方原始行号）"：项目中的源码加了注释和日志，所以行号比官方的靠后。

## 一、整体流程

```text
main()
 └─ SpringApplication.run()
     ├─ 1. new SpringApplication()     推断应用类型，加载初始化器和监听器
     ├─ 2. prepareEnvironment()        加载配置
     ├─ 3. createApplicationContext()  创建容器
     ├─ 4. prepareContext()            注册启动类
     ├─ 5. refreshContext()            刷新容器【核心】
     │   ├─ invokeBeanFactoryPostProcessors()   解析配置类 + 自动装配
     │   ├─ registerBeanPostProcessors()        注册 BeanPostProcessor
     │   ├─ onRefresh()                         创建内嵌 Tomcat
     │   ├─ finishBeanFactoryInitialization()   实例化单例 Bean
     │   └─ finishRefresh()                     启动 Tomcat，发布事件
     ├─ 6. callRunners()               执行 Runner
     └─ 7. listeners.ready()           启动完成
```

## 二、run() 主干

类：`SpringApplication`

| 编号 | 行号 | 代码 | 作用 |
|---|---|---|---|
| 02 | 1344（1312） | `new SpringApplication(...).run(args)` | 先准备，再启动 |
| 07 | 309（297） | `prepareEnvironment()` | 加载环境变量、命令行参数、`application.yaml` |
| 08 | 314（300） | `createApplicationContext()` | 创建容器，同时注册 `ConfigurationClassPostProcessor` |
| 09 | 318（302） | `prepareContext()` | 把启动类注册为 Bean 定义，作为后续解析的起点 |
| **11** | **321（303）** | **`refreshContext()`** | **刷新容器** |
| 51 | 332（310） | `callRunners()` | 执行 `ApplicationRunner`、`CommandLineRunner` |
| 52 | 342（318） | `listeners.ready()` | 发布 `ApplicationReadyEvent` |

## 三、refresh() 核心步骤

类：`AbstractApplicationContext`

| 编号 | 行号 | 代码 | 作用 |
|---|---|---|---|
| **16** | **574（564）** | **`invokeBeanFactoryPostProcessors()`** | **解析配置类、自动装配，只处理 Bean 定义** |
| 46 | 579（567） | `registerBeanPostProcessors()` | 注册处理 `@Autowired`、AOP 代理等的处理器 |
| **47** | **591（577）** | **`onRefresh()`** | **创建内嵌 Tomcat** |
| **48** | **599（583）** | **`finishBeanFactoryInitialization()`** | **实例化单例 Bean，完成依赖注入和 AOP 代理** |
| 49 | 604（586） | `finishRefresh()` | 启动 Tomcat 接收请求，发布 `ContextRefreshedEvent` |

顺序不能乱：先确定有哪些 Bean 定义，再准备好处理器，最后才创建 Bean。

## 四、自动装配

发生在第 16 步内部，由 `ConfigurationClassPostProcessor` 分两个阶段完成。

```text
【16】invokeBeanFactoryPostProcessors()
 ├─【19】阶段一：解析 parser.parse()
 │   ├─【20】解析启动类
 │   │   ├─【23】@ComponentScan：扫描用户的组件
 │   │   └─【25】@Import：发现 AutoConfigurationImportSelector，先存起来
 │   └─【26】用户配置解析完毕，才处理选择器
 │       ├─【31】读取候选：spring.factories 中的 133 个
 │       ├─【33、34】去重、排除
 │       ├─【35】快速过滤：剩 24 个
 │       ├─【38】排序
 │       └─【39】逐个当作配置类解析
 └─【40】阶段二：注册 loadBeanDefinitions()
     ├─【44】判断 @Bean 方法上的条件，如 @ConditionalOnMissingBean
     └─【45】注册 Bean 定义
```

| 编号 | 类 | 行号 | 作用 |
|---|---|---|---|
| 19 | `ConfigurationClassPostProcessor` | 337（331） | 阶段一：解析 |
| 25 | `ConfigurationClassParser` | 592（578） | 延迟选择器先存起来 |
| 26 | `ConfigurationClassParser` | 199（193） | 开始处理延迟选择器 |
| 31 | `AutoConfigurationImportSelector` | 128（123） | 读取候选 |
| 35 | `AutoConfigurationImportSelector` | 139（128） | 快速过滤 |
| 40 | `ConfigurationClassPostProcessor` | 351（343） | 阶段二：注册 |
| 44 | `ConfigurationClassBeanDefinitionReader` | 199（193） | 判断 `@Bean` 方法上的条件 |

### 三个关键点

1. **为什么用户的配置优先？**
   `AutoConfigurationImportSelector` 是延迟选择器，在用户配置之后才处理，注册时也排在后面。因此 `@ConditionalOnMissingBean` 判断时，用户自定义的 Bean 已经注册，默认配置就不再生效。

2. **为什么条件要判断多次？**
   过滤和解析阶段判断类路径、配置项等条件；"容器中有没有某个 Bean"要等到注册阶段才能判断。

3. **实际入口是哪个方法？**
   是 `AutoConfigurationGroup.process()`，它调用 `getAutoConfigurationEntry()`。本版本的启动流程不会调用 `AutoConfigurationImportSelector.selectImports()`。

> 候选声明文件：2.7 之前是 `META-INF/spring.factories`；2.7 两种都支持；3.0 起只用 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`。

## 五、面试回答

> Spring Boot 启动分为准备和运行两部分。先创建 `SpringApplication`，推断应用类型，加载初始化器和监听器；再执行 `run` 方法，依次准备环境、创建容器、注册启动类，然后刷新容器。
>
> 刷新容器是核心：先由 `ConfigurationClassPostProcessor` 解析配置类并完成自动装配，再注册 BeanPostProcessor、创建内嵌 Tomcat、实例化单例 Bean，最后启动 Tomcat。
>
> 自动装配会从 `spring.factories` 读取候选配置类，经过去重、排除、条件过滤后注册到容器。它晚于用户配置处理，所以用户自定义的 Bean 可以覆盖默认配置。

## 六、运行与调试

运行 `SpringbootStartupApplication`，控制台会按编号输出流程，端口为 9004。

查看解析和注册的细节，在 VM options 中加上：

```text
-Dstartup.log.detail=true
```

推荐断点：11 → 16 → 19 → 25 → 26 → 35 → 40 → 47 → 48。

> `src/main/java/org` 下是复制的 Spring 源码，会覆盖 jar 中的同名类，仅供学习，且必须与 2.6.6 版本保持一致。
