package com.zoho.waf.core.parser;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.type.Domain;
import com.zoho.waf.util.DomainUtil;
import com.zoho.waf.util.StringUtil;
import java.util.List;

public class DomainParser implements Parser {
   private static final String DOT_CHAR = "\\.";
   private String domain;

   public DomainParser(String domain) {
      this.domain = domain;
   }

   @Override
   public Object parse() throws ParseException {
      if (!DomainUtil.isFQDN(this.domain)) {
         return null;
      } else {
         String name = this.domain;
         if (name.endsWith(".")) {
            name = name.substring(0, name.length() - 1);
         }

         List<String> parts = StringUtil.splitToList(".", name);
         int len = parts.size();
         String tld = null;
         String sld = null;
         String lld = null;
         if (len > 1) {
            tld = parts.get(len - 1);
            sld = parts.get(len - 2);
            if (len > 2) {
               lld = name.substring(0, name.length() - tld.length() - sld.length() - 2);
            }
         }

         return this.getNewDomainInstance(name, tld, sld, lld);
      }
   }

   protected Domain getNewDomainInstance(String domain, String tld, String sld, String lld) {
      return new Domain(domain, tld, sld, lld);
   }
}
