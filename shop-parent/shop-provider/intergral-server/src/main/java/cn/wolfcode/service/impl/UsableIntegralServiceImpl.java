package cn.wolfcode.service.impl;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.domain.AccountLog;
import cn.wolfcode.domain.IntegralRefundVo;
import cn.wolfcode.domain.OperateIntergralVo;
import cn.wolfcode.mapper.AccountLogMapper;
import cn.wolfcode.mapper.AccountTransactionMapper;
import cn.wolfcode.mapper.UsableIntegralMapper;
import cn.wolfcode.service.IUsableIntegralService;
import cn.wolfcode.util.IdGenerateUtil;
import cn.wolfcode.web.msg.IntergralCodeMsg;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import io.seata.rm.tcc.api.BusinessActionContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.IdGenerator;

import java.util.Date;

@Service
@Slf4j
public class UsableIntegralServiceImpl implements IUsableIntegralService {
    @Autowired
    private UsableIntegralMapper usableIntegralMapper;
    @Autowired
    private AccountTransactionMapper accountTransactionMapper;
    @Autowired
    private AccountLogMapper accountLogMapper;

    @Override
    public String tryIncrIntegral(OperateIntergralVo vo, BusinessActionContext context){
        log.info("[积分支付] 执行一阶段 TRY 方法，准备冻结金额：xid={}, branchId={}, params={}", context.getXid(), context.getBranchId(), JSON.toJSONString(vo));
        AccountLog accountLog = accountLogMapper.selectByTxId(context.getXid());
        if(accountLog != null){
            throw new BusinessException(IntergralCodeMsg.ILLEGAL_OPERATION);
        }
        int row = usableIntegralMapper.freezeIntergral(vo.getUserId(), vo.getValue());
        if(row == 0){
            throw new BusinessException(IntergralCodeMsg.INTERGRAL_NOT_ENOUGH);
        }
        accountLog = insertAccountLog(vo, context, AccountLog.ACCOUNT_LOG_STATUS_TRY);
        return accountLog.getTradeNo();
    }
    private AccountLog insertAccountLog(OperateIntergralVo vo, BusinessActionContext context, Integer status){
        AccountLog accountLog;
        accountLog = this.buildAccountLog(vo.getPk(), vo.getValue(), vo.getInfo(), AccountLog.TYPE_DECR);
        accountLog.setTxId(context.getXid());
        accountLog.setActionId(context.getBranchId()+"");
        accountLog.setStatus(status);
        if(status.equals(AccountLog.ACCOUNT_LOG_STATUS_CANCEL)){
            accountLog.setTimestamp(System.currentTimeMillis());
        }else{
            accountLog.setTimestamp(status.longValue());
        }
        accountLogMapper.insert(accountLog);
        return accountLog;
    }

    @Override
    public void commitIncrIntegral(BusinessActionContext context){
        JSONObject json = (JSONObject) context.getActionContext("integralVo");
        log.info("[积分支付] 执行二阶段 CONFIRM 方法，提交积分变动操作：xid={}, branchId={}, params={}", context.getXid(), context.getBranchId(), json);
        // 1. 先按照事务 id 查询日志记录对象
        AccountLog accountLog = accountLogMapper.selectByTxId(context.getXid());
        if(accountLog == null){
            log.warn("[积分支付] 操作流程异常，未查询到一阶段 TRY 方法执行记录...");
            throw new BusinessException(IntergralCodeMsg.ILLEGAL_OPERATION);
        }
        // 2. 判断状态是否为以回滚
        if(accountLog.getStatus().equals(AccountLog.ACCOUNT_LOG_STATUS_CANCEL)){
            log.warn("[积分支付] 操作流程异常，已执行过回滚操作...");
            throw new BusinessException(IntergralCodeMsg.ILLEGAL_OPERATION);
        }else if(accountLog.getStatus().equals(AccountLog.ACCOUNT_LOG_STATUS_CONFIRM)){
            log.warn("[积分支付] 重复执行 COMMIT 方法，执行幂等操作...");
            return;
        }

        usableIntegralMapper.commitChange(json.getLong("userId"),json.getLong("value"));
        accountLogMapper.changeStatus(accountLog.getTradeNo(),AccountLog.ACCOUNT_LOG_STATUS_CONFIRM);
        return;
    }

    @Override
    public void rollbackIncrIntegral(BusinessActionContext context){
        JSONObject json = (JSONObject) context.getActionContext("integralVo");
        log.info("[积分支付] 执行二阶段 ROLLBACK 方法，提交积分变动操作：xid={}, branchId={}, params={}", context.getXid(), context.getBranchId(), json);
        AccountLog accountLog = accountLogMapper.selectByTxId(context.getXid());
        if(accountLog == null){
            this.insertAccountLog(json.toJavaObject(OperateIntergralVo.class), context, AccountLog.ACCOUNT_LOG_STATUS_CANCEL);
            return;
        }
        if(accountLog.getStatus().equals(AccountLog.ACCOUNT_LOG_STATUS_CONFIRM)){
            log.warn("[积分支付] 当前事务已经 COMMIT，无法执行 CANCEL，流程异常...");
            throw new BusinessException(IntergralCodeMsg.ILLEGAL_OPERATION);
        }else if(accountLog.getStatus().equals(AccountLog.ACCOUNT_LOG_STATUS_CANCEL)){
            log.warn("[积分支付] 重复执行 CANCEL 方法，执行幂等操作...");
            return;
        }

    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String doPay(OperateIntergralVo vo){
        int row = usableIntegralMapper.decrIntegral(vo.getUserId(), vo.getValue());
        if(row <= 0){
          throw new BusinessException(IntergralCodeMsg.INTERGRAL_NOT_ENOUGH);
        }

        AccountLog log = null;
        try{
            log = this.buildAccountLog(vo.getPk(), vo.getValue(), vo.getInfo(),AccountLog.TYPE_DECR);
            log.setTxId(IdGenerateUtil.get().nextId()+"");
            log.setActionId(IdGenerateUtil.get().nextId()+"");
            accountLogMapper.insert(log);
        }catch(Exception e){
            throw new BusinessException(IntergralCodeMsg.INTERGRAL_PAY_REPEATE);
        }
        return log.getTxId();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean refund(IntegralRefundVo vo){
        AccountLog log = accountLogMapper.selectByPkAndType(vo.getOrderNo(), AccountLog.TYPE_DECR);
        if(log == null){
            throw new BusinessException(IntergralCodeMsg.OP_INTERGRAL_ERROR);
        }

        AccountLog incrLog = accountLogMapper.selectByPkAndType(vo.getOrderNo(), AccountLog.TYPE_INCR);
        if(incrLog != null){
            throw new BusinessException(IntergralCodeMsg.INTERGRAL_REFUND_REPEATE);
        }

        if(vo.getRefundAmount() > log.getAmount()){
            throw new BusinessException(IntergralCodeMsg.AMOUNT_ERROR);
        }
        usableIntegralMapper.addIntergral(vo.getUserId(), vo.getRefundAmount());
        incrLog = this.buildAccountLog(vo.getOrderNo(),vo.getRefundAmount(),vo.getRefundReason(), AccountLog.TYPE_INCR);
        incrLog.setTxId(IdGenerateUtil.get().nextId()+"");
        incrLog.setActionId(IdGenerateUtil.get().nextId()+"");
        accountLogMapper.insert(incrLog);
        return true;
    }

    private AccountLog buildAccountLog(String pkValue,Long amount, String info, Integer type){
        AccountLog log = new AccountLog();
        log.setAmount(amount);
        log.setInfo(info);
        log.setPkValue(pkValue);

        log.setGmtTime(new Date());
        log.setType(type);
        log.setTradeNo(IdGenerateUtil.get().nextId()+"");
        return log;
    }
}
