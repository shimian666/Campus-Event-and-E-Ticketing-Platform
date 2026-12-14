package com.campus.event.module.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.event.module.order.entity.OrderItem;
import com.campus.event.module.order.vo.OrderItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * order_item 的读取入口。写入只有下单时一次 insert，用 BaseMapper 即可。
 */
@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {

    /** 订单明细快照，供订单详情展示。 */
    List<OrderItemVO> selectByOrderId(@Param("orderId") Long orderId);
}
