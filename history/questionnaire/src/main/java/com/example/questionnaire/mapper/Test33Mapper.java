package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test33;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface Test33Mapper {
    int batchUpdate(@Param("list") List<Test33> list);
}
