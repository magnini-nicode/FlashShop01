package cn.wolfcode.mapper;

import cn.wolfcode.domain.PayLog;

import java.sql.SQLException;

public interface PayLogMapper {
    int insert(PayLog payLog) throws SQLException;
}
