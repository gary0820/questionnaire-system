package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test51;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test51Mapper {
    

    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test51> list);
    
}
