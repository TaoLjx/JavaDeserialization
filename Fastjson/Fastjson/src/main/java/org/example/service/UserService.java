package org.example.service;

import org.example.model.User;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class UserService {

    private final Map<Long, User> userStore = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public UserService() {
        // Pre-populate with sample users
        createUser(new User(null, "admin", "admin@company.com", "ADMIN", "IT"));
        createUser(new User(null, "zhangsan", "zhangsan@company.com", "USER", "Engineering"));
        createUser(new User(null, "lisi", "lisi@company.com", "USER", "Marketing"));
    }

    public User createUser(User user) {
        if (user.getId() == null) {
            user.setId(idGenerator.getAndIncrement());
        }
        userStore.put(user.getId(), user);
        return user;
    }

    public User getUser(Long id) {
        return userStore.get(id);
    }

    public List<User> listUsers() {
        return new ArrayList<>(userStore.values());
    }
}
