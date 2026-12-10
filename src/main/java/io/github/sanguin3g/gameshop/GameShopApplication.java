package io.github.sanguin3g.gameshop;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class GameShopApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameShopApplication.class, args);
    }

    /** "Now" comes from this bean, so tests can pin the time instead of depending on the real clock. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
