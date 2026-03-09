package com.adventnet.sym.adsm.common.webclient.reports;

import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.validator.DynaValidatorForm;

public class ReportBean extends DynaValidatorForm {
   private AbstractListener listener = null;
   private String[] cks = null;

   public AbstractListener getListener() {
      return this.listener;
   }

   public void setListener(AbstractListener li) {
      this.listener = li;
   }

   public void setResetValues(String[] ar) {
      this.cks = ar;
   }

   public void reset(ActionMapping mapping, HttpServletRequest request) {
      if (this.cks != null) {
         Map map = this.getMap();

         for (String str : this.cks) {
            if (map.containsKey(str)) {
               map.put(str, false);
            }
         }

         super.reset(mapping, request);
      }
   }
}
