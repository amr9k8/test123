package com.zoho.waf.agent.core.parser;

import com.zoho.waf.agent.core.type.Domain;
import com.zoho.waf.core.parser.error.ParseException;

public class DomainParser extends com.zoho.waf.core.parser.DomainParser {
   public DomainParser(String domain) {
      super(domain);
   }

   @Override
   public Object parse() throws ParseException {
      return super.parse();
   }

   protected Domain getNewDomainInstance(String domain, String tld, String sld, String lld) {
      return new Domain(domain, tld, sld, lld);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected com.zoho.waf.core.type.Domain getNewDomainInstance(String var1, String var2, String var3, String var4) {
      return this.getNewDomainInstance(var1, var2, var3, var4);
   }
}
