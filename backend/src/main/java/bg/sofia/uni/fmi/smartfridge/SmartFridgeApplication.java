package bg.sofia.uni.fmi.smartfridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class SmartFridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartFridgeApplication.class, args);
    }
}
