package org.itsg;

import static net.bytebuddy.matcher.ElementMatchers.isStatic;
import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import java.lang.instrument.Instrumentation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;

public class FixedTimeAgent {

    public static void premain(String agentArgs, Instrumentation inst) {

        System.out.println("FixedTimeAgent premain");

        if (!isEnabled()) {
            return;
        }

        final Instant fixedInstant = resolveFixedInstant()
            .orElse(Instant.parse("2025-08-08T00:00:00Z"));

        new AgentBuilder.Default()
            .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
            .ignore(nameStartsWith("net.bytebuddy."))
            .type(named("java.time.ZonedDateTime"))
            .transform((builder, type, classLoader, module, protectionDomain) ->
                           builder
                               // Intercept ZonedDateTime.now(ZoneId)
                               .method(isStatic()
                                           .and(named("now"))
                                           .and(takesArguments(1))
                                           .and(takesArgument(0, named("java.time.ZoneId"))))
                               .intercept(Advice.to(ZonedNowZoneAdvice.class))
                               // Intercept ZonedDateTime.now(Clock)
                               .method(isStatic()
                                           .and(named("now"))
                                           .and(takesArguments(1))
                                           .and(takesArgument(0, named("java.time.Clock"))))
                               .intercept(Advice.to(ZonedNowClockAdvice.class))
            )
            .installOn(inst);

        // Store fixed instant globally for advices
        FixedHolder.FIXED = fixedInstant;
    }

    static boolean isEnabled() {

        String profiles = System.getProperty("spring.profiles.active", System.getenv("SPRING_PROFILES_ACTIVE"));
        String flag = System.getProperty("fixed.time.enabled", System.getenv("FIXED_TIME_ENABLED"));
        return (profiles != null && profiles.contains("fixed-time")) || "true".equalsIgnoreCase(flag);
    }

    static Optional<Instant> resolveFixedInstant() {

        String s = System.getProperty("fixed.time", System.getenv("FIXED_TIME"));
        if (s == null || s.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(Instant.parse(s));
    }

    public static final class FixedHolder {

        public static volatile Instant FIXED = null;
    }

    public static class ZonedNowZoneAdvice {

        @Advice.OnMethodExit
        static void exit(
            @Advice.Argument(0) ZoneId zone,
            @Advice.Return(readOnly = false) ZonedDateTime ret
        ) {

            System.out.println("ZonedNowZoneAdvice.exit: zone=" + zone);
            ret = ZonedDateTime.ofInstant(FixedHolder.FIXED, zone);
        }
    }

    public static class ZonedNowClockAdvice {

        @Advice.OnMethodExit
        static void exit(
            @Advice.Argument(0) Clock clock,
            @Advice.Return(readOnly = false) ZonedDateTime ret
        ) {

            System.out.println("ZonedNowClockAdvice.exit: clock=" + clock);
            ret = ZonedDateTime.ofInstant(FixedHolder.FIXED, clock.getZone());
        }
    }
}