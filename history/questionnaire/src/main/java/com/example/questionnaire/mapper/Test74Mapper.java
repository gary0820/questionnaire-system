package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test74;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test74Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test74> list);
    
}
