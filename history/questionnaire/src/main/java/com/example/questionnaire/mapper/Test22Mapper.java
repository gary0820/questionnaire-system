package com.example.questionnaire.mapper;

import com.example.questionnaire.entity.Test22;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface Test22Mapper {
    
    Test22 findByUsername(@Param("username") String username);

    int batchUpdate(@Param("list") List<Test22> list);
}
