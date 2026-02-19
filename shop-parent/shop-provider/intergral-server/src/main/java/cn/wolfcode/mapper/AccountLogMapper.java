package cn.wolfcode.mapper;

import cn.wolfcode.domain.AccountLog;
import org.apache.ibatis.annotations.Param;

public interface AccountLogMapper {
    void insert(AccountLog accountLog);
    AccountLog selectByPkAndType(@Param("pkValue") String pkValue, @Param("type") int type);

    AccountLog selectByPkAndStatus(@Param("pk") String pk, @Param("status") int status);

    AccountLog selectByTxId(String txId);

    void changeStatus(String tradeNo, int status);
}
