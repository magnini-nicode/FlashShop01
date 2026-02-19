package cn.wolfcode.mq.listener;

import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.service.IOrderInfoService;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.annotation.RocketMQTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@RocketMQTransactionListener(txProducerGroup = "integral_refund_tx_group")
@Component
@Slf4j
public class IntegralRefundTransactionMessageListener implements RocketMQLocalTransactionListener {
    @Autowired
    private IOrderInfoService orderInfoService;

    @Override
    public RocketMQLocalTransactionState executeLocalTransaction(Message message, Object arg){
        try{
            log.info("[积分退款事务消息] 准备执行本地事务，修改订单状态：{}", arg);
            OrderInfo orderInfo = orderInfoService.findByOrderNo((String)arg);
            orderInfoService.changeRefundStatus(orderInfo, "积分支付事务消息退款");
            return RocketMQLocalTransactionState.COMMIT;
        }catch (Exception e){
            log.info("[积分退款事务消息] 执行本地事务失败，回滚事务......");
            return RocketMQLocalTransactionState.UNKNOWN;
        }
    }

    @Override
    public RocketMQLocalTransactionState checkLocalTransaction(Message message){
        log.info("[积分退款事务消息] 检查本地事务状态：{}", JSON.toJSONString(message));
        String orderNo = (String) message.getHeaders().get("orderNo");
        OrderInfo orderInfo = orderInfoService.findByOrderNo(orderNo);
        if(OrderInfo.STATUS_REFUND.equals(orderInfo.getStatus())){
            log.info("[积分退款事务消息] 已经退款成功，准备提交事务 orderNo={}, status={}", orderInfo.getOrderNo(), orderInfo.getStatus());
            return RocketMQLocalTransactionState.COMMIT;
        }
        log.info("[积分退款事务消息] 检查本地事务执行失败：{}", JSON.toJSONString(orderInfo));
        return RocketMQLocalTransactionState.ROLLBACK;
    }
}
