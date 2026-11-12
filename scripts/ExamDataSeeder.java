import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds repeatable exam data in bounded, server-side INSERT ... SELECT batches.
 *
 * <p>Environment:
 * <ul>
 *   <li>EXAM_DB_PASSWORD (required)</li>
 *   <li>EXAM_DB_URL (optional, defaults to local survey_exam)</li>
 *   <li>EXAM_DB_USER (optional, defaults to root)</li>
 * </ul>
 *
 * <p>Arguments: [userCount] [answerCount], defaulting to 10,000,000 and 50,000,000.
 * Existing rows are preserved. Generated rows use reserved ID ranges, so a rerun
 * fills only missing generated rows instead of duplicating them.
 */
public final class ExamDataSeeder {

    private static final long USER_BASE_ID = 1_000_000_000_000_000_000L;
    private static final long ANSWER_BASE_ID = 9_100_000_000_000_000_000L;
    private static final int BATCH_SIZE = 50_000;
    private static final int DEFAULT_USER_COUNT = 10_000_000;
    private static final int DEFAULT_ANSWER_COUNT = 50_000_000;
    private static final int MAX_ANSWER_COUNT = 60_000_000;
    private static final int[] PUBLISHED_QUESTIONNAIRES = {
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13
    };

    private ExamDataSeeder() {
    }

    public static void main(String[] args) throws Exception {
        int userCount = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_USER_COUNT;
        int answerCount = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_ANSWER_COUNT;
        if (userCount <= 0 || answerCount <= 0) {
            throw new IllegalArgumentException("userCount and answerCount must be positive");
        }
        if (userCount > 1_000_000_000 || answerCount > MAX_ANSWER_COUNT) {
            throw new IllegalArgumentException("count exceeds the reserved seeding range");
        }

        String password = System.getenv("EXAM_DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("EXAM_DB_PASSWORD is required");
        }
        String user = System.getenv().getOrDefault("EXAM_DB_USER", "root");
        String url = System.getenv().getOrDefault(
                "EXAM_DB_URL",
                "jdbc:mysql://127.0.0.1:3306/survey_exam"
                        + "?useUnicode=true&characterEncoding=utf8&useSSL=false"
                        + "&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai"
                        + "&rewriteBatchedStatements=true");

        long started = System.currentTimeMillis();
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET SESSION cte_max_recursion_depth = 1000010");
                statement.execute("SET @seed_user_count = " + userCount);
                statement.execute("SET @seed_answer_count = " + answerCount);
                statement.execute("SET @seed_user_base = " + USER_BASE_ID);
                statement.execute("SET @seed_answer_base = " + ANSWER_BASE_ID);
            }

            requireTables(connection);
            seedQuestionPapers(connection);
            ensureUsernameUniqueIndex(connection);
            ensureRoleQuestionnaireUniqueIndex(connection);
            seedUsers(connection, userCount);
            seedAnswers(connection, answerCount);
            // User lookup indexes are part of the required schema. Answer-table
            // indexes remain opt-in because that table is write-heavy.
            ensureUserLookupIndexes(connection);
            if (environmentFlag("EXAM_CREATE_ANSWER_INDEXES")) {
                ensureAnswerIndexes(connection);
            }
            printSummary(connection, userCount, answerCount, started);
        }
    }

    private static void requireTables(Connection connection) throws SQLException {
        List<String> required = List.of(
                "survey_auth.exam_user",
                "survey_exam.answer",
                "survey_question.questionnaire",
                "survey_question.question"
        );
        for (String table : required) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(*) FROM information_schema.tables"
                            + " WHERE CONCAT(table_schema, '.', table_name) = ?")) {
                statement.setString(1, table);
                try (ResultSet resultSet = statement.executeQuery()) {
                    resultSet.next();
                    if (resultSet.getInt(1) != 1) {
                        throw new IllegalStateException("required table is missing: " + table);
                    }
                }
            }
        }
    }

    /**
     * Some questionnaire rows exist without question definitions in a fresh local
     * database. Clone the nearest student/teacher template so every generated
     * questionnaire type has a usable paper and its JSON refers to real question IDs.
     */
    private static void seedQuestionPapers(Connection connection) throws SQLException {
        String cloneSql = """
                INSERT INTO survey_question.question
                  (questionnaire_id, order_no, q_no, section, title, q_type, options,
                   matrix_cfg, is_required, score_type)
                SELECT ?, q.order_no, q.q_no, q.section, q.title, q.q_type, q.options,
                       q.matrix_cfg, q.is_required, q.score_type
                FROM survey_question.question AS q
                WHERE q.questionnaire_id = ?
                  AND NOT EXISTS (
                    SELECT 1
                    FROM survey_question.question AS existing
                    WHERE existing.questionnaire_id = ?
                  )
                ORDER BY q.order_no
                """;

        for (int questionnaireId : PUBLISHED_QUESTIONNAIRES) {
            if (questionnaireId == 1 || questionnaireId == 5) {
                continue;
            }
            if (countQuestions(connection, questionnaireId) > 0) {
                continue;
            }
            int sourceQuestionnaireId = questionnaireId <= 4 ? 1 : 5;
            try (PreparedStatement statement = connection.prepareStatement(cloneSql)) {
                statement.setInt(1, questionnaireId);
                statement.setInt(2, sourceQuestionnaireId);
                statement.setInt(3, questionnaireId);
                int inserted = statement.executeUpdate();
                if (inserted == 0) {
                    throw new IllegalStateException(
                            "template questionnaire has no questions: " + sourceQuestionnaireId);
                }
                System.out.printf("questions questionnaire=%d cloned=%d from=%d%n",
                        questionnaireId, inserted, sourceQuestionnaireId);
            }
        }
    }

    private static int countQuestions(Connection connection, int questionnaireId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM survey_question.question WHERE questionnaire_id = ?")) {
            statement.setInt(1, questionnaireId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static void seedUsers(Connection connection, int userCount) throws SQLException {
        System.out.printf("seeding users: target=%d batch=%d%n", userCount, BATCH_SIZE);
        long insertedTotal = 0;
        long started = System.currentTimeMillis();
        for (int from = 1; from <= userCount; from += BATCH_SIZE) {
            int to = Math.min(from + BATCH_SIZE - 1, userCount);
            if (!batchAlreadyComplete(
                    connection, "survey_auth.exam_user", USER_BASE_ID, from, to)) {
                String sql = userInsertSql(from, to);
                try (Statement statement = connection.createStatement()) {
                    insertedTotal += statement.executeUpdate(sql);
                }
            }
            printProgress("users", to, userCount, insertedTotal, started);
        }
    }

    private static String userInsertSql(int from, int to) {
        return """
                INSERT IGNORE INTO survey_auth.exam_user
                  (id, username, password, real_name, school_name, city, county,
                   grade, role_id, status, create_time, update_time)
                WITH RECURSIVE seq(n) AS (
                  SELECT %d
                  UNION ALL
                  SELECT n + 1 FROM seq WHERE n < %d
                ),
                typed AS (
                  SELECT n,
                         CASE
                           WHEN MOD(n, 100) < 30 THEN 1
                           WHEN MOD(n, 100) < 55 THEN 2
                           WHEN MOD(n, 100) < 70 THEN 3
                           WHEN MOD(n, 100) < 80 THEN 4
                           WHEN MOD(n, 100) < 88 THEN 5
                           WHEN MOD(n, 100) < 96 THEN 6
                           ELSE 7
                         END AS role_id
                  FROM seq
                ),
                located AS (
                  SELECT n, role_id,
                         CASE MOD(n * 7919, 12)
                           WHEN 0 THEN '贵阳市' WHEN 1 THEN '贵阳市' WHEN 2 THEN '遵义市'
                           WHEN 3 THEN '遵义市' WHEN 4 THEN '毕节市' WHEN 5 THEN '六盘水市'
                           WHEN 6 THEN '安顺市' WHEN 7 THEN '铜仁市' WHEN 8 THEN '黔东南州'
                           WHEN 9 THEN '黔南州' WHEN 10 THEN '黔西南州' ELSE '贵阳市'
                         END AS city,
                         CASE MOD(n * 7919, 12)
                           WHEN 0 THEN '云岩区' WHEN 1 THEN '南明区' WHEN 2 THEN '红花岗区'
                           WHEN 3 THEN '播州区' WHEN 4 THEN '七星关区' WHEN 5 THEN '钟山区'
                           WHEN 6 THEN '西秀区' WHEN 7 THEN '碧江区' WHEN 8 THEN '凯里市'
                           WHEN 9 THEN '都匀市' WHEN 10 THEN '兴义市' ELSE '观山湖区'
                         END AS county
                  FROM typed
                )
                SELECT %d + n,
                       CONCAT('bulk_exam_20261102_', LPAD(n, 8, '0')),
                       '123456',
                       CONCAT(
                         ELT(1 + MOD(n * 31, 20),
                           '张','王','李','赵','陈','刘','杨','黄','周','吴',
                           '徐','孙','马','朱','胡','郭','何','高','林','罗'),
                         ELT(1 + MOD(n * 43, 20),
                           '伟','芳','娜','敏','静','磊','洋','勇','艳','杰',
                           '晨','雨','欣','浩','宇','佳','宁','琪','航','琳')
                       ),
                       CONCAT(city, county, '第', 1 + MOD(n, 300),
                              CASE
                                WHEN role_id IN (1, 5, 3) THEN '小学'
                                WHEN role_id IN (2, 4, 6) THEN '中学'
                                ELSE '学校'
                              END),
                       city, county,
                       CASE
                         WHEN role_id = 1 THEN
                           ELT(1 + MOD(n * 17, 6), '一年级','二年级','三年级',
                                                    '四年级','五年级','六年级')
                         WHEN role_id = 2 THEN
                           ELT(1 + MOD(n * 17, 3), '七年级','八年级','九年级')
                         ELSE NULL
                       END,
                       role_id,
                       IF(MOD(n, 50) = 0, 0, 1),
                       NOW() - INTERVAL MOD(n * 104729, 1051200) MINUTE,
                       NOW() - INTERVAL MOD(n * 104729, 1051200) MINUTE
                FROM located
                """.formatted(from, to, USER_BASE_ID);
    }

    private static void seedAnswers(Connection connection, int answerCount) throws SQLException {
        System.out.printf("seeding answers: target=%d batch=%d%n", answerCount, BATCH_SIZE);
        long insertedTotal = 0;
        long started = System.currentTimeMillis();
        for (int from = 1; from <= answerCount; from += BATCH_SIZE) {
            int to = Math.min(from + BATCH_SIZE - 1, answerCount);
            if (!batchAlreadyComplete(
                    connection, "survey_exam.answer", ANSWER_BASE_ID, from, to)) {
                try (Statement statement = connection.createStatement()) {
                    String sql = buildAnswerInsertSql(statement, from, to);
                    insertedTotal += statement.executeUpdate(sql);
                }
            }
            printProgress("answers", to, answerCount, insertedTotal, started);
        }
    }

    private static String buildAnswerInsertSql(Statement statement, int from, int to)
            throws SQLException {
        String qidExpression = """
                CASE a.role_id
                  WHEN 1 THEN 1 + MOD(a.choice, 2)
                  WHEN 2 THEN 3 + MOD(a.choice, 2)
                  WHEN 3 THEN 5 + MOD(a.choice, 4)
                  WHEN 4 THEN 9 + MOD(a.choice, 2)
                  WHEN 5 THEN 11
                  WHEN 6 THEN 12
                  ELSE 13
                END
                """;
        String answerExpression = "CASE " + qidExpression + "\n";
        for (int questionnaireId : PUBLISHED_QUESTIONNAIRES) {
            answerExpression += "  WHEN " + questionnaireId + " THEN "
                    + answerJsonExpression(statement, questionnaireId, "a.n")
                    + "\n";
        }
        answerExpression += "  ELSE JSON_ARRAY() END";

        return """
                INSERT IGNORE INTO survey_exam.answer
                  (id, user_id, questionnaire_id, answers, create_time, update_time)
                WITH RECURSIVE seq(n) AS (
                  SELECT %d
                  UNION ALL
                  SELECT n + 1 FROM seq WHERE n < %d
                ),
                assigned AS (
                  SELECT n,
                         1 + MOD(n * 48271, @seed_user_count) AS user_n,
                         MOD(n * 69621, 1000003) AS choice
                  FROM seq
                ),
                typed AS (
                  SELECT n, user_n, choice,
                         CASE
                           WHEN MOD(user_n, 100) < 30 THEN 1
                           WHEN MOD(user_n, 100) < 55 THEN 2
                           WHEN MOD(user_n, 100) < 70 THEN 3
                           WHEN MOD(user_n, 100) < 80 THEN 4
                           WHEN MOD(user_n, 100) < 88 THEN 5
                           WHEN MOD(user_n, 100) < 96 THEN 6
                           ELSE 7
                         END AS role_id
                  FROM assigned
                ),
                papers AS (
                  SELECT n, user_n, role_id, choice, %s AS questionnaire_id
                  FROM typed AS a
                )
                SELECT @seed_answer_base + a.n,
                       @seed_user_base + a.user_n,
                       a.questionnaire_id,
                       %s,
                       NOW() - INTERVAL MOD(a.n * 15485863, 1051200) MINUTE,
                       NOW() - INTERVAL MOD(a.n * 15485863, 1051200) MINUTE
                FROM papers AS a
                """.formatted(from, to, qidExpression, answerExpression);
    }

    private static String answerJsonExpression(
            Statement statement, int questionnaireId, String nExpression) throws SQLException {
        List<Question> questions = new ArrayList<>();
        String sql = """
                SELECT id, q_type
                FROM survey_question.question
                WHERE questionnaire_id = %d
                ORDER BY order_no, id
                """.formatted(questionnaireId);
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                questions.add(new Question(resultSet.getInt("id"), resultSet.getInt("q_type")));
            }
        }
        if (questions.isEmpty()) {
            return "JSON_ARRAY()";
        }

        List<String> items = new ArrayList<>();
        for (int index = 0; index < questions.size(); index++) {
            Question question = questions.get(index);
            String value = switch (question.type()) {
                case 1, 6 -> "ELT(1 + MOD(" + nExpression + " + " + (index * 17)
                        + ", 4), 'A', 'B', 'C', 'D')";
                case 2 -> "IF(MOD(" + nExpression + " + " + index
                        + ", 3) = 0, JSON_ARRAY('A'), JSON_ARRAY('A', 'C'))";
                case 3 -> "ELT(1 + MOD(" + nExpression + " + " + (index * 11)
                        + ", 5), '1', '2', '3', '4', '5')";
                case 4 -> "ELT(1 + MOD(" + nExpression + " + " + (index * 13)
                        + ", 3), '体验良好', '希望增加互动环节', '暂无更多建议')";
                case 5 -> "JSON_OBJECT("
                        + "'R1', ELT(1 + MOD(" + nExpression + ", 5), '1','2','3','4','5'),"
                        + "'R2', ELT(1 + MOD(" + nExpression + " + 1, 5), '1','2','3','4','5'),"
                        + "'R3', ELT(1 + MOD(" + nExpression + " + 2, 5), '1','2','3','4','5'),"
                        + "'R4', ELT(1 + MOD(" + nExpression + " + 3, 5), '1','2','3','4','5'))";
                default -> "ELT(1 + MOD(" + nExpression + " + " + index + ", 4), 'A', 'B', 'C', 'D')";
            };
            items.add("JSON_OBJECT('questionId', " + question.id() + ", 'value', " + value + ")");
        }
        return "JSON_ARRAY(" + String.join(", ", items) + ")";
    }

    private static void ensureUserLookupIndexes(Connection connection) throws SQLException {
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_city_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_city_id (city, id, real_name, county)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_county_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_county_id (county, id, real_name, city)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_city_county_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_city_county_id (city, county, id, real_name)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_id_real_name",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_id_real_name (id, real_name)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_real_name_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_real_name_id (real_name, id)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_school_name_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_school_name_id (school_name, id)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_city_real_name_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_city_real_name_id (city, real_name, id)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_county_real_name_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_county_real_name_id (county, real_name, id)");
        addIndexIfMissing(connection, "survey_auth", "exam_user",
                "idx_user_city_county_real_name_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_city_county_real_name_id"
                        + " (city, county, real_name, id)");
        addIndexIfMissing(connection, "survey_auth", "exam_user", "idx_user_role_status_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_role_status_id (role_id, status, id, real_name)");
        addIndexIfMissing(connection, "survey_auth", "exam_user",
                "idx_user_role_status_city_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_role_status_city_id"
                        + " (role_id, status, city, id, real_name, county)");
        addIndexIfMissing(connection, "survey_auth", "exam_user",
                "idx_user_role_status_county_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_role_status_county_id"
                        + " (role_id, status, county, id, real_name, city)");
        addIndexIfMissing(connection, "survey_auth", "exam_user",
                "idx_user_role_status_org_id",
                "ALTER TABLE survey_auth.exam_user ADD INDEX"
                        + " idx_user_role_status_org_id"
                        + " (role_id, status, city, county, school_name, id)");
    }

    private static void ensureAnswerIndexes(Connection connection) throws SQLException {
        addIndexIfMissing(connection, "survey_exam", "answer", "idx_create_time_id",
                "ALTER TABLE survey_exam.answer"
                        + " ADD INDEX idx_create_time_id (create_time, id)");
        addIndexIfMissing(connection, "survey_exam", "answer", "idx_questionnaire_user",
                "ALTER TABLE survey_exam.answer"
                        + " ADD INDEX idx_questionnaire_user (questionnaire_id, user_id)");
        addIndexIfMissing(connection, "survey_exam", "answer", "idx_questionnaire_time",
                "ALTER TABLE survey_exam.answer"
                        + " ADD INDEX idx_questionnaire_time (questionnaire_id, create_time)");
        addIndexIfMissing(connection, "survey_exam", "answer", "idx_user_questionnaire_time",
                "ALTER TABLE survey_exam.answer"
                        + " ADD INDEX idx_user_questionnaire_time"
                        + " (user_id, questionnaire_id, create_time, id)");
    }

    private static void ensureUsernameUniqueIndex(Connection connection) throws SQLException {
        if (duplicateUsernameCount(connection) == 0) {
            addIndexIfMissing(connection, "survey_auth", "exam_user", "uk_username",
                    "ALTER TABLE survey_auth.exam_user ADD UNIQUE INDEX uk_username (username)");
        } else {
            throw new IllegalStateException(
                    "duplicate usernames exist; resolve them before adding uk_username");
        }
    }

    private static void ensureRoleQuestionnaireUniqueIndex(Connection connection)
            throws SQLException {
        addIndexIfMissing(connection, "survey_auth", "exam_role_questionnaire",
                "uk_role_questionnaire",
                "ALTER TABLE survey_auth.exam_role_questionnaire ADD UNIQUE INDEX"
                        + " uk_role_questionnaire (role_id, questionnaire_id)");
    }

    private static int duplicateUsernameCount(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("""
                     SELECT COUNT(*)
                     FROM (
                       SELECT username
                       FROM survey_auth.exam_user
                       GROUP BY username
                       HAVING COUNT(*) > 1
                     ) AS duplicated
                     """)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private static void addIndexIfMissing(
            Connection connection, String schema, String table, String index, String ddl)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM information_schema.statistics
                WHERE table_schema = ? AND table_name = ? AND index_name = ?
                """)) {
            statement.setString(1, schema);
            statement.setString(2, table);
            statement.setString(3, index);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                if (resultSet.getInt(1) > 0) {
                    System.out.printf("index exists: %s.%s.%s%n", schema, table, index);
                    return;
                }
            }
        }
        long started = System.currentTimeMillis();
        try (Statement statement = connection.createStatement()) {
            statement.execute(ddl);
        }
        System.out.printf("index added: %s.%s.%s (%d ms)%n", schema, table, index,
                System.currentTimeMillis() - started);
    }

    private static boolean batchAlreadyComplete(
            Connection connection, String table, long baseId, int from, int to)
            throws SQLException {
        long firstId = baseId + from;
        long lastId = baseId + to;
        String sql = "SELECT COUNT(*) FROM " + table + " WHERE id BETWEEN "
                + firstId + " AND " + lastId;
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1) == to - from + 1;
        }
    }

    private static void printProgress(
            String label, int completed, int target, long inserted, long started) {
        if (completed < target && completed % (BATCH_SIZE * 10) != 0) {
            return;
        }
        long elapsed = Math.max(1, System.currentTimeMillis() - started);
        System.out.printf("%s progress=%d/%d batch_inserted=%d rate=%d rows/s%n",
                label, completed, target, inserted, (long) completed * 1000 / elapsed);
    }

    private static boolean environmentFlag(String name) {
        String value = System.getenv(name);
        return "1".equals(value) || Boolean.parseBoolean(value);
    }

    private static void printSummary(
            Connection connection, int requestedUsers, int requestedAnswers, long started)
            throws SQLException {
        try (Statement statement = connection.createStatement()) {
            try (ResultSet resultSet = statement.executeQuery("""
                    SELECT
                      (SELECT COUNT(*) FROM survey_auth.exam_user) AS users,
                      (SELECT COUNT(*) FROM survey_exam.answer) AS answers,
                      (SELECT COUNT(DISTINCT questionnaire_id)
                       FROM survey_exam.answer) AS answer_types
                    """)) {
                resultSet.next();
                System.out.printf(
                        "complete users=%d answers=%d answer_types=%d requested_users=%d "
                                + "requested_answers=%d elapsed_s=%d%n",
                        resultSet.getLong("users"),
                        resultSet.getLong("answers"),
                        resultSet.getLong("answer_types"),
                        requestedUsers,
                        requestedAnswers,
                        (System.currentTimeMillis() - started) / 1000);
            }
        }
    }

    private record Question(int id, int type) {
    }
}
