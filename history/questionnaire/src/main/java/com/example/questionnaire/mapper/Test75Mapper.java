package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test75;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test75Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test75> list);
    
}
