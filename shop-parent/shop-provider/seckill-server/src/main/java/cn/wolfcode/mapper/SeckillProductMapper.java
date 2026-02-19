package cn.wolfcode.mapper;

import cn.wolfcode.domain.SeckillProduct;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SeckillProductMapper {
    List<SeckillProduct> queryCurrentlySeckillProduct(Integer time);
    int decrStock(Long seckillId);
    int incrStock(Long seckillId);
    int getStockCount(Long seckillId);
    SeckillProduct selectByIdAndTime(@Param("seckillId") Long seckillId, @Param("time") Integer time);
    SeckillProduct selectById(Long id);
}
