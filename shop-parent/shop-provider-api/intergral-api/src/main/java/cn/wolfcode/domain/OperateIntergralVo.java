package cn.wolfcode.domain;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Setter
@Getter
public class OperateIntergralVo implements Serializable {
    private String pk;
    private Long value;
    private String info;
    private Long userId;

}
