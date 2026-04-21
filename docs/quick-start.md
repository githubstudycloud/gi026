# 快速接入指南

## 新建业务模块

### Step 1：在 pom.xml 中声明依赖

```xml
<dependencies>
    <!-- 按需引入框架模块 -->
    <dependency>
        <groupId>com.enterprise</groupId>
        <artifactId>enterprise-web</artifactId>
    </dependency>
    <dependency>
        <groupId>com.enterprise</groupId>
        <artifactId>enterprise-data</artifactId>
    </dependency>
    <dependency>
        <groupId>com.enterprise</groupId>
        <artifactId>enterprise-cache</artifactId>
    </dependency>
</dependencies>
```

### Step 2：编写实体

```java
@Entity
@Table(name = "t_product")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Product extends BaseEntity {

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "price", nullable = false)
    private BigDecimal price;

    @Column(name = "stock", nullable = false)
    private Integer stock;
}
```

### Step 3：编写 Repository

```java
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    Page<Product> findAllByDeletedFalse(Pageable pageable);
    Optional<Product> findByIdAndDeletedFalse(Long id);
}
```

### Step 4：编写 Service

```java
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepo;

    @Cacheable(value = "product", key = "#id")
    public ProductDto.Response getById(Long id) {
        return productRepo.findByIdAndDeletedFalse(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    @Transactional
    @CacheEvict(value = "product", key = "#result.id")
    public ProductDto.Response create(ProductDto.CreateRequest req) {
        Product p = Product.builder()
                .name(req.getName())
                .price(req.getPrice())
                .stock(req.getStock())
                .build();
        return toResponse(productRepo.save(p));
    }
}
```

### Step 5：编写 Controller

```java
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "Product", description = "商品管理")
@OperationLog(module = "PRODUCT")
public class ProductController {

    private final ProductService productService;

    @GetMapping("/{id}")
    public Result<ProductDto.Response> getById(@PathVariable Long id) {
        return Result.ok(productService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @OperationLog(action = "CREATE", recordParams = true)
    public Result<ProductDto.Response> create(@Valid @RequestBody ProductDto.CreateRequest req) {
        return Result.ok(productService.create(req));
    }
}
```

### Step 6：添加数据库迁移脚本

```sql
-- src/main/resources/db/migration/V2__add_product_table.sql
CREATE TABLE IF NOT EXISTS t_product (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(128) NOT NULL,
    price       DECIMAL(12,2) NOT NULL,
    stock       INT NOT NULL DEFAULT 0,
    deleted     BOOLEAN NOT NULL DEFAULT FALSE,
    version     INT NOT NULL DEFAULT 0,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(64),
    updated_by  VARCHAR(64)
);
```

## 完整 API 调用示例

### 注册用户

```bash
curl -X POST http://localhost:8080/api/v1/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "alice",
    "password": "Secret@123",
    "email": "alice@example.com",
    "fullName": "Alice Smith"
  }'
```

响应：
```json
{
  "code": 200,
  "message": "User registered successfully",
  "data": {
    "id": 2,
    "username": "alice",
    "email": "alice@example.com",
    "role": "USER",
    "status": "ACTIVE",
    "createdAt": "2026-04-21T10:00:00"
  },
  "timestamp": 1745200000000,
  "traceId": "a1b2c3d4e5f6"
}
```

### 登录

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@123456"}'
```

### 查询用户列表（需要 ADMIN 角色）

```bash
curl "http://localhost:8080/api/v1/users?page=1&size=10&keyword=alice" \
  -H "Authorization: Bearer <access_token>"
```

响应：
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "total": 1,
    "page": 1,
    "size": 10,
    "pages": 1,
    "records": [{ ... }]
  }
}
```

## 常见问题

### Q: 如何在 Service 中获取当前登录用户?

```java
// 方式1：通过 SecurityContextHolder
var auth = (JwtAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
Long userId = auth.getUserId();

// 方式2：在 Controller 注入
@GetMapping("/me")
public Result<UserDto.Response> me(@AuthenticationPrincipal String username) {
    return Result.ok(userService.getByUsername(username));
}
```

### Q: 如何关闭某个接口的认证?

在 `SecurityAutoConfiguration` 中添加到 `PUBLIC_PATHS` 白名单，或者在该接口上加：

```java
@PreAuthorize("permitAll()")
```

### Q: 如何自定义错误响应?

抛出业务异常即可，`GlobalExceptionHandler` 会自动处理：

```java
throw new BusinessException(1001, "自定义业务错误消息");
// 或
throw new BusinessException(ResultCode.DATA_DUPLICATE, "用户名已存在");
```
