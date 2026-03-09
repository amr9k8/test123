package com.manageengine.ads.fw.layout;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class LayoutBean extends com.manageengine.ads.fw.common.layout.LayoutBean {
   private static final Logger LOGGER = Logger.getLogger(LayoutBean.class.getName());
   private HttpSession session = null;

   public LayoutBean() {
   }

   public LayoutBean(HttpServletRequest request) {
      this.session = request.getSession();
      if (this.session.getAttribute("LayoutDataContainer") == null) {
         this.session.setAttribute("LayoutDataContainer", new com.manageengine.ads.fw.common.layout.LayoutDataContainer());
      }

      this.dataContainer = (com.manageengine.ads.fw.common.layout.LayoutDataContainer)this.session.getAttribute("LayoutDataContainer");
   }

   public void removeSession() {
      try {
         this.session.removeAttribute("LayoutDataContainer");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while removing session : ", (Throwable)var2);
      }
   }
}
