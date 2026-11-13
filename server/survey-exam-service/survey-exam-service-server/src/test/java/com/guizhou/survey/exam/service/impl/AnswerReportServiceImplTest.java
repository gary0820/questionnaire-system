package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerCityCountVO;
import com.guizhou.survey.exam.api.vo.AnswerCountyCountVO;
import com.guizhou.survey.exam.api.vo.AnswerParticipantsVO;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.AnswerParticipantAggregate;
import com.guizhou.survey.exam.mapper.model.AnswerTrendPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnswerReportServiceImplTest {
    @Mock private AnswerReportMapper answerReportMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOperations;
    private AnswerReportServiceImpl service;

    @BeforeEach
    void setUp() {
        lenient().when(redis.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.get(anyString())).thenReturn(null);
        service = new AnswerReportServiceImpl(
                answerReportMapper, authUserClient, redis, new ObjectMapper(), Runnable::run);
    }

    @Test
    void participantsKeepsRowsAndDeduplicatedPeopleSeparate() {
        AnswerParticipantAggregate aggregate = aggregate(6, 3, 2);
        when(answerReportMapper.selectQuestionnaireAggregate(1)).thenReturn(aggregate);

        AnswerParticipantsVO result = service.participants(statQuery());

        assertEquals(6, result.getSubmittedRows());
        assertEquals(3, result.getSubmittedPeople());
        assertEquals(2, result.getRepeatPeople());
        assertEquals(aggregate.getFirstSubmitTime(), result.getFirstSubmitTime());
        assertEquals(aggregate.getLastSubmitTime(), result.getLastSubmitTime());
    }

    @Test
    void participantsCombinesAreaUserBatchesAndEmptyAreaReturnsZero() {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        when(answerReportMapper.selectParticipants(1, List.of(10L, 20L)))
                .thenReturn(aggregate(4, 2, 1));
        AnswerStatQueryDTO query = statQuery();
        query.setCity(" 贵阳市 ");
        query.setCounty("云岩区");

        AnswerParticipantsVO result = service.participants(query);
        assertEquals(4, result.getSubmittedRows());

        ArgumentCaptor<ExamUserIdQueryDTO> captor = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        verify(authUserClient).listIdsByCondition(captor.capture());
        assertEquals("贵阳市", captor.getValue().getCity());
        assertEquals("云岩区", captor.getValue().getCounty());
        assertEquals(5000, captor.getValue().getLimit());
        assertNull(captor.getValue().getAfterId());

        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of()));
        AnswerParticipantsVO empty = service.participants(query);
        assertEquals(0, empty.getSubmittedPeople());
        verify(answerReportMapper, never()).selectParticipants(1, List.of());
    }

    @Test
    void participantsStreamsAreaUsersAcrossCursorPages() {
        List<Long> firstPage = LongStream.rangeClosed(1, 5000).boxed().toList();
        when(authUserClient.listIdsByCondition(any()))
                .thenReturn(Result.ok(firstPage), Result.ok(List.of(6000L)));
        when(answerReportMapper.selectParticipants(any(), anyList()))
                .thenReturn(aggregate(0, 0, 0));
        when(answerReportMapper.selectParticipants(1, List.of(6000L)))
                .thenReturn(aggregate(1, 1, 0));
        AnswerStatQueryDTO query = statQuery();
        query.setCity("贵阳市");

        AnswerParticipantsVO result = service.participants(query);

        assertEquals(1, result.getSubmittedRows());
        ArgumentCaptor<ExamUserIdQueryDTO> captor = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        verify(authUserClient, org.mockito.Mockito.times(2))
                .listIdsByCondition(captor.capture());
        assertNull(captor.getAllValues().get(0).getAfterId());
        assertEquals(5000L, captor.getAllValues().get(1).getAfterId());
        assertEquals(5000, captor.getAllValues().get(1).getLimit());
    }

    @Test
    void countByCityReturnsSortedDeduplicatedPeople() {
        when(answerReportMapper.selectSubmittedUserIdsPage(1, 0L, 20_000))
                .thenReturn(List.of(1L, 2L, 3L));
        when(authUserClient.countRegionsByIds(List.of(1L, 2L, 3L))).thenReturn(Result.ok(List.of(
                new UserRegionCountVO("贵阳市", "云岩区", 1L),
                new UserRegionCountVO("贵阳市", "南明区", 1L),
                new UserRegionCountVO("遵义市", "红花岗区", 1L))));

        List<AnswerCityCountVO> result = service.countByCity(1);

        assertEquals(List.of(
                new AnswerCityCountVO("贵阳市", 2),
                new AnswerCityCountVO("遵义市", 1)
        ), result);
    }

    @Test
    void countByCountyKeepsCityCountyPairAndMissingCounty() {
        when(answerReportMapper.selectSubmittedUserIdsPage(1, 0L, 20_000))
                .thenReturn(List.of(1L, 2L, 3L));
        when(authUserClient.countRegionsByIds(List.of(1L, 2L, 3L))).thenReturn(Result.ok(List.of(
                new UserRegionCountVO("贵阳市", "云岩区", 1L),
                new UserRegionCountVO("贵阳市", null, 1L),
                new UserRegionCountVO("遵义市", "红花岗区", 1L))));

        List<AnswerCountyCountVO> result = service.countByCounty(1);

        assertEquals(List.of(
                new AnswerCountyCountVO("贵阳市", null, 1),
                new AnswerCountyCountVO("贵阳市", "云岩区", 1),
                new AnswerCountyCountVO("遵义市", "红花岗区", 1)
        ), result);
    }

    @Test
    void countByCityUsesSharedProfileCache() {
        when(valueOperations.get(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION)).thenReturn("7");
        when(valueOperations.get(RedisKeys.scopedSummaryAnswerVersion(1))).thenReturn("11");
        when(valueOperations.get("survey:exam:report:eligible-profile-counts:v2:7:11:1")).thenReturn(
                "{\"totalPeople\":3,\"regionCounts\":["
                        + "{\"city\":\"贵阳市\",\"county\":\"云岩区\",\"count\":2},"
                        + "{\"city\":\"遵义市\",\"county\":\"红花岗区\",\"count\":1}]}");

        List<AnswerCityCountVO> result = service.countByCity(1);

        assertEquals(List.of(
                new AnswerCityCountVO("贵阳市", 2),
                new AnswerCityCountVO("遵义市", 1)
        ), result);
        verify(answerReportMapper, never()).selectSubmittedUserIdsPage(any(), any(), anyInt());
    }

    @Test
    void profileCacheMovesToNewKeyWhenRosterVersionChanges() {
        when(valueOperations.get(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION)).thenReturn("8");
        when(valueOperations.get(RedisKeys.scopedSummaryAnswerVersion(1))).thenReturn("11");
        when(answerReportMapper.selectSubmittedUserIdsPage(1, 0L, 20_000)).thenReturn(List.of());

        assertEquals(List.of(), service.countByCity(1));

        verify(answerReportMapper).selectSubmittedUserIdsPage(1, 0L, 20_000);
        verify(valueOperations).get("survey:exam:report:eligible-profile-counts:v2:8:11:1");
    }

    @Test
    void trendSupportsHourAndDayAndValidatesRange() {
        AnswerTrendPoint point = new AnswerTrendPoint();
        point.setBucket("2026-11-02 10:00");
        point.setCount(4L);
        when(answerReportMapper.selectTrendByHour(1,
                LocalDateTime.of(2026, 11, 2, 0, 0),
                LocalDateTime.of(2026, 11, 3, 0, 0)))
                .thenReturn(List.of(point));

        AnswerTrendQueryDTO query = trendQuery();
        List<AnswerTrendVO> result = service.trend(query);
        assertEquals(List.of(new AnswerTrendVO("2026-11-02 10:00", 4)), result);

        query.setBucket("invalid");
        assertThrows(BizException.class, () -> service.trend(query));

        query.setBucket("day");
        query.setFrom("2026-11-04 00:00:00");
        assertThrows(BizException.class, () -> service.trend(query));
        verify(answerReportMapper, never()).selectTrendByDay(any(), any(), any());
    }

    @Test
    void rejectsInvalidQuestionnaireAndKeepsNullFirstAndLastTime() {
        AnswerStatQueryDTO query = statQuery();
        query.setQuestionnaireId(0);
        assertThrows(BizException.class, () -> service.participants(query));

        AnswerParticipantAggregate empty = aggregate(0, 0, 0);
        empty.setFirstSubmitTime(null);
        empty.setLastSubmitTime(null);
        when(answerReportMapper.selectQuestionnaireAggregate(1)).thenReturn(empty);
        AnswerParticipantsVO result = service.participants(statQuery());
        assertNull(result.getFirstSubmitTime());
        assertNull(result.getLastSubmitTime());
    }

    private AnswerStatQueryDTO statQuery() {
        AnswerStatQueryDTO query = new AnswerStatQueryDTO();
        query.setQuestionnaireId(1);
        return query;
    }

    private AnswerTrendQueryDTO trendQuery() {
        AnswerTrendQueryDTO query = new AnswerTrendQueryDTO();
        query.setQuestionnaireId(1);
        query.setFrom("2026-11-02 00:00:00");
        query.setTo("2026-11-03 00:00:00");
        query.setBucket("hour");
        return query;
    }

    private AnswerParticipantAggregate aggregate(long rows, long people, long repeat) {
        AnswerParticipantAggregate aggregate = new AnswerParticipantAggregate();
        aggregate.setSubmittedRows(rows);
        aggregate.setSubmittedPeople(people);
        aggregate.setRepeatPeople(repeat);
        aggregate.setFirstSubmitTime(LocalDateTime.of(2026, 11, 2, 8, 0));
        aggregate.setLastSubmitTime(LocalDateTime.of(2026, 11, 2, 9, 0));
        return aggregate;
    }

}
