package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test32;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test32Mapper {
    int batchUpdate(@Param("list") List<Test32> list);
}
