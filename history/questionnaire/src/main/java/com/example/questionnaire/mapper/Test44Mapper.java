package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test44;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test44Mapper {
    int batchUpdate(@Param("list") List<Test44> list);
}
