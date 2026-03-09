package com.zoho.waf.core.parser;

public abstract class IPParser implements Parser {
   protected String ip;

   public IPParser(String ip) {
      this.ip = ip;
   }
}
