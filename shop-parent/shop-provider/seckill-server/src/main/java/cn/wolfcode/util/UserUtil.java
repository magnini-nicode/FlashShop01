package cn.wolfcode.util;

import com.alibaba.fastjson.JSON;
import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.redis.CommonRedisKey;
import org.springframework.data.redis.core.StringRedisTemplate;

public class UserUtil {
    public static UserInfo getUser(StringRedisTemplate redisTemplate, String token){
        String strObj = redisTemplate.opsForValue().get(CommonRedisKey.USER_TOKEN.getRealKey(token));
        UserInfo userInfo = JSON.parseObject(strObj, UserInfo.class);
        return userInfo;
    }
}
