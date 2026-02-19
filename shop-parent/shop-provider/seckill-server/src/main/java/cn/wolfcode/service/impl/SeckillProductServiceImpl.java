package cn.wolfcode.service.impl;

import cn.wolfcode.common.domain.UserInfo;
import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.domain.Product;
import cn.wolfcode.domain.SeckillProduct;
import cn.wolfcode.domain.SeckillProductVo;
import cn.wolfcode.feign.ProductFeignApi;
import cn.wolfcode.mapper.SeckillProductMapper;
import cn.wolfcode.mq.OrderTimeoutMessage;
import cn.wolfcode.redis.SeckillRedisKey;
import cn.wolfcode.service.ISeckillProductService;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@CacheConfig(cacheNames = "SeckillProduct")
public class SeckillProductServiceImpl implements ISeckillProductService {
    @Autowired
    private SeckillProductMapper seckillProductMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private ProductFeignApi productFeignApi;
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Override
    public List<SeckillProductVo> selectTodayListByTime(Integer time){
        List<SeckillProduct> todayList = seckillProductMapper.queryCurrentlySeckillProduct(time);
        if(todayList.size()==0){
            return Collections.emptyList();
        }

        List<Long> productIdList = todayList.stream()
                .map(SeckillProduct::getProductId)
                .distinct()
                .collect(Collectors.toList());
        Result<List<Product>> result = productFeignApi.selectByIdList(productIdList);

        if(result.hasError()||result.getData()==null){
            throw new BusinessException(new CodeMsg(result.getCode(), result.getMsg()));
        }

        List<Product> products = result.getData();

        List<SeckillProductVo> productVoList = todayList.stream()
                .map(sp->{
                    SeckillProductVo vo = new SeckillProductVo();
                    BeanUtils.copyProperties(sp,vo);
                    List<Product> list = products.stream().filter(p->sp.getProductId().equals(p.getId())).collect(Collectors.toList());
                    if(list.size()>0){
                        Product product = list.get(0);
                        BeanUtils.copyProperties(product, vo);
                    }
                    vo.setId(sp.getId());

                    return vo;
                }).collect(Collectors.toList());
        return productVoList;
    }

    @Override
    public List<SeckillProductVo> selectTodayListByTimeFromRedis(Integer time){
        String key = SeckillRedisKey.SECKILL_PRODUCT_LIST.join(time+"");
        List<String> stringList = redisTemplate.opsForList().range(key, 0, -1);

        if(stringList.size()==0||stringList == null){
            log.warn("[秒杀商品] 查询秒杀商品列表异常, Redis 中没有数据, 从 DB 中查询...");
            return this.selectTodayListByTime(time);
        }

        return stringList.stream().map(json -> JSON.parseObject(json,SeckillProductVo.class)).collect(Collectors.toList());
    }

    @Override
    @Cacheable(key = "'selectByIdAndTime:' + #time + ':' + #seckillId")
    public SeckillProductVo selectByIdAndTime(Long seckillId, Integer time){
       SeckillProduct seckillProduct = seckillProductMapper.selectByIdAndTime(seckillId, time);

       Result<List<Product>> result  = productFeignApi.selectByIdList(Collections.singletonList(seckillProduct.getProductId()));

       if(result.hasError() || result.getData()==null || result.getData().size()==0){
           throw new BusinessException(new CodeMsg(result.getCode(), result.getMsg()));
       }

       Product product =  result.getData().get(0);

       SeckillProductVo vo = new  SeckillProductVo();

       BeanUtils.copyProperties(product,vo);
        // 再将秒杀商品的属性 copy 到 vo 对象中, 并覆盖 id 属性
       BeanUtils.copyProperties(seckillProduct,vo);
       return vo;
    }

    @CacheEvict(key = "'selectByIdAndTime:' + #time + ':' + #id")
    @Override
    public int decrStockCount(Long id, Integer time){
        return seckillProductMapper.decrStock(id);
    }

   @Override
   public SeckillProduct findById(Long id){
        return seckillProductMapper.selectById(id);
   }

    @Override
    public void incryStockCount(Long seckillId){
        seckillProductMapper.incrStock(seckillId);
    }
}
