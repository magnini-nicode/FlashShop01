package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;

@Getter
@Setter
public class UsableIntegral implements Serializable {
    private Long userId;
    private Date gmtCreated;
    private Date gmtModified;
    private Long amount;
    private Long freezedAmount;
    public Long getUsableAmount(){
        return amount-freezedAmount;
    }
}
