package com.poolfund.circle;

import org.springframework.boot.SpringApplication;

public class TestCircleApplication {

	public static void main(String[] args) {
		SpringApplication.from(CircleApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
