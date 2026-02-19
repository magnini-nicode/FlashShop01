package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;


@Setter
@Getter
public class PayLog {
    public static final int PAY_TYPE_ONLINE = 0;
    public static final int PAY_TYPE_INTERGRAL = 1;

    public static final int PAY_STATUS_PAYING = 0;
    public static final int PAY_STATUS_SUCCESS = 1;
    public static final int PAY_STATUS_FAILED = 2;

    private String tradeNo;
    private String orderNo;
    private Long notifyTime;
    private String totalAmount;
    private int payType;
    private int status;
}
