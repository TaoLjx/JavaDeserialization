package org.dubbo.sec.lab.common.api;

import org.dubbo.sec.lab.common.model.Order;
import java.util.List;

public interface OrderService {
    List<Order> findOrders(Long userId);
}
