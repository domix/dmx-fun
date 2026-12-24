/**
 * Spring Boot autoconfiguration for the dmx-fun library.
 *
 * <p>Provides autoconfiguration for Spring transaction helpers ({@link dmx.fun.spring.TxResult},
 * {@link dmx.fun.spring.TxTry}, {@link dmx.fun.spring.TxValidated}), the transactional AOP
 * aspect, Jackson serialization support (Jackson 2 via {@code fun-jackson2} and Jackson 3 via
 * {@code fun-jackson3}), and Spring MVC return-value handlers for
 * {@code Option}, {@code Result}, {@code Validated}, {@code Try}, and {@code Either}.
 */
module dmx.fun.spring.boot {
    requires dmx.fun;
    requires dmx.fun.spring;
    requires spring.core;
    requires spring.beans;
    requires spring.context;
    requires spring.tx;
    requires static spring.boot.autoconfigure;
    requires static org.aspectj.weaver;
    requires static spring.webmvc;
    requires static spring.web;
    requires static jakarta.servlet;
    requires static dmx.fun.jackson2;
    requires static com.fasterxml.jackson.databind;
    requires static dmx.fun.jackson3;
    requires static tools.jackson.databind;
    requires static dmx.fun.tracing;
    requires static micrometer.tracing;
    requires static dmx.fun.observation;
    requires static micrometer.core;
    requires org.jspecify;
    requires static micrometer.observation;
    requires static dmx.fun.spring.webflux;
    requires static spring.webflux;
    requires static reactor.core;

    exports dmx.fun.spring.boot;
    exports dmx.fun.spring.boot.web;
    exports dmx.fun.spring.boot.jackson2;
    exports dmx.fun.spring.boot.jackson3;
    exports dmx.fun.spring.boot.tracing;
    exports dmx.fun.spring.boot.observation;

    // Spring reaches the non-public @Configuration classes and @Bean methods by reflection, from
    // spring.core. Every auto-configuration package is open, so adding one there cannot break it.
    opens dmx.fun.spring.boot to spring.core;
    opens dmx.fun.spring.boot.web to spring.core;
    opens dmx.fun.spring.boot.jackson2 to spring.core;
    opens dmx.fun.spring.boot.jackson3 to spring.core;
    opens dmx.fun.spring.boot.tracing to spring.core;
    opens dmx.fun.spring.boot.observation to spring.core;
}
