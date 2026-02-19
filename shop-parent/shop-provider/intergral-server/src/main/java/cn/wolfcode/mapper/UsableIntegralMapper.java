package cn.wolfcode.mapper;

import org.apache.ibatis.annotations.Param;

public interface UsableIntegralMapper {
    int freezeIntergral(@Param("userId") Long userId, @Param("amount") Long amount);

    int commitChange(@Param("userId") Long userId, @Param("amount") Long amount);

    void unFreezeIntergral(@Param("userId") Long userid, @Param("amount") Long amount);

    void addIntergral(@Param("userId") Long userId, @Param("amount") Long amount);

    int decrIntegral(@Param("userId") Long userId, @Param("amount") Long amount);

}
