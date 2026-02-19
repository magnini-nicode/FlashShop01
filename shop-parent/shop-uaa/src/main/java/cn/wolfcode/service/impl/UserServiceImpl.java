package cn.wolfcode.service.impl;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.domain.LoginLog;
import cn.wolfcode.domain.UserLogin;
import cn.wolfcode.domain.UserResponse;
import cn.wolfcode.mapper.UserMapper;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.redis.CommonRedisKey;
import cn.wolfcode.redis.UaaRedisKey;
import cn.wolfcode.service.IUserService;
import cn.wolfcode.util.MD5Util;
import cn.wolfcode.web.msg.UAACodeMsg;
import com.alibaba.fastjson.JSON;
import org.apache.commons.lang.StringUtils;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.UUID;

@Service
public class UserServiceImpl implements IUserService {
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    private UserLogin getUser(Long phone){
        UserLogin userLogin;
        String hashKey = UaaRedisKey.USER_HASH.getRealKey("");
        String zSetKey = UaaRedisKey.USER_ZSET.getRealKey("");
        String userKey = String.valueOf(phone);

        String objStr = (String) redisTemplate.opsForHash().get(hashKey,String.valueOf(phone));

        if(StringUtils.isEmpty(objStr)){
            userLogin = userMapper.selectUserLoginByPhone(phone);
            redisTemplate.opsForHash().put(hashKey,userKey, JSON.toJSONString(userLogin));
        }else{
            userLogin = JSON.parseObject(objStr,UserLogin.class);
        }
        redisTemplate.opsForZSet().add(zSetKey, userKey, System.currentTimeMillis());
        return userLogin;
    }

    @Override
    public UserResponse login(Long phone, String password, String ip, String token) {
        LoginLog loginLog = new LoginLog(phone, ip ,new Date());
        rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC,loginLog);

        UserInfo userInfo = getByToken(token);
        if(userInfo == null){
            UserLogin userLogin = this.getUser(phone);
            if(userLogin == null || !userLogin.getPassword().equals(MD5Util.encode(password,userLogin.getSalt()))){
                loginLog.setState(LoginLog.LOGIN_FAIL);
                rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC+"+"+LoginLog.LOGIN_FAIL, loginLog);
                throw new BusinessException(UAACodeMsg.LOGIN_ERROR);
            }

            userInfo = userMapper.selectUserInfoPhone(phone);
            userInfo.setLoginIp(ip);
            token = createToken(userInfo);
            rocketMQTemplate.sendOneWay(MQConstant.LOGIN_TOPIC,loginLog);
        }
        return new UserResponse(token,userInfo);
    }
    private String createToken(UserInfo userInfo){
        String token = UUID.randomUUID().toString().replace("-","");
        CommonRedisKey redisKey = CommonRedisKey.USER_TOKEN;
        redisTemplate.opsForValue().set(redisKey.getRealKey(token),JSON.toJSONString(userInfo),redisKey.getExpireTime(),redisKey.getUnit());
        return token;
    }

    private UserInfo getByToken(String token){
        String strObj = redisTemplate.opsForValue().get(CommonRedisKey.USER_TOKEN.getRealKey(token));
        if(StringUtils.isEmpty(strObj)){
            return null;
        }
        return JSON.parseObject(strObj, UserInfo.class);
    }
}
