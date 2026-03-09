package com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.predic8.membrane.core.http.Message;
import com.predic8.membrane.core.interceptor.balancer.JSESSIONIDExtractor;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ADSJSESSIONIDExtractor extends JSESSIONIDExtractor {
   private static Logger log = Logger.getLogger("LBLogger");
   private String stickyCookieName = ClusterUtil.getClusterParam("BALANCER_STICKY_COOKIE_NAME", "ADSLBCOOKIE_" + CommonUtil.getProductTagName());
   private Pattern pattern = Pattern.compile(".*" + this.stickyCookieName + "\\s*=([^;]*)");

   public String getSessionId(Message msg) {
      String cookie = msg.getHeader().getFirstValue("Cookie");
      if (cookie == null) {
         log.log(Level.INFO, "no cookie set");
         return null;
      } else {
         Matcher m = this.pattern.matcher(cookie);
         if (!m.lookingAt()) {
            return null;
         } else {
            log.log(Level.INFO, "JSESSION cookie found: {0}", m.group(1).trim());
            return m.group(1).trim();
         }
      }
   }

   public String getStickyCookieName() {
      return this.stickyCookieName;
   }
}
