package com.campus.event.module.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.notice.entity.Notice;
import org.apache.ibatis.annotations.Mapper;

/**
 * notice 的读写入口。
 *
 * <p>写入走 BaseMapper.insert；M9 的列表、未读数、已读标记等查询后续加到本接口。
 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {
}
