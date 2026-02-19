package cn.wolfcode.service.impl;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.*;
import cn.wolfcode.feign.AlipayFeignApi;
import cn.wolfcode.feign.IntegralFeignApi;
import cn.wolfcode.mapper.OrderInfoMapper;
import cn.wolfcode.mapper.PayLogMapper;
import cn.wolfcode.mapper.RefundLogMapper;
import cn.wolfcode.mq.MQConstant;
import cn.wolfcode.mq.OrderTimeoutMessage;
import cn.wolfcode.mq.callback.DefaultMQMessageCallback;
import cn.wolfcode.redis.CommonRedisKey;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.IOrderInfoService;
import cn.wolfcode.service.ISeckillProductService;
import cn.wolfcode.util.IdGenerateUtil;
import cn.wolfcode.web.msg.SeckillCodeMsg;
import com.alibaba.fastjson.JSON;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Date;

@RefreshScope
@Service
@Slf4j
public class OrderInfoServiceImpl implements IOrderInfoService {
    @Autowired
    private ISeckillProductService seckillProductService;
    @Autowired
    private OrderInfoMapper orderInfoMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;
    @Autowired
    private PayLogMapper payLogMapper;
    @Autowired
    private RefundLogMapper refundLogMapper;
    @Autowired
    private AlipayFeignApi alipayFeignApi;
    @Autowired
    private IntegralFeignApi integralFeignApi;

    @Value("${pay.returnUrl}")
    private String returnUrl;
    @Value("${pay.notifyUrl}")
    private String notifyUrl;

    @Override
    public OrderInfo selectByUserIdAndSeckillId(Long userId, Long seckillId, Integer time){
        return orderInfoMapper.selectByUserIdAndSeckillId(userId,seckillId,time);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String doSeckill(UserInfo userInfo, SeckillProductVo vo){
        int row = seckillProductService.decrStockCount(vo.getId(), vo.getTime());
        if(row <= 0){
            throw new BusinessException(SeckillCodeMsg.SECKILL_STOCK_OVER);
        }

        OrderInfo orderInfo = this.buildOrderInfo(userInfo,vo);
        orderInfoMapper.insert(orderInfo);
        return orderInfo.getOrderNo();
    }

    @Override
    public OrderInfo findByOrderNo(String orderNo){
        return orderInfoMapper.find(orderNo);
    }

    @Override
    public OrderInfo findByOrderNo(String orderNo, Long userId){
      OrderInfo orderInfo = null;
      String orderKey = SeckillRedisKey.SECKILL_ORDER_HASH.join(userId+"");
      String json = (String) redisTemplate.opsForHash().get(orderKey, orderNo);
      if(StringUtils.isEmpty(json)){
          OrderInfo orderInfoInDB = orderInfoMapper.find(orderNo);
          log.info("[订单详情] 从 MySQL 中查询到订单详情数据：{}", JSON.toJSONString(orderInfoInDB));
          if(orderInfoInDB != null && orderInfoInDB.getUserId().equals(userId)){
              orderInfo = orderInfoInDB;
              redisTemplate.opsForHash().put(orderKey, orderNo,JSON.toJSONString(orderInfoInDB));

          }
      }else{
          log.info("[订单详情] 从 Redis 中查询到订单详情数据：{}", json);
          orderInfo = JSON.parseObject(json, OrderInfo.class);
      }
      return orderInfo;
    }

    @Transactional
    @Override
    public void checkPyTimeout(OrderTimeoutMessage message){
        int row = orderInfoMapper.updateCancelStatus(message.getOrderNo(), OrderInfo.STATUS_TIMEOUT);
        if(row > 0){
            seckillProductService.incryStockCount(message.getSeckillId());
            this.syncStock(message.getSeckillId(), message.getUserPhone());
        }
    }

    @Override
    public void syncStock(Long seckillId, Long userPhone){
        redisTemplate.opsForHash().delete(SeckillRedisKey.SECKILL_ORDER_HASH.join(seckillId+""), userPhone+"");

        SeckillProduct sp = seckillProductService.findById(seckillId);
        /*一句话点透：这里的 + "" 是一种极简的“强制类型转换逻辑”。它的目的只有一个：把 Long 或 Integer 类型的数字，瞬间变成 String 类型，以满足 Redis 方法对参数类型的硬性要求。*/
        String key = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH.join(sp.getTime()+"");
        redisTemplate.opsForHash().put(key, sp.getId()+"", sp.getStockCount()+"");

        rocketMQTemplate.asyncSend(MQConstant.CANCEL_SECKILL_OVER_SIGE_TOPIC,seckillId,new DefaultMQMessageCallback());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String alipay(String orderNo, String token){
       OrderInfo orderInfo = this.findByOrderNo(orderNo);
       if(!orderInfo.getStatus().equals(OrderInfo.STATUS_ARREARAGE)){
           throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
       }

       this.checkOrderUser(token, orderInfo);

       PayVo payVo = this.buildPayVo(orderInfo);
       Result<String> result = alipayFeignApi.doPay(payVo);

       if(result == null || result.hasError()){
           throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
       }

       return result.getData();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void alipaySuccess(String orderNo,String tradeNo, String totalAmount){
        OrderInfo orderInfo = this.findByOrderNo(orderNo);
        if(orderInfo==null){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        if(!orderInfo.getStatus().equals(OrderInfo.STATUS_ARREARAGE)){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        if(!orderInfo.getSeckillPrice().equals(new BigDecimal(totalAmount))){
            throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
        }

        try{
            PayLog log = this.buildPayLog(tradeNo,orderInfo,PayLog.PAY_TYPE_ONLINE);
            payLogMapper.insert(log);

            int row = orderInfoMapper.changePayStatus(orderNo, OrderInfo.STATUS_ACCOUNT_PAID,OrderInfo.PAY_TYPE_ONLINE);
            if(row == 0){
                throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
            }
        }catch(SQLException e){
            throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void refund(String orderNo, String token){
        log.info("[退款请求] 收到退款请求 orderNo={}, token={}", orderNo, token);
        OrderInfo orderInfo = this.findByOrderNo(orderNo);
        if(orderInfo==null){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        this.checkOrderUser(token,orderInfo);

        if(!OrderInfo.STATUS_ACCOUNT_PAID.equals(orderInfo.getStatus())){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        if(orderInfo.getPayType() == OrderInfo.PAY_TYPE_ONLINE){
            RefundVo vo = this.buildRefundVo(orderInfo);
            Result<Boolean> result = alipayFeignApi.refund(vo);

            if(result == null || result.hasError()||!result.getData()){
                log.warn("[退款操作] 支付宝退款失败：{}", JSON.toJSONString(result));
                throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
            }

            this.changeRefundStatus(orderInfo, vo.getRefundReason());
            return;
        }

        IntegralRefundVo refundVo = new IntegralRefundVo(orderInfo.getUserId(), orderNo, orderInfo.getIntergral(),"积分退款：" + orderInfo.getProductName());
        log.info("[退款请求] 进行积分退款操作，发送事务消息：{}", JSON.toJSONString(refundVo));
        Message<IntegralRefundVo> message = MessageBuilder.withPayload(refundVo).setHeader("orderNo", orderNo).build();
        TransactionSendResult result = rocketMQTemplate.sendMessageInTransaction("integral_refund_tx_group",
                "integral_refund",message,orderNo);
        log.info("[退款请求] 发送事务消息结果：SendState={}, txState={}", result.getSendStatus(), result.getLocalTransactionState());

        if(result.getLocalTransactionState() == LocalTransactionState.ROLLBACK_MESSAGE){
            throw new BusinessException(SeckillCodeMsg.REFUND_ERROR);
        }
    }

    @Override
    public void changeRefundStatus(OrderInfo orderInfo,String reason){
        int row = orderInfoMapper.changeRefundStatus(orderInfo.getOrderNo(),OrderInfo.STATUS_REFUND);
        if(row == 0){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        RefundLog log = this.buildRefundLog(orderInfo, reason);
        refundLogMapper.insert(log);
    }

    @GlobalTransactional(rollbackFor = Exception.class)
    @Override
    public void integralPay(String orderNo, String token){
        OrderInfo orderInfo = this.findByOrderNo(orderNo);
        if(orderInfo == null){
            throw new BusinessException(SeckillCodeMsg.REMOTE_DATA_ERROR);
        }

        this.checkOrderUser(token,orderInfo);

        if(!OrderInfo.STATUS_ARREARAGE.equals(orderInfo.getStatus())){
            throw new BusinessException(SeckillCodeMsg.ORDER_STATUS_ERROR);
        }

        OperateIntergralVo vo = this.buildIntegralVo(orderInfo);
        Result<String> result = integralFeignApi.doPay(vo);
        if(result.hasError()){
            throw new BusinessException(new CodeMsg(result.getCode(),result.getMsg()));
        }
        int row = orderInfoMapper.changePayStatus(orderNo,OrderInfo.STATUS_ACCOUNT_PAID,OrderInfo.PAY_TYPE_INTERGRAL);
        if(row == 0){
            throw new BusinessException(SeckillCodeMsg.PAY_SERVER_ERROR);
        }

        try{
            PayLog log = this.buildPayLog(result.getData(),orderInfo,PayLog.PAY_TYPE_INTERGRAL);
            payLogMapper.insert(log);
        }catch(SQLException e){
            throw new BusinessException(SeckillCodeMsg.REPEAT_PAY_ERROR);
        }
    }

    private void checkOrderUser(String token,OrderInfo orderInfo){
        UserInfo userInfo = getUserByToken(token);
        if(userInfo == null){
            throw new BusinessException(new CodeMsg(500103,"用户未认证"));
        }
        if(!userInfo.getPhone().equals(orderInfo.getUserId())){
            throw new BusinessException(SeckillCodeMsg.ILLEGAL_OPERATION);
        }
    }

    private OperateIntergralVo buildIntegralVo(OrderInfo orderInfo){
        OperateIntergralVo vo = new OperateIntergralVo();
        vo.setInfo("积分支付：" + orderInfo.getProductName());
        vo.setPk(orderInfo.getOrderNo());
        vo.setValue(orderInfo.getIntergral());
        vo.setUserId(orderInfo.getUserId());
        return vo;
    }

    private RefundLog buildRefundLog(OrderInfo orderInfo,String reason){
        RefundLog log = new RefundLog();
        if (orderInfo.getPayType() == OrderInfo.PAY_TYPE_INTERGRAL) {
            log.setRefundAmount(orderInfo.getIntergral().toString());
        } else {
            log.setRefundAmount(orderInfo.getSeckillPrice().toString());
        }
        log.setRefundReason(reason);
        log.setRefundTime(new Date());
        log.setRefundType(orderInfo.getPayType());
        return log;
    }

    private RefundVo buildRefundVo(OrderInfo orderInfo) {
        RefundVo vo = new RefundVo();
        vo.setOutTradeNo(orderInfo.getOrderNo());
        vo.setRefundAmount(orderInfo.getSeckillPrice().toString());
        String type = OrderInfo.PAY_TYPE_ONLINE == orderInfo.getPayType() ? "支付宝" : "积分";
        vo.setRefundReason(type + "退款");
        return vo;
    }

    private PayLog buildPayLog(String tradeNo, OrderInfo orderInfo, int payType) {
        PayLog log = new PayLog();
        log.setTradeNo(tradeNo);
        log.setOrderNo(orderInfo.getOrderNo());
        log.setPayType(payType);
        log.setStatus(PayLog.PAY_STATUS_SUCCESS);
        log.setNotifyTime(System.currentTimeMillis());
        if (payType == PayLog.PAY_TYPE_ONLINE) {
            log.setTotalAmount(orderInfo.getSeckillPrice().toString());
        } else {
            log.setTotalAmount(orderInfo.getIntergral() + "");
        }
        return log;
    }

    private PayVo buildPayVo(OrderInfo orderInfo) {
        PayVo vo = new PayVo();
        vo.setOutTradeNo(orderInfo.getOrderNo());
        vo.setSubject("叩丁狼-限时抢购");
        vo.setBody(orderInfo.getProductName());
        vo.setTotalAmount(orderInfo.getSeckillPrice().toString());
        vo.setReturnUrl(returnUrl);
        vo.setNotifyUrl(notifyUrl);
        return vo;
    }
    private OrderInfo buildOrderInfo(UserInfo userInfo, SeckillProductVo vo) {
        Date now = new Date();
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setCreateDate(now);
        orderInfo.setDeliveryAddrId(1L);
        orderInfo.setIntergral(vo.getIntergral());
        orderInfo.setOrderNo(IdGenerateUtil.get().nextId() + "");
        orderInfo.setPayType(OrderInfo.PAY_TYPE_ONLINE);
        orderInfo.setProductCount(1);
        orderInfo.setProductId(vo.getProductId());
        orderInfo.setProductImg(vo.getProductImg());
        orderInfo.setProductName(vo.getProductName());
        orderInfo.setProductPrice(vo.getProductPrice());
        orderInfo.setSeckillDate(now);
        orderInfo.setSeckillId(vo.getId());
        orderInfo.setSeckillPrice(vo.getSeckillPrice());
        orderInfo.setSeckillTime(vo.getTime());
        orderInfo.setStatus(OrderInfo.STATUS_ARREARAGE);
        orderInfo.setUserId(userInfo.getPhone());
        return orderInfo;
    }

    private UserInfo getUserByToken(String token) {
        return JSON.parseObject(redisTemplate.opsForValue().get(CommonRedisKey.USER_TOKEN.getRealKey(token)), UserInfo.class);
    }


}
