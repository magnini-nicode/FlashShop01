package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class RefundVo {
    private String outTradeNo;//交易订单号
    private String refundAmount;//退款金额
    private String refundReason;//退款原因
}
