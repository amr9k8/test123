package com.zoho.waf.core.rule;

import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.Validator;

public interface RuleManager {
   TypeDefinition.TYPE getType();

   Class<? extends Rule> getRule();

   Class<? extends Validator> getValidator();

   Class<? extends Parser> getParser();
}
