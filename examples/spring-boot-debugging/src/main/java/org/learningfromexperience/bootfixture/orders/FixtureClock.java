package org.learningfromexperience.bootfixture.orders;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Test fixture (OPEN-85): a {@code @Configuration} class with a {@code @Bean} method, so Spring always makes a runtime
 * subclass of it ({@code FixtureClock$$SpringCGLIB$$0}). Since Spring 6.2.4 a configuration class without
 * {@code @Bean} methods (such as {@code OrdersApplication}) gets none. The debugger test puts an agent breakpoint in
 * {@link #orderClock()}: Eclipse must keep it out of the generated subclass, and the stop must come here.
 *
 * <p>The method is not named {@code fixtureClock}: that is already the bean name of this class itself, and Spring
 * refuses two beans with one name (the application then fails to start).
 */
@Configuration
public class FixtureClock {

    @Bean
    public Clock orderClock() {
        return Clock.systemUTC();
    }
}
