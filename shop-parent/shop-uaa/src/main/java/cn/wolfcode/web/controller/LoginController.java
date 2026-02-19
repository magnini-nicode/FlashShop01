package cn.wolfcode.web.controller;

import cn.wolfcode.common.constants.CommonConstants;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.UserLogin;
import cn.wolfcode.domain.UserResponse;
import cn.wolfcode.service.IUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/token")
public class LoginController {
    @Autowired
    private IUserService userService;

    @PostMapping
    public Result<UserResponse> login(@RequestBody UserLogin userLogin,
                                      @RequestHeader(value = CommonConstants.REAL_IP, required = false) String ip,
                                      @RequestHeader(value = CommonConstants.TOKEN_NAME, required = false) String token){
        UserResponse userResponse = userService.login(userLogin.getPhone(), userLogin.getPassword(), ip ,token);
        return Result.success(userResponse);
    }
 }
