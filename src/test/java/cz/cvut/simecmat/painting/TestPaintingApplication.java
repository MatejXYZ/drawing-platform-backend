package cz.cvut.simecmat.painting;

import org.springframework.boot.SpringApplication;

public class TestPaintingApplication {

	public static void main(String[] args) {
		SpringApplication.from(PaintingApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
