package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test71;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Test71Mapper {
    
    
    int batchUpdate(@org.apache.ibatis.annotations.Param("list") java.util.List<Test71> list);
    
}
