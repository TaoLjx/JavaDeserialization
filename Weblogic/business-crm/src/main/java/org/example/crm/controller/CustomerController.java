package org.example.crm.controller;

import org.example.crm.model.Customer;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final Map<Long, Customer> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1);

    public CustomerController() {
        initDemoData();
    }

    private void initDemoData() {
        Customer[][] data = {
            {new Customer(0L, "张三", "13800138001", "zhangsan@abc.com", "ABC科技有限公司", "VIP")},
            {new Customer(0L, "李四", "13900139002", "lisi@xyz.com", "XYZ集团", "普通")},
            {new Customer(0L, "王五", "13700137003", "wangwu@def.com", "DEF实业", "VIP")},
        };
        for (Customer[] d : data) {
            long id = idGen.getAndIncrement();
            d[0].setId(id);
            store.put(id, d[0]);
        }
    }

    @GetMapping
    public List<Customer> list() {
        return new ArrayList<>(store.values());
    }

    @GetMapping("/{id}")
    public Customer get(@PathVariable Long id) {
        return store.get(id);
    }

    @PostMapping
    public Customer create(@RequestBody Customer c) {
        c.setId(idGen.getAndIncrement());
        store.put(c.getId(), c);
        return c;
    }

    @PutMapping("/{id}")
    public Customer update(@PathVariable Long id, @RequestBody Customer c) {
        c.setId(id);
        store.put(id, c);
        return c;
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        store.remove(id);
        return "{\"ok\":true}";
    }
}
