package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test34;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test34Mapper {
    int batchUpdate(@Param("list") List<Test34> list);
}
