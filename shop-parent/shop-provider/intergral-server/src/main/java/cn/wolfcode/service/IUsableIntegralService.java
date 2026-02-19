package cn.wolfcode.service;

import cn.wolfcode.domain.IntegralRefundVo;
import cn.wolfcode.domain.OperateIntergralVo;
import io.seata.rm.tcc.api.BusinessActionContext;
import io.seata.rm.tcc.api.BusinessActionContextParameter;
import io.seata.rm.tcc.api.LocalTCC;
import io.seata.rm.tcc.api.TwoPhaseBusinessAction;

@LocalTCC
public interface IUsableIntegralService {
    String doPay(OperateIntergralVo vo);
    boolean refund(IntegralRefundVo vo);

    @TwoPhaseBusinessAction(name = "tryIncrIntegral", commitMethod = "commitIncrIntegral", rollbackMethod = "rollbackIncrIntegral")
    String tryIncrIntegral(@BusinessActionContextParameter(paramName="integralVo") OperateIntergralVo vo, BusinessActionContext context);
    void commitIncrIntegral(BusinessActionContext context);
    void rollbackIncrIntegral(BusinessActionContext context);
}
