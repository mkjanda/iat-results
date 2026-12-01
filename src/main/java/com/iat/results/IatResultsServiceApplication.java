package com.iat.results;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@ComponentScan(basePackages = "com.iat.results")
@SpringBootApplication
public class IatResultsServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(IatResultsServiceApplication.class, args);
	}

	

}
