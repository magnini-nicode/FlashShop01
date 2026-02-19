package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;

@Setter
@Getter
public class AccountTransaction implements Serializable {
    public static final int STATE_TRY = 1;
    public static final int STATE_COMMIT = 2;
    public static final int STATE_CANCEL = 3;
    private String txId;
    private String actionId;
    private Long userId;
    private Date gmtCreated;
    private Date gmtModified;
    private Long amount;
    private String type;
    private int state = STATE_TRY;
}
