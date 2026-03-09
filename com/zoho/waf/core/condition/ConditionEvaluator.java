package com.zoho.waf.core.condition;

import com.zoho.waf.core.rule.Condition;

@FunctionalInterface
public interface ConditionEvaluator {
   <T extends Throwable> boolean evaluate(Condition var1) throws T;
}
