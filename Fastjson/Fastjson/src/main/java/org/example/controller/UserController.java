package org.example.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import org.example.model.ApiResponse;
import org.example.model.User;
import org.example.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    @Autowired
    private UserService userService;

    /**
     * Create a new user.
     * Uses typed deserialization — safe against @type injection.
     */
    @PostMapping("/users")
    public ApiResponse<User> createUser(@RequestBody String jsonData) {
        log.info("[CREATE USER] Received: {}", jsonData);
        User user = JSON.parseObject(jsonData, User.class);
        userService.createUser(user);
        log.info("[CREATE USER] Created: {}", user);
        return ApiResponse.success("User created successfully", user);
    }

    /**
     * Get user by ID.
     */
    @GetMapping("/users/{id}")
    public ApiResponse<User> getUser(@PathVariable Long id) {
        User user = userService.getUser(id);
        if (user == null) {
            return ApiResponse.error(404, "User not found: " + id);
        }
        return ApiResponse.success(user);
    }

    /**
     * List all users.
     */
    @GetMapping("/users")
    public ApiResponse<java.util.List<User>> listUsers() {
        return ApiResponse.success(userService.listUsers());
    }

    /**
     * Generic data import endpoint — accepts flexible JSON from external systems.
     *
     * VULNERABLE: Uses JSON.parse() without specifying a target type.
     * Fastjson 1.2.24 has autoType enabled by default, so an attacker can
     * specify "@type" in the JSON to instantiate arbitrary classes.
     */
    @PostMapping("/data/import")
    public ApiResponse<?> importData(@RequestBody String jsonData) {
        log.info("[DATA IMPORT] Received: {}", jsonData);
        Object data = JSON.parse(jsonData);
        log.info("[DATA IMPORT] Parsed type: {}", data.getClass().getName());
        return ApiResponse.success("Data imported successfully", data);
    }
}
