package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test61;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test61Mapper {
    

    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test61> list);
    
}