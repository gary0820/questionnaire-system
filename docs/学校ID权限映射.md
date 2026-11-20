# 学校 ID 权限映射

## 唯一身份

学校权限和统计维度统一使用 `exam_user.school_id`：

- `school_id` 是学校的唯一身份。
- `school_name`、`city`、`county` 只用于展示和地区层级。
- 同市、同区县、同名学校只要 `school_id` 不同，就是两所学校。
- 同一个 `school_id` 如果对应多个学校名称或地区，机构同步会直接拒绝。

## 机构同步

点击“同步学校信息”后：

1. 从 `exam_user` 读取 `school_id + city + county + school_name`。
2. 要求 `school_id`、市州、区县、学校名称均非空。
3. 校验一个 `school_id` 只能对应一个学校名称和地区。
4. 生成机构树：
   - `sys_org.type = school`
   - `sys_org.code = exam_user.school_id`
5. 后台账号的 `sys_user.org_id` 仍指向对应的 `sys_org.id`。

权限查询统一按：

```sql
exam_user.school_id = scope.schoolId
```

不再按学校名称匹配。

## 旧数据清理

旧数据缺少 `school_id` 或存在一个 ID 对应多个名称时，不能继续用于学校权限。

已有库依次执行：

```bash
mysql -uroot -p survey_auth < sql/migrations/20261120_school_id_mapping_indexes.sql
mysql -uroot -p survey_auth < sql/migrations/20261120_cleanup_invalid_school_id.sql
```

清理脚本会：

- 删除缺少 `school_id` 的旧答卷账号。
- 删除同一个 `school_id` 对应多个学校/地区的冲突账号。
- 解除非超级管理员账号的旧机构绑定。
- 删除旧的 `sys_org` 和 `sys_role_org`。

执行后需要：

1. 使用包含学校 ID 的新名单重新导入。
2. 点击“同步学校信息”重建机构树。
3. 重新给学校、区县、市州管理员分配机构。

## 导入格式

名单必须使用九列：

```csv
账号,密码,姓名,角色码,学校,年级,市,区,学校ID
```

学校 ID 必须按文本保存，避免 Excel 去掉前导零。

导入时系统会移除市州、区县、学校名称、学校ID和角色码中的换行、制表符及
不可见空白。例如引号单元格中的 `关岭县\n永宁镇小学` 会按
`关岭县永宁镇小学` 入库，避免同一个学校ID被识别成多个学校。

同一份名单中，相同 `school_id` 出现不同学校名称或地区写法时，系统不会拦截导入：

- 数据库里已有该 `school_id` 时，统一使用数据库现有的市州、区县和学校名称；
- 数据库里还没有该 `school_id` 时，统一使用本批第一次出现的市州、区县和学校名称；
- 学校名称中的空格、换行、制表符和全半角差异会先清洗，再判断是否为同一学校。

“补录学校ID”也遵循同一规则，并在写入学校 ID 时同步补齐对应的市州、区县和学校名称。

导入模板由后端统一下发，前端不再保存静态 CSV 模板。下载地址：

- 完整名单：`GET /api/user/import/template`
- 学校ID补录：`GET /api/user/school-id/import/template`
