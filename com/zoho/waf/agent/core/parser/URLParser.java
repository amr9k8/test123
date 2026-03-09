package com.zoho.waf.agent.core.parser;

import com.zoho.waf.agent.core.type.Domain;
import com.zoho.waf.agent.core.type.URL;
import com.zoho.waf.core.parser.UrlParser;
import com.zoho.waf.core.type.Url;
import java.util.Map;

public class URLParser extends UrlParser {
   public URLParser(String url) {
      super(url);
   }

   protected URL getNewUrlInstance(String url, String scheme, String domain, int port, String path, Map<String, String[]> queryString, String fragment) {
      return new URL(url, scheme, new Domain(domain), port, path, queryString, fragment);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected Url getNewUrlInstance(String var1, String var2, String var3, int var4, String var5, Map var6, String var7) {
      return this.getNewUrlInstance(var1, var2, var3, var4, var5, var6, var7);
   }
}
