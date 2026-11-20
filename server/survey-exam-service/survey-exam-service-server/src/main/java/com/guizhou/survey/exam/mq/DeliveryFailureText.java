package com.guizhou.survey.exam.mq;

/** 交卷投递失败说明：保证管理端始终能看到阶段、异常类型、原因摘要和排查建议。 */
final class DeliveryFailureText {

    private static final int MAX_DETAIL_LENGTH = 120;
    private static final int MAX_TOTAL_LENGTH = 300;
    private static final String UNKNOWN_DETAIL = "未返回错误信息";
    private static final String UNKNOWN_ADVICE = "按 submissionId 查询服务日志和堆栈";

    private DeliveryFailureText() {
    }

    static String exception(String stage, String advice, Throwable failure) {
        Throwable root = failure;
        String detail = null;
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                detail = current.getMessage();
            }
            root = current;
            if (current.getCause() == current) {
                break;
            }
        }
        String type = root == null ? "UnknownException" : root.getClass().getSimpleName();
        return text(stage, type, detail == null ? UNKNOWN_DETAIL : detail, advice);
    }

    static String known(String stage, String type, String detail, String advice) {
        return text(stage, type, detail, advice);
    }

    static String text(String value) {
        if (value == null || value.isBlank()) {
            return known("交卷处理", "未识别异常", UNKNOWN_DETAIL, UNKNOWN_ADVICE);
        }
        String normalized = normalize(value);
        return normalized.length() <= MAX_TOTAL_LENGTH
                ? normalized : normalized.substring(0, MAX_TOTAL_LENGTH) + "…";
    }

    private static String text(String stage, String type, String detail, String advice) {
        String normalizedDetail = normalize(detail);
        if (normalizedDetail.length() > MAX_DETAIL_LENGTH) {
            normalizedDetail = normalizedDetail.substring(0, MAX_DETAIL_LENGTH) + "…";
        }
        String normalizedAdvice = normalize(advice);
        if (normalizedAdvice.isEmpty()) {
            normalizedAdvice = UNKNOWN_ADVICE;
        }
        String reason = normalize(stage) + "｜" + normalize(type) + "｜" + normalizedDetail
                + "｜建议：" + normalizedAdvice;
        return reason.length() <= MAX_TOTAL_LENGTH
                ? reason : reason.substring(0, MAX_TOTAL_LENGTH) + "…";
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }
}
