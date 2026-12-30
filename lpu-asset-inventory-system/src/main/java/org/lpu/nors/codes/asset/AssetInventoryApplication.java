package org.lpu.nors.codes.asset;

import org.lpu.nors.codes.asset.config.DirectoryProperties;
import org.lpu.nors.codes.asset.config.GateAttendanceProperties;
import org.lpu.nors.codes.asset.config.JwtProperties;
import org.lpu.nors.codes.asset.config.SeedProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
@EnableConfigurationProperties({
        JwtProperties.class,
        SeedProperties.class,
        DirectoryProperties.class,
        GateAttendanceProperties.class
})
public class AssetInventoryApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(AssetInventoryApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(AssetInventoryApplication.class, args);
    }
}
