package cn.wolfcode.web.controller;

import cn.wolfcode.common.constants.CommonConstants;
import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.common.web.anno.RequireLogin;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderMessage;
import cn.wolfcode.mq.callback.DefaultMQMessageCallback;
import cn.wolfcode.redis.CommonRedisKey;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.util.DateUtil;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/order")
@Slf4j
public class OrderInfoController {
    public static final Map<Long, Boolean> LOCAL_STOCK_COUNT_FLAG_CACHE = new ConcurrentHashMap<>();

    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    @Autowired
    private IOrderInfoService orderInfoService;

    @RequireLogin
    @RequestMapping("/doSeckill")
    public Result<String> doSeckill(Integer time, Long seckillId, @RequestHeader(CommonConstants.TOKEN_NAME) String token) {
        UserInfo userInfo = this.getUserByToken(token);
        SeckillProductVo vo = seckillProductService.selectByIdAndTime(seckillId, time);
        if(vo == null){
            throw new BusinessException(SeckillCodeMsg.REMOTE_DATA_ERROR);
        }
        if(!DateUtil.isLegalTime(vo.getStartDate(),time)){
            throw new BusinessException(SeckillCodeMsg.OUT_OF_SECKILL_TIME_ERROR);
        }

        Boolean flag = LOCAL_STOCK_COUNT_FLAG_CACHE.get(seckillId);
        if(flag != null && flag){
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }

        int max = 1;
        String userOrderCountKey = SeckillRedisKey.SECKILL_ORDER_HASH.join(seckillId+"");
        Long increment = redisTemplate.opsForHash().increment(userOrderCountKey, userInfo.getPhone()+"",1);
        if(increment > max){
            throw new BusinessException(SeckillCodeMsg.REPEAT_SECKILL);
        }

        String stockCountKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH.join(time+"");
        long remain = redisTemplate.opsForHash().increment(stockCountKey,seckillId+"",-1);
        if(remain < 0){
            LOCAL_STOCK_COUNT_FLAG_CACHE.put(seckillId,true);
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }

        rocketMQTemplate.asyncSend(MQConstant.ORDER_PENDING_TOPIC, new OrderMessage(time, seckillId, token, userInfo.getPhone()),new DefaultMQMessageCallback());
        return Result.success("成功加入下单队列，正在排队中...");

    }


    private UserInfo getUserByToken(String token) {
        return JSON.parseObject(redisTemplate.opsForValue().get(CommonRedisKey.USER_TOKEN.getRealKey(token)), UserInfo.class);
    }

    @RequireLogin
    @GetMapping("/find")
    public Result<OrderInfo> findById(String orderNo, @RequestHeader(CommonConstants.TOKEN_NAME) String token){
        UserInfo userInfo = getUserByToken(token);
        OrderInfo orderInfo = orderInfoService.findByOrderNo(orderNo,userInfo.getPhone());
        return Result.success(orderInfo);
    }
}
