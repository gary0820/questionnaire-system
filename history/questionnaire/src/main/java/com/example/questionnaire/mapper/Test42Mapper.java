package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test42;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test42Mapper {
    int batchUpdate(@Param("list") List<Test42> list);
}
