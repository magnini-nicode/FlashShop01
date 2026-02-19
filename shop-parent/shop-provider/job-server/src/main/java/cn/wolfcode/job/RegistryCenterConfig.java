package cn.wolfcode.job;

import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.feign.SeckillProductFeignApi;
import cn.wolfcode.redis.SeckillRedisKey;
import com.alibaba.fastjson.JSON;
import com.dangdang.ddframe.job.api.ShardingContext;
import com.dangdang.ddframe.job.api.simple.SimpleJob;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Setter
@Getter
@RefreshScope
@Slf4j
public class RegistryCenterConfig implements SimpleJob {
    @Value("${job.seckillProduct.cron}")
    private String cron;
    @Value("${job.seckillProduct.shardingCount}")
    private Integer shardingCount;
    @Value("${job.seckillProduct.shardingParameters}")
    private String shardingParameters;
    @Value("${job.seckillProduct.dataFlow}")
    private boolean dataFlow;

    @Autowired
    private SeckillProductFeignApi seckillProductFeignApi;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public void execute(ShardingContext shardingContext){
        String time = shardingContext.getShardingParameter();

        String key = SeckillRedisKey.SECKILL_PRODUCT_LIST.join(time);

        stringRedisTemplate.delete(key);

        Result<List<SeckillProductVo>> result = seckillProductFeignApi.selectTodayListByTime(Integer.valueOf(time));

        if(result.hasError()||result.getData()==null){
            log.warn("[秒杀商品数据预热] 查询秒杀商品数据失败, 远程服务异常. res={}", JSON.toJSONString(result));
             return;
        }

        List<SeckillProductVo> productVoList = result.getData();
        log.info("[秒杀商品数据预热] 准备开始预热秒杀商品数据, 当前场次:{}, 本次缓存的数据:{}", time, productVoList.size());

        for(SeckillProductVo vo : productVoList){
            String json = JSON.toJSONString(vo);
            stringRedisTemplate.opsForList().rightPush(key, json);
            String stockCountKey = SeckillRedisKey.SECKILL_STOCK_COUNT_HASH.join(time + "");
            stringRedisTemplate.opsForHash().put(stockCountKey, vo.getId() + "", vo.getStockCount() + "");
        }
        log.info("[秒杀商品数据预热] 数据预热完成...");
    }}
