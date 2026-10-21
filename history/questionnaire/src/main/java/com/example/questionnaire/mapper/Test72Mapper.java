package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test72;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test72Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test72> list);
    
}
