package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test76;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test76Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test76> list);
    
}
