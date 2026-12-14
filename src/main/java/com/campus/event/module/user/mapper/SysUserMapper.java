package com.campus.event.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.user.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * sys_user 的读写入口，常规查询全部走 BaseMapper 的 LambdaWrapper。
 *
 * <p>逻辑删除由全局配置接管，本 Mapper 的 selectById 自动带 deleted = 0；
 * 需要查已删除账号时只能手写 XML，本模块不提供这种需求。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
