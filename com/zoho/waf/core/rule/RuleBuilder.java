package com.zoho.waf.core.rule;

public interface RuleBuilder<R extends Rule, B extends RuleBuilder<R, B>> {
   R build();
}
