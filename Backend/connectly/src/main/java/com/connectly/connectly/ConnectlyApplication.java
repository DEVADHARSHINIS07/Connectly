package com.connectly.connectly;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ConnectlyApplication {

	public static void main(String[] args) {
		SpringApplication.run(ConnectlyApplication.class, args);
	}

}
