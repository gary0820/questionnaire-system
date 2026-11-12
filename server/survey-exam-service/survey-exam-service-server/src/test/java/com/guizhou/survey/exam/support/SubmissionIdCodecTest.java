package com.guizhou.survey.exam.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubmissionIdCodecTest {

    @Test
    void sameSubmissionIdAlwaysProducesSameNonNegativeId() {
        String submissionId = "9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f";

        long first = SubmissionIdCodec.toAnswerId(submissionId);
        long second = SubmissionIdCodec.toAnswerId(submissionId.toUpperCase());

        assertEquals(first, second);
        assertEquals(2963876143060992742L, first);
        assertTrue(first >= 0);
    }

    @Test
    void differentSubmissionIdsNormallyProduceDifferentIds() {
        assertNotEquals(
                SubmissionIdCodec.toAnswerId("11111111-1111-4111-8111-111111111111"),
                SubmissionIdCodec.toAnswerId("22222222-2222-4222-8222-222222222222"));
    }

    @Test
    void blankSubmissionIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> SubmissionIdCodec.toAnswerId("  "));
    }
}
