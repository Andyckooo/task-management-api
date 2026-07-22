package sk.taskmanagement.andrejtoth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// @ConfigurationPropertiesScan je nutný explicitne: @SpringBootApplication sám o sebe
// @ConfigurationProperties triedy (napr. JwtProperties) na bean nepovýši.
@SpringBootApplication
@ConfigurationPropertiesScan
public class TaskManagementApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(TaskManagementApiApplication.class, args);
	}

}
