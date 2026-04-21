# 开发规范

## 编码规范

### 命名约定

| 类型 | 规范 | 示例 |
|------|------|------|
| 类 | UpperCamelCase | `UserService`, `OrderController` |
| 方法 | lowerCamelCase | `getUserById`, `createOrder` |
| 常量 | UPPER_SNAKE_CASE | `MAX_SIZE`, `DEFAULT_PAGE` |
| 数据库表 | snake_case，模块前缀 | `sys_user`, `order_item` |
| 数据库列 | snake_case | `created_at`, `full_name` |
| Topic | kebab-case，模块前缀 | `enterprise.user.events` |

### DTO 组织

每个领域的 DTO 集中在一个外部类中，使用静态内部类区分请求/响应：

```java
public class UserDto {
    public static class CreateRequest { ... }
    public static class UpdateRequest { ... }
    public static class Response { ... }
    public static class LoginRequest { ... }
    public static class TokenResponse { ... }
}
```

### 异常使用

```java
// ✅ 正确：使用语义化异常
throw new ResourceNotFoundException("Product", id);
throw new BusinessException(ResultCode.DATA_DUPLICATE, "用户名已存在");

// ❌ 错误：直接抛出通用异常
throw new RuntimeException("error");
throw new Exception("not found");
```

### 事务规范

```java
// Service 类使用默认只读事务，写操作显式标注
@Transactional(readOnly = true)  // 类级别
public class OrderService {

    @Transactional  // 方法级别覆盖（写操作）
    public Order createOrder(...) { ... }

    // 继承类级别 readOnly = true（查询操作）
    public Order getById(Long id) { ... }
}
```

### 缓存规范

- 缓存 key 格式：`{cacheName}:{业务id}`
- 查询方法加 `@Cacheable`，修改/删除方法加 `@CacheEvict`
- 避免缓存大对象（> 100KB）
- 设置合理 TTL，避免缓存穿透

```java
// ✅ 正确
@Cacheable(value = "user", key = "#id", unless = "#result == null")
public UserDto.Response getById(Long id) { ... }

// ❌ 错误：缓存分页列表（数据变化频繁，维护成本高）
@Cacheable(value = "userList")
public PageResult<UserDto.Response> list(...) { ... }
```

## API 设计规范

### URL 规则

```
GET    /api/v1/resources          # 列表（分页）
GET    /api/v1/resources/{id}     # 单条
POST   /api/v1/resources          # 创建
PUT    /api/v1/resources/{id}     # 全量更新
PATCH  /api/v1/resources/{id}     # 部分更新
DELETE /api/v1/resources/{id}     # 删除
```

### 分页参数

- `page`：页码，从 1 开始（默认 1）
- `size`：每页大小（默认 20，最大 500）
- `sort`：排序字段（如 `createdAt,desc`）

### 版本策略

URL 路径版本化：`/api/v1/`, `/api/v2/`

新版本 API 与旧版本并行存在，旧版本至少维护 6 个月后下线。

## Git 工作流

### 分支命名

```
main            # 生产分支，受保护
develop         # 开发主分支
feature/xxx     # 功能分支
bugfix/xxx      # 缺陷修复
hotfix/xxx      # 紧急生产修复
release/x.y.z  # 发布分支
```

### Commit 消息格式（Conventional Commits）

```
<type>(<scope>): <subject>

[optional body]

[optional footer]
```

类型：
- `feat`: 新功能
- `fix`: 缺陷修复
- `refactor`: 重构（无功能变更）
- `docs`: 文档
- `test`: 测试
- `chore`: 构建/工具变更

示例：
```
feat(user): add user soft delete endpoint

- Add DELETE /api/v1/users/{id}
- Implement soft delete with operator tracking
- Evict user cache on deletion

Closes #42
```

## 测试规范

### 单元测试

```java
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtProvider jwtProvider;
    @Mock EventPublisher eventPublisher;

    @InjectMocks UserService userService;

    @Test
    void createUser_whenUsernameExists_throwsException() {
        when(userRepository.existsByUsernameAndDeletedFalse("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request("alice", "alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Username already taken");
    }
}
```

### 集成测试

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Transactional
class UserControllerIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    void register_withValidRequest_returnsCreated() throws Exception {
        mockMvc.perform(post("/api/v1/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "testuser",
                      "password": "Test@12345",
                      "email": "test@example.com"
                    }
                    """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("testuser"));
    }
}
```

### 测试覆盖率目标

| 层 | 目标覆盖率 |
|----|-----------|
| Service | ≥ 80% |
| Controller（集成）| ≥ 70% |
| 工具类 | ≥ 90% |
