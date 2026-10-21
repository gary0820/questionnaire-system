package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test43;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test43Mapper {
    int batchUpdate(@Param("list") List<Test43> list);
}
