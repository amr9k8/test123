package com.zoho.mickey.tools.crypto;

import com.adventnet.persistence.ConfigurationParser;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.logging.Logger;

public class DefaultECTagPrePostHandler implements ECTagPrePostHandler {
   static Logger out = Logger.getLogger(DefaultECTagPrePostHandler.class.getName());

   @Override
   public void preHandle() throws Exception {
   }

   @Override
   public void postHandle(boolean isSuccess) throws Exception {
      if (isSuccess) {
         HashMap<String, String> h = new HashMap<>();
         h.put("ECTag", CryptoUtil.encrypt(ECTagModifierUtil.getNewKey()));
         ConfigurationParser.writeExtendedPersistenceConfFile(h, null, null, new ArrayList());
         out.info("New ECTag has been updated in customer-config.xml");
      }
   }
}
