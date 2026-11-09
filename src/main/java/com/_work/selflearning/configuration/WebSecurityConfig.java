package com._work.selflearning.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity 
public class WebSecurityConfig {
    @Bean
	public SecurityFilterChain exampleFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/**")
            .authorizeHttpRequests((authorize) -> authorize
                // .requestMatchers("").permitAll()
			    // .anyRequest().authenticated()   // 所有需求都要登录，跳过登录为.permitAll()
                .anyRequest().permitAll()
		    )
            .formLogin(Customizer.withDefaults()
                // (formLogin) -> formLogin
                // .loginPage("/login")
                // .loginProcessingUrl("/login")
                // .permitAll()
            );
        return http.build();
    }
}
