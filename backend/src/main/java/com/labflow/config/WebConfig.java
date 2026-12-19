package com.labflow.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Value("${app.data-dir:}") String dataDir;
    @Value("${app.allowed-origins}") String origins;
    @Override public void addResourceHandlers(ResourceHandlerRegistry r) {
        String uploadsUri = AppPaths.uploadsDir(dataDir).toUri().toString();
        if (!uploadsUri.endsWith("/")) uploadsUri += "/";
        r.addResourceHandler("/uploads/**").addResourceLocations(uploadsUri);
    }
    @Override public void addCorsMappings(CorsRegistry r) { r.addMapping("/api/**").allowedOrigins(origins.split(",")).allowedMethods("GET","POST","PUT").allowedHeaders("Content-Type","Authorization"); }
}
