# JavaTour

Java + AI Agent 练手项目

- 目的地查询：MVC、依赖注入、MyBatis SQL、Redis ZSet 排行榜
- 行程生成：Service 分层、事务、JSON 存储、参数校验
- 下单预订：事务、唯一索引、Redis 分布式锁、RocketMQ 生产者/消费者
- 横切能力：AOP 执行日志、拦截器 TraceId、统一异常处理

+ MCP：接入 DeepSeek API ，利用 MCP 实现 Agent功能。

## 技术栈

- Java 17
- Spring Boot 2.7.18
- MyBatis Spring Boot 2.3.2
- MySQL 8.0
- Redis 7.2
- Apache RocketMQ 5.3.2 + RocketMQ Spring Boot Starter 2.3.5

默认端口：

- 应用：`8080`
- MySQL 容器：宿主机 `3307` -> 容器 `3306`
- Redis：`6379`
- RocketMQ NameServer：`9876`
- RocketMQ Dashboard：`8088`

## 快速启动

1. 安装 JDK 17、Maven 3.9+、Docker Desktop。
2. 启动外部依赖：

```bash
docker compose up -d
```

3. 启动应用：

```bash
mvn spring-boot:run
```

4. 查看 RocketMQ Dashboard：

```text
http://localhost:8080
```

5. 接口 [docs/api-requests.http](docs/api-requests.http)
6. 接入DeepSeek API

在`src/main/resources/application.yml` 下，修改：

```yaml
  deepseek:
    enabled: ${TRAVEL_AGENT_DEEPSEEK_ENABLED:true}
    api-key: ${DEEPSEEK_API_KEY:your-own-deepseek-api}
```

+ 注意，把 `src/main/resources/application-example.yml` 替换成 `src/main/resources/application.yml`

## TODO

利用RAG，塞点软文软广喂给Prompt，你懂的。