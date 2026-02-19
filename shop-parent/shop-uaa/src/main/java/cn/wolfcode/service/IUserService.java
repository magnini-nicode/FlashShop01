package cn.wolfcode.service;

import cn.wolfcode.domain.UserResponse;

public interface IUserService {
    UserResponse login(Long phone, String password, String ip, String token);
}
