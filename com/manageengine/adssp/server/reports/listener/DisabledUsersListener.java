package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import java.util.ArrayList;
import java.util.Properties;

public class DisabledUsersListener extends AbstractListener {
   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      Properties searchFilters = new Properties();
      if (this.dontInheritChildOus) {
         searchFilters.setProperty("DONT_INHERIT_OUS", "true");
      }

      ADHandler.getDisabledAccounts(domainName, loginId, distinguishedName, attributeList, listener, searchFilters);
   }
}
