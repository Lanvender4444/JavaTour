package com.example.travelagent.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;



@Target(ElementType.METHOD) // 方法元注解
@Retention(RetentionPolicy.RUNTIME)
public @interface LogExecution {
}

