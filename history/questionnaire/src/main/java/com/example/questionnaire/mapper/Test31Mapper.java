package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test31;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test31Mapper {
    int batchUpdate(@Param("list") List<Test31> list);
}
