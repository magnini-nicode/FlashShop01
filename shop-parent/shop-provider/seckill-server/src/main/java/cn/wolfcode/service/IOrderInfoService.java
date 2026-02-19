package cn.wolfcode.service;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.mq.OrderTimeoutMessage;

public interface IOrderInfoService {
    OrderInfo selectByUserIdAndSeckillId(Long phone, Long seckillId, Integer time);
    String doSeckill(UserInfo userInfo, SeckillProductVo vo);
    OrderInfo findByOrderNo(String orderNo);
    OrderInfo findByOrderNo(String orderNo, Long userId);
    void checkPyTimeout(OrderTimeoutMessage message);
    void syncStock(Long seckillId, Long userPhone);
    String alipay(String orderNo, String token);
    void alipaySuccess(String orderNo,String tradeNo, String totalAmount);
    void refund(String orderNo, String token);
    void changeRefundStatus(OrderInfo orderInfo, String reason);
    void integralPay(String orderNo, String token);
}
