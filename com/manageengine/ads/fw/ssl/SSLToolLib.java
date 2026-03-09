package com.manageengine.ads.fw.ssl;

import java.util.logging.Logger;
import javax.servlet.jsp.JspException;
import javax.servlet.jsp.JspTagException;
import javax.servlet.jsp.tagext.TagSupport;

public class SSLToolLib extends TagSupport {
   private static Logger out = Logger.getLogger("ADSLogger");
   private String resourceBundle = null;
   private String scriptResourceBundle = null;
   private String sslHelp = "SSLTool.openHelp";
   private String back = null;

   public int doStartTag() throws JspException {
      try {
         this.pageContext
            .getOut()
            .print(
               "<script>jsonObject='{\"resourceBundle\":\""
                  + this.resourceBundle
                  + "\",\"scriptResourceBundle\":\""
                  + this.scriptResourceBundle
                  + "\",\"backFunc\":\""
                  + this.back
                  + "\",\"helpFunc\":\""
                  + this.sslHelp
                  + "\"}'; SSLTool.loadSSL()</script>"
            );
         return 0;
      } catch (Exception var2) {
         throw new JspTagException("SSLToolLib: " + var2.getMessage());
      }
   }

   public void setHelpFunction(String sslHelp) {
      this.sslHelp = sslHelp;
   }

   public String getHelpFunction() {
      return this.sslHelp;
   }

   public void setBackFunction(String back) {
      this.back = back;
   }

   public String getBackFunction() {
      return this.back;
   }

   public void setResourceBundle(String resourceBundle) {
      this.resourceBundle = resourceBundle;
   }

   public String getResourceBundle() {
      return this.resourceBundle;
   }

   public void setScriptResourceBundle(String scriptResourceBundle) {
      this.scriptResourceBundle = scriptResourceBundle;
   }

   public String getScriptResourceBundle() {
      return this.scriptResourceBundle;
   }

   public int doEndTag() {
      return 6;
   }
}
