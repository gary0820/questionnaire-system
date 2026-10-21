package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test73;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test73Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test73> list);
    
}
