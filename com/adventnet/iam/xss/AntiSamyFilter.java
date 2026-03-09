package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityUtil;
import java.io.File;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.owasp.validator.css.ZohoCssScanner;
import org.owasp.validator.html.AntiSamy;
import org.owasp.validator.html.CleanResults;
import org.owasp.validator.html.InternalPolicy;
import org.owasp.validator.html.Policy;
import org.owasp.validator.html.scan.AbstractAntiSamyScanner;

public class AntiSamyFilter extends XSSFilter {
   private String policy_file;
   Policy policy;
   private static final Logger LOGGER = Logger.getLogger(AntiSamyFilter.class.getName());
   AntiSamy as;
   int parserMode = 1;
   boolean filterCSS = false;
   boolean filterCSSProperties = false;

   @Override
   void init(Properties props, XSSFilterConfiguration xssFilterConfig) {
      if (props.containsKey("whitelist-policy")) {
         this.policy_file = SecurityUtil.getSecurityConfigurationDir() + File.separator + props.getProperty("whitelist-policy");
      }

      try {
         this.policy = this.policy_file != null ? Policy.getInstance(this.policy_file) : null;
         String filter_type = props.getProperty("xss-filter-type");
         if (!filter_type.equalsIgnoreCase("ANTISAMY_CSS") && !filter_type.equalsIgnoreCase("ANTISAMY_CSSPROPERTIES")) {
            if (props.containsKey("parser-mode")) {
               this.parserMode = "DOM".equalsIgnoreCase(props.getProperty("parser-mode")) ? 0 : 1;
            }

            this.as = new AntiSamy();
         } else if (filter_type.equalsIgnoreCase("ANTISAMY_CSS")) {
            this.filterCSS = true;
         } else {
            this.filterCSSProperties = true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, "Exception in loading  AntiSamyFilter policy configuration - {0}", var4.getMessage());
         throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
      }
   }

   @Override
   public String filterXSS(String domain, String value, String encoding) {
      if (this.policy == null) {
         LOGGER.log(Level.WARNING, "Unable to load  AntiSamyFilter policy configuration");
         throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
      } else {
         try {
            CleanResults cr;
            if (this.filterCSS) {
               ResourceBundle messages = AbstractAntiSamyScanner.getResourceBundle();
               ZohoCssScanner cssScanner = new ZohoCssScanner((InternalPolicy)this.policy, messages);
               cr = cssScanner.scanStyleSheet(value);
            } else if (this.filterCSSProperties) {
               ResourceBundle messages = AbstractAntiSamyScanner.getResourceBundle();
               ZohoCssScanner cssScanner = new ZohoCssScanner((InternalPolicy)this.policy, messages);
               cr = cssScanner.scanInlineStyle(value);
            } else {
               cr = this.as.scan(value, this.policy, this.parserMode);
            }

            this.SET_ALTERED();
            return cr.getCleanHTML();
         } catch (Exception var7) {
            this.logger.log(Level.WARNING, "AntiSamy SCAN Error : {0}", var7.getMessage());
            this.logger.log(Level.FINE, "AntiSamy SCAN Error", (Throwable)var7);
            String exception = !this.filterCSS && !this.filterCSSProperties ? "HTML_PARSE_FAILED" : "CSS_PARSE_FAILED";
            throw new IAMSecurityException(exception);
         }
      }
   }

   @Override
   public String balanceHTMLContent(String content, String encoding) {
      throw new UnsupportedOperationException("Not supported yet.");
   }
}
