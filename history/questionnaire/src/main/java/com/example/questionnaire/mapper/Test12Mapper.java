package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test11;
import com.example.questionnaire.entity.Test12;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface Test12Mapper {
    
    void submit(Test12 test12);
    
    Test12 findByUsername(@Param("username") String username);

    int batchUpdate(@Param("list") List<Test12> list);
}
