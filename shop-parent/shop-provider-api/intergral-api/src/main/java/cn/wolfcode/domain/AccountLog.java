package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;

@Setter
@Getter
public class AccountLog implements Serializable {
    public static final int TYPE_DECR = 0;
    public static final int TYPE_INCR = 1;

    public static final int ACCOUNT_LOG_STATUS_TRY = 0;
    public static final int ACCOUNT_LOG_STATUS_CONFIRM = 1;
    public static final int ACCOUNT_LOG_STATUS_CANCEL = 2;

    private String tradeNo;
    private String pkValue;
    private int type;
    private Long amount;
    private Date gmtTime;
    private String info;
    private String txId;
    private String actionId;
    private Integer status;
    private Long timestamp;

}
