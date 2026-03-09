package com.adventnet.iam.xss;

import com.adventnet.iam.security.SecurityUtil;
import org.json.JSONException;
import org.json.JSONTokener;

public class IAMJSONTokener extends JSONTokener {
   private XSSUtil xssUtil;
   private boolean htmlEscape;

   public IAMJSONTokener(String s, boolean htmlEscape) {
      super(s);
      this.htmlEscape = htmlEscape;
   }

   public IAMJSONTokener(String s, XSSUtil xssUtil) {
      super(s);
      this.xssUtil = xssUtil;
   }

   public String nextString(char quote) throws JSONException {
      String rv = super.nextString(quote);
      if (this.htmlEscape) {
         rv = SecurityUtil.htmlEscape(rv);
      } else if (XSSUtil.detectXSS(rv)) {
         rv = this.xssUtil.filterXSS(rv);
      }

      return rv;
   }
}
