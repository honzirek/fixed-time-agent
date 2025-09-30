package org.itsg;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import net.bytebuddy.implementation.bind.annotation.RuntimeType;

public class ZonedNowNoArgInterceptor {

    public static volatile Instant fixed = Instant.parse("2025-08-08T00:00:00Z");


    @RuntimeType
    public static ZonedDateTime intercept() {

        System.out.println("ZonedNowNoArgInterceptor.intercept");
        return ZonedDateTime.ofInstant(fixed, ZoneId.systemDefault());
    }
}
