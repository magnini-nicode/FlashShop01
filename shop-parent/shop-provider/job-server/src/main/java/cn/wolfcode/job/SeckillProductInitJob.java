package cn.wolfcode.job;

import cn.wolfcode.redis.JobRedisKey;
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

import java.util.Calendar;
import java.util.Set;

@Component
@Setter
@Getter
@RefreshScope
@Slf4j
public class SeckillProductInitJob implements SimpleJob {
    @Value("${job.userCache.cron}")
    private String cron;
    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public void execute(ShardingContext shardingContext){
        doWork();
    }

    private void doWork(){
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DATE, -7);
        Long max = calendar.getTime().getTime();
        String userZSetKey = JobRedisKey.USER_ZSET.join("");
        String userHashKey = JobRedisKey.USER_HASH.join("");
        Set<String> ids = redisTemplate.opsForZSet().rangeByScore(userZSetKey,0, max);

        if(ids.size()>0){
            redisTemplate.opsForHash().delete(userHashKey, ids.toArray());
            redisTemplate.opsForZSet().removeRangeByScore(userZSetKey,0,max);
        }
    }
}
