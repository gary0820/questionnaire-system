package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test21;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface Test21Mapper {
    
    void submit(Test21 test21);
    
    Test21 findByUsername(@Param("username") String username);

    int batchUpdate(@Param("list") List<Test21> list);
}
