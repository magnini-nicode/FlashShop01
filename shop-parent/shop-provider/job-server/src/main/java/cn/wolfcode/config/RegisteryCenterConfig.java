package cn.wolfcode.config;

import com.dangdang.ddframe.job.reg.base.CoordinatorRegistryCenter;
import com.dangdang.ddframe.job.reg.zookeeper.ZookeeperConfiguration;
import com.dangdang.ddframe.job.reg.zookeeper.ZookeeperRegistryCenter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RegisteryCenterConfig {
    @Bean(initMethod = "init")
    public CoordinatorRegistryCenter createRegisteryCenter(@Value("${elasticJob.zookeeper-url}") String zookeeperUrl, @Value("${elasticjob.group-name}") String groupName){
        ZookeeperConfiguration zookeeperConfiguration = new ZookeeperConfiguration(zookeeperUrl,groupName);
        zookeeperConfiguration.setSessionTimeoutMilliseconds(100);
        return new ZookeeperRegistryCenter(zookeeperConfiguration);
    }

}
