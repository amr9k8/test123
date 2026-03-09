package com.adventnet.iam.xss;

import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

public abstract class XSSFilter {
   Logger logger = Logger.getLogger(XSSFilter.class.getName());
   public XSSFilterConfiguration xssFilterConfig = null;
   public CSSUtil cssUtil = null;
   public List<String> removedElementsList = null;
   public boolean altered = false;

   void init(Properties prop, XSSFilterConfiguration xfc) {
      this.xssFilterConfig = xfc;
      this.cssUtil = new CSSUtil(prop);
   }

   public abstract String filterXSS(String var1, String var2, String var3);

   public abstract String balanceHTMLContent(String var1, String var2);

   void SET_ALTERED() {
      if (!this.altered) {
         this.altered = true;
      }
   }

   void ELEMENT_REMOVED(String elementName) {
      if (this.removedElementsList == null) {
         this.removedElementsList = new ArrayList<>();
      }

      this.removedElementsList.add(StringUtil.toLowerCase(elementName));
      this.SET_ALTERED();
   }

   public List<String> getRemovedElements() {
      return this.removedElementsList;
   }

   public boolean isAltered() {
      return this.altered;
   }

   public boolean isCSSUtilAltered() {
      return this.cssUtil != null && this.cssUtil.altered;
   }

   public void reset() {
      this.altered = false;
      this.removedElementsList = null;
      if (this.cssUtil != null) {
         this.cssUtil.altered = false;
      }
   }
}
