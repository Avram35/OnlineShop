package fin.onlineshop;

import org.springframework.boot.SpringApplication;

public class TestBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(OnlineShopApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
