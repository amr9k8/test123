package com.zoho.waf.agent.core.type;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.tip.IndicatorCategory;
import com.zoho.waf.agent.tip.Indicators;
import com.zoho.waf.agent.tip.TIPAgent;
import com.zoho.waf.core.type.Url;
import com.zoho.waf.util.URLUtil;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class URL extends Url {
   private static final Logger LOGGER = Logger.getLogger(URL.class.getName());
   private Boolean isMalicious;
   private String url;

   public URL(String url, String scheme, Domain domain, int port, String path, Map<String, String[]> queryString, String fragment) {
      super(scheme, domain, port, path, queryString, fragment);
      this.url = url;
   }

   @Override
   public boolean isMalicious() {
      if (this.isMalicious == null) {
         try {
            if (WAFAgentProxy.getInstance().isTIPAgentEnable()) {
               String encodedURL = URLUtil.getEncodedUrl(this.url);
               if (TIPAgent.isIndicatorPresentForCategory(encodedURL, IndicatorCategory.MALICIOUS, Indicators.URL)) {
                  this.isMalicious = true;
                  return this.isMalicious;
               }
            }
         } catch (Exception var2) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while checking IP is Malicious for Remote IP : {0} ,Error Message : {1}",
               new Object[]{this.url, var2.getMessage()}
            );
         }

         this.isMalicious = false;
      }

      return this.isMalicious;
   }
}
