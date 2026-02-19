package cn.wolfcode;


//文件名 (Data ID) = ${spring.application.name} + -${spring.profiles.active} + .${file-extension}
/*只有 src 没有 pom.xml：这只是一个普通的源代码目录，Maven 根本不理它。

只有 pom.xml 没有 src：这通常是一个父工程（Parent）。正如我们之前聊过的，它的打包方式通常是 pom，它不产出 JAR，只负责管理。

既有 src 又有 pom.xml：这是一个标准的构建单元。Maven 会根据 pom.xml 里的指令，把 src 里的内容打包。*/
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
/*相当于
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan*/
@EnableDiscoveryClient
/*最经典的大坑： 你只是在 pom.xml 里引了一个数据库驱动，但还没来得及在 yml 里写数据库地址。 当你启动项目时，@EnableAutoConfiguration 看到有驱动，就兴冲冲地去连数据库，结果因为没地址报错：Failed to configure a DataSource。
这就是为什么有时候我们要写： @SpringBootApplication(exclude = {DataSourceAutoConfiguration.class}) 意思就是：“我知道我引了包，但我现在还没打算用，你先把那个自动装配给我关了！”*/

public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
