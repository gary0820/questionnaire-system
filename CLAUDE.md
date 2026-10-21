# 项目约定（AI 必读）

编写或修改 Java 代码时，**必须遵守** [docs/义务教育质量监测问卷系统-Java编码规范-v1.0.md](docs/义务教育质量监测问卷系统-Java编码规范-v1.0.md)。该文档第一至七章严格对齐《阿里巴巴 Java 开发手册（嵩山版）》的【强制】/【推荐】/【参考】规则，提交前过一遍其第十章自查清单。

后端是微服务结构（gateway + auth / question / exam / report，每个业务域分 client / server），服务边界、跨服务调用、身份透传的规则在文档**第九章**，动手前先看一眼"模块与服务归属"那张表。

在手册之上，本项目有四条**定制硬性约定**（文档第八章）：

1. **简洁优先**：入口校验一次（Bean Validation + `@Valid`），内部不重复判空；不写防御性死代码；不为"将来"预留抽象。
2. **持久层分流**：单表增删改查用 MyBatis-Plus（`LambdaQueryWrapper` / `selectById` / `updateById`）；SQL 出现 JOIN 时手写 MyBatis，**一律写 `resources/mapper/*.xml`**，Mapper 接口禁止 `@Select` 等 SQL 注解；禁止 `${}` 拼接参数。
3. **DTO/VO/Entity 分离**：入参 `XxxRequestDTO`（带 Bean Validation 注解和中文 message），出参 `XxxVO`（字段少用 `@Data + @AllArgsConstructor`、多用 `@Data + @Builder`），Entity 禁止作为接口出入参。
4. **禁止随意抽取私有方法**：只被调用一次的逻辑直接写在调用处，保持从上往下一次读完；只有真正重复（两处及以上相同逻辑）的代码才允许抽私有方法。

以及第五条**微服务硬约束**（文档第九章）：

5. **跨服务只走 Client**：需要别的服务的数据时，依赖它的 `xxx-client` 模块并注入 `XxxClient`，**不在自己的服务里写针对别人表的 SQL，也不复制别人的 Entity/Mapper**。聚合类需求由数据所属服务在 `/inner/**` 里算好，调用方不拉明细。

另外两条容易踩的（同在第九章）：

- **出入参放在 client**：`XxxRequestDTO` / `XxxDTO` / `XxxVO` 都写在 `xxx-client` 的 `dto/`、`vo/` 下，server 里不再有 `dto/` `vo/` 目录。
- **配置分三层**：`application.yml` 只放与环境无关的公共项；`application-dev.yml` 放本地凭据且已被 gitignore；`application-prod.yml` 全用 `${ENV_VAR}`，仓库里不出现任何密码。
