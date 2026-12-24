package dmx.fun.quarkus;

import jakarta.interceptor.InterceptorBinding;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Internal meta interceptor binding shared by {@link TransactionalResult},
 * {@link TransactionalTry} and {@link TransactionalValidated}.
 *
 * <p>Per CDI §2.7.1.1, an interceptor binding type may transitively declare another
 * interceptor binding type. The three annotations carry this one, so {@link TransactionalDmxInterceptor} — which is bound to
 * {@code @DmxTransactionalBinding} — activates for methods annotated with any of them.
 */
@InterceptorBinding
@Inherited
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@interface DmxTransactionalBinding {}
