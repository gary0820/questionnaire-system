package com.guizhou.survey.report.provider.impl;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.CitySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.provider.dto.TrendDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 假数据实现 —— 让 report 的开发不等 exam。
 *
 * <p>用 {@code --spring.profiles.active=dev,mock} 启动即生效。
 *
 * <p><b>关键设计：分子是假的，分母是真的。</b>
 * 「已交人数」由本类造，但「应签人数」来自 auth 的真实名单 —— 如果两边各造各的，
 * 首页会出现「完成率 300 万%」这种荒唐数字（第一版真踩过：mock 造 18 万，真实应签 6 人），
 * 联调时根本看不出图表对不对。
 * 所以这里先向 auth 拿真实应签数，再按固定的 68% 造已交数，
 * 完成率、各市州进度全部自洽。
 *
 * <p>造数规则刻意写得<b>确定性</b>（不引随机数）：刷新页面图表不会跳，
 * 联调时才能判断「是我改坏了还是数据随机」。
 *
 * @author report
 * @since 2026-11-02
 */
@Slf4j
@Component
@Profile("mock")
@RequiredArgsConstructor
public class MockAnswerProvider implements AnswerDataProvider {

    /** 造出来的完成率（%），让首页进度环看着像个真实监测。 */
    private static final int SUBMIT_RATE = 68;

    /** 库里还没导名单时的兜底应签总数，否则图表一片空白，看不出样式对不对。 */
    private static final int FAKE_TOTAL = 12000;

    /** 9 个市州，顺序固定（前端 RegionCompareChart 按这个顺序画）。 */
    private static final String[] CITIES = {
            "贵阳市", "遵义市", "六盘水市", "安顺市", "毕节市",
            "铜仁市", "黔西南州", "黔东南州", "黔南州"
    };

    /** 各市州占总量的百分比，加起来 100。 */
    private static final int[] CITY_WEIGHT = {23, 21, 11, 8, 14, 10, 4, 5, 4};

    private final AuthUserClient authUserClient;

    @Override
    public ParticipantsDTO participants(Integer questionnaireId, String city, String county) {
        int people = submittedTotal(questionnaireId);
        ParticipantsDTO dto = new ParticipantsDTO();
        dto.setSubmittedPeople(people);
        // 重复提交按 1.7% 估，同一个人交两次左右
        dto.setSubmittedRows(people + people * 17 / 1000);
        dto.setRepeatPeople(people * 17 / 1000);
        dto.setFirstSubmitTime(LocalDateTime.of(2026, 10, 22, 8, 3, 12));
        dto.setLastSubmitTime(LocalDateTime.of(2026, 11, 2, 11, 42, 31));
        return dto;
    }

    @Override
    public List<CitySubmittedDTO> countByCity(Integer questionnaireId) {
        List<CitySubmittedDTO> list = new ArrayList<>();
        submittedByCity(questionnaireId).forEach((city, count) -> {
            CitySubmittedDTO dto = new CitySubmittedDTO();
            dto.setCity(city);
            dto.setSubmittedPeople(count);
            list.add(dto);
        });
        return list;
    }

    @Override
    public List<CityCountySubmittedDTO> countByCounty(Integer questionnaireId) {
        // 分母用 auth 的真实区县应签数，分子按同一个完成率折算：
        // 这样「市州行」和它的「区县行」加起来必须相等，联调时才能拿这个当校验点。
        List<CityCountySubmittedDTO> list = new ArrayList<>();
        for (CityCountyCountVO c : authUserClient.countByCounty(questionnaireId).orThrow()) {
            int total = c.getCount() == null ? 0 : c.getCount().intValue();
            CityCountySubmittedDTO dto = new CityCountySubmittedDTO();
            dto.setCity(c.getCity());
            dto.setCounty(c.getCounty());
            dto.setSubmittedPeople(total * SUBMIT_RATE / 100);
            list.add(dto);
        }
        return list;
    }

    @Override
    public List<TrendDTO> trend(Integer questionnaireId, String from, String to, String bucket) {
        int people = submittedTotal(questionnaireId);
        LocalDateTime start = LocalDateTime.of(2026, 10, 22, 8, 0);
        // 把总量摊到 24 个小时桶里，权重先高后低，让折线有形状
        int weightSum = 0;
        for (int i = 0; i < 24; i++) {
            weightSum += 24 - i;
        }
        List<TrendDTO> list = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            TrendDTO dto = new TrendDTO();
            dto.setBucket(start.plusHours(i).toString().replace('T', ' '));
            dto.setCount(people * (24 - i) / weightSum);
            list.add(dto);
        }
        return list;
    }

    private int submittedTotal(Integer questionnaireId) {
        return submittedByCity(questionnaireId).values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * 各市州「已交人数」= 真实应签数 × 完成率。
     *
     * <p>库里还没导名单时（应签为 0）退回一份 9 市州的假分母，
     * 否则首页三个图全是空的，看不出样式对不对。
     */
    private Map<String, Integer> submittedByCity(Integer questionnaireId) {
        Map<String, Integer> map = new LinkedHashMap<>();
        List<CityUserCountVO> expected = authUserClient.countByCity(questionnaireId).orThrow();
        if (expected.isEmpty()) {
            for (int i = 0; i < CITIES.length; i++) {
                map.put(CITIES[i], FAKE_TOTAL * CITY_WEIGHT[i] / 100 * SUBMIT_RATE / 100);
            }
            return map;
        }
        for (CityUserCountVO c : expected) {
            int total = c.getCount() == null ? 0 : c.getCount().intValue();
            map.put(c.getCity() == null ? "未填写地区" : c.getCity(), total * SUBMIT_RATE / 100);
        }
        return map;
    }
}
