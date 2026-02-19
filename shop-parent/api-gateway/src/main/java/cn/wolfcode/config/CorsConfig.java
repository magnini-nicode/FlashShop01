package cn.wolfcode.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

//configuration必须和bean配合使用 来产出实例 而component只要单独使用 spring自己就会为它造好实li
//configuration标注的是工厂 bean标注的是成果 而component标注的是图纸 spring自己会造出实例
@Configuration
public class CorsConfig {
    @Bean
    public CorsWebFilter corsFilter() {
       UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
       CorsConfiguration config = new CorsConfiguration();
       config.setAllowCredentials(true);
       config.addAllowedOrigin("http://localhost:5173");
       config.addAllowedOrigin("http://127.0.0.1:5173");
       config.addAllowedHeader("*");
       config.setMaxAge(18000L);
       config.addAllowedMethod("*");
       source.registerCorsConfiguration("/**", config);
       return new CorsWebFilter(source);
    }
}
