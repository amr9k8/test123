package com.adventnet.sym.adsm.common.webclient.i18n;

import java.util.Locale;
import org.apache.struts.util.MessageResources;

public class ADSMMessageResources extends MessageResources {
   private static ADSMMessageResources mr = null;

   public ADSMMessageResources() {
      super(null, null, false);
   }

   public String getMessage(Locale locale, String key) {
      return "";
   }
}
