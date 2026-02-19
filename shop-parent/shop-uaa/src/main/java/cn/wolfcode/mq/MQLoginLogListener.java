package cn.wolfcode.mq;

import cn.wolfcode.domain.LoginLog;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(consumerGroup = "LoginLogGroup" ,topic = MQConstant.LOGIN_TOPIC)
public class MQLoginLogListener implements RocketMQListener<LoginLog> {
    @Autowired
    private UserMapper userMapper;
    @Override
    public void onMessage(LoginLog message) {
        userMapper.insertLoginLong(message);
    }
}
