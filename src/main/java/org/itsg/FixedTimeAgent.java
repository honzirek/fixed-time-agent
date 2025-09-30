package org.itsg;

import java.lang.instrument.Instrumentation;
import java.util.Collections;
import net.bytebuddy.agent.builder.AgentBuilder.Default;
import net.bytebuddy.agent.builder.AgentBuilder.InjectionStrategy.UsingUnsafe.OfFactory;
import net.bytebuddy.agent.builder.AgentBuilder.InstallationListener;
import net.bytebuddy.agent.builder.AgentBuilder.InstallationListener.StreamWriting;
import net.bytebuddy.agent.builder.AgentBuilder.Listener;
import net.bytebuddy.agent.builder.AgentBuilder.RedefinitionStrategy;
import net.bytebuddy.agent.builder.AgentBuilder.TypeStrategy;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.dynamic.loading.ClassInjector;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.matcher.ElementMatchers;

public class FixedTimeAgent {

    public static void premain(String agentArgs, Instrumentation inst) throws ClassNotFoundException {

        var isEnabled = isEnabled();

        System.out.println("FixedTimeAgent premain: isEnabled=" + isEnabled);

        if (!isEnabled) {
            return;
        }

        ClassInjector.UsingUnsafe.Factory factory = ClassInjector.UsingUnsafe.Factory.resolve(inst);
        factory.make(null, null).injectRaw(
            Collections.singletonMap(
                ZonedNowNoArgInterceptor.class.getName(),
                ClassFileLocator.ForClassLoader.read(ZonedNowNoArgInterceptor.class)
            )
        );

        new Default()
            .disableClassFormatChanges()
            .with(RedefinitionStrategy.RETRANSFORMATION)
            .with(new OfFactory(factory))
            .with(StreamWriting.toSystemError())
            .with(Listener.StreamWriting.toSystemError().withTransformationsOnly())
            .with(InstallationListener.StreamWriting.toSystemError())
            .ignore(ElementMatchers.none())
            .assureReadEdgeFromAndTo(inst, Class.forName("java.time.ZonedDateTime"))
            .with(TypeStrategy.Default.REDEFINE)
            .type(ElementMatchers.named("java.time.ZonedDateTime"))
            .transform((builder, type, cl, module, pd) -> builder
                .method(ElementMatchers.named("now")
                                       .and(ElementMatchers.isStatic())
                                       .and(ElementMatchers.takesArguments(0).or(ElementMatchers.takesArguments(1))))
                .intercept(MethodDelegation.to(ZonedNowNoArgInterceptor.class)))
            .installOn(inst);
    }

    static boolean isEnabled() {

        String profiles = System.getProperty("spring.profiles.active", System.getenv("SPRING_PROFILES_ACTIVE"));
        String flag = System.getProperty("fixed.time.enabled", System.getenv("FIXED_TIME_ENABLED"));
        return (profiles != null && profiles.contains("fixed-time")) || "true".equalsIgnoreCase(flag);
    }

}