package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.SysOrg;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 机构单表操作。@author survey @since 2026-11-10 */
@Mapper
public interface SysOrgMapper extends BaseMapper<SysOrg> {
    /** 机构树同步时批量写入，避免 7000+ 次远程数据库往返。 */
    int insertBatch(@Param("organizations") List<SysOrg> organizations);
}
