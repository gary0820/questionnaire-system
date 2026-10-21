package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test41;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test41Mapper {
    int batchUpdate(@Param("list") List<Test41> list);
}
