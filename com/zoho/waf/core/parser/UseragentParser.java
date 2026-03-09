package com.zoho.waf.core.parser;

import com.zoho.waf.core.type.def.UseragentDefinition;

public abstract class UseragentParser implements Parser {
   protected String useragentStr;

   public UseragentParser(String useragentStr) {
      this.useragentStr = useragentStr;
   }

   public abstract UseragentDefinition getUseragent();
}
