# grocery-backend

Backend API cho website bán hàng tạp hoá (Spring Boot).

## Yêu cầu

- Java 21 — dự án có `mise.toml`, nếu dùng [mise](https://mise.jdx.dev) thì tự chuyển đúng phiên bản khi `cd` vào thư mục
- Không cần cài Maven: dùng Maven Wrapper `./mvnw` có sẵn

## Chạy

```bash
./mvnw spring-boot:run
```

App chạy ở http://localhost:8080 — kiểm tra: `curl http://localhost:8080/actuator/health`

## Lệnh khác

| Việc | Lệnh |
|---|---|
| Chạy test | `./mvnw test` |
| Build jar | `./mvnw clean package` |
| Chạy jar | `java -jar target/grocery-backend-0.0.1-SNAPSHOT.jar` |
