package com.iat.results.bff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.web.service.registry.HttpServiceGroup;
import org.springframework.web.service.registry.ImportHttpServices;

import com.iat.results.bff.client.ResultsServiceClient;

@SpringBootApplication
@ImportHttpServices(group = "results", types = ResultsServiceClient.class, clientType = HttpServiceGroup.ClientType.REST_CLIENT)
public class IatResultsBffApplication {

	public static void main(String[] args) {
		SpringApplication.run(IatResultsBffApplication.class, args);
	}

	@Bean
	public TomcatServletWebServerFactory tomcatFactory() {
		var factory = new TomcatServletWebServerFactory();
		factory.addConnectorCustomizers(connector -> {
			connector.setMaxPostSize(1_048_576);
			connector.setMaxSavePostSize(1_048_576);
		});
		return factory;
	}

}
