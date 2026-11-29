package com.empik.pim;

import org.springframework.boot.SpringApplication;

public class TestPimApplication {

	public static void main(String[] args) {
		SpringApplication.from(PimApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
