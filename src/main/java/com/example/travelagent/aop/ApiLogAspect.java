package com.example.travelagent.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ApiLogAspect {

    private static final Logger log = LoggerFactory.getLogger(ApiLogAspect.class);

    // 环绕通知
    @Around("@annotation(com.example.travelagent.aop.LogExecution)") // 指向LogExecuion.java
    
    public Object logExecutionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        String method = joinPoint.getSignature().toShortString();
        try {
            Object result = joinPoint.proceed(); // 监控器放行
            long cost = System.currentTimeMillis() - start;
            log.info("{} succeeded in {} ms", method, cost);
            return result;
            // 返回时间
        } catch (Throwable ex) {
            long cost = System.currentTimeMillis() - start;
            log.warn("{} failed in {} ms: {}", method, cost, ex.getMessage());
            throw ex;
        }
    }
}

