package com.zoho.waf.agent.core.parser;

import com.zoho.waf.agent.core.type.IP;

public class IPParser extends com.zoho.waf.core.parser.IPParser {
   public IPParser(String ip) {
      super(ip);
   }

   @Override
   public Object parse() throws Exception {
      return new IP(this.ip);
   }
}
