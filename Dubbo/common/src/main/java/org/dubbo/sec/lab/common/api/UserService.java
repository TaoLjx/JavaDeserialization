package org.dubbo.sec.lab.common.api;

import org.dubbo.sec.lab.common.model.User;

public interface UserService {
    User findUser(Long id);
}
