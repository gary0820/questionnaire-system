package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test11;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface Test11Mapper {
    
    void submit(Test11 test11);
    
    Test11 findByUsername(@Param("username") String username);

    int batchUpdate(@Param("list") List<Test11> list);
}
