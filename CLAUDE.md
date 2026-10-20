# 项目约定（AI 必读）

编写或修改 Java 代码时，**必须遵守** [docs/义务教育质量监测问卷系统-Java编码规范-v1.0.md](docs/义务教育质量监测问卷系统-Java编码规范-v1.0.md)。该文档第一至七章严格对齐《阿里巴巴 Java 开发手册（嵩山版）》的【强制】/【推荐】/【参考】规则，提交前过一遍其第九章自查清单。

在手册之上，本项目有三条**定制硬性约定**（文档第八章）：

1. **简洁优先**：入口校验一次（Bean Validation + `@Valid`），内部不重复判空；不写防御性死代码；不为"将来"预留抽象。
2. **持久层分流**：单表增删改查用 MyBatis-Plus（`LambdaQueryWrapper` / `selectById` / `updateById`）；SQL 出现 JOIN 时手写 MyBatis，**一律写 `resources/mapper/*.xml`**，Mapper 接口禁止 `@Select` 等 SQL 注解；禁止 `${}` 拼接参数。
3. **DTO/VO/Entity 分离**：入参 `XxxRequestDTO`（带 Bean Validation 注解和中文 message），出参 `XxxVO`（字段少用 `@Data + @AllArgsConstructor`、多用 `@Data + @Builder`），Entity 禁止作为接口出入参。
4. **禁止随意抽取私有方法**：只被调用一次的逻辑直接写在调用处，保持从上往下一次读完；只有真正重复（两处及以上相同逻辑）的代码才允许抽私有方法。
