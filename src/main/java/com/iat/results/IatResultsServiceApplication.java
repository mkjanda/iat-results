package com.iat.results;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;

@ComponentScan(basePackages = "com.iat.results")
@SpringBootApplication
public class IatResultsServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(IatResultsServiceApplication.class, args);
	}

	@Bean
	public TomcatServletWebServerFactory tomcatFactory() {
		var factory = new TomcatServletWebServerFactory();
		factory.addConnectorCustomizers(connector -> {
			connector.setMaxPostSize(1_048_576);          // 1 MB
			connector.setMaxSavePostSize(1_048_576);
		});
		return factory;
	}	
	

}
