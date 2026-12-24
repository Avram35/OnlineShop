package fin.onlineshop;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Base64;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	MariaDBContainer mariaDbContainer() {
		return new MariaDBContainer(DockerImageName.parse("mariadb:12.3"));
	}

	@Bean
	DynamicPropertyRegistrar dbCredentials(MariaDBContainer db) {
		return registry -> {
			registry.add("DB_APP_USER", db::getUsername);
			registry.add("DB_APP_PASSWORD", db::getPassword);
			registry.add("DB_MIGRATION_USER", db::getUsername);
			registry.add("DB_MIGRATION_PASSWORD", db::getPassword);
			registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/seed");
			registry.add("shop.upload-dir", () -> "target/test-uploads");
			registry.add("shop.rate-limit.enabled", () -> "false");
			registry.add("shop.password-reset-log-link", () -> "true");
			registry.add("shop.two-factor.key", () -> Base64.getEncoder().encodeToString(new byte[32]));
		};
	}

}
