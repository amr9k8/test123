package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import java.util.ArrayList;
import java.util.Properties;

public class AllUsersListener extends AbstractListener {
   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      String searchString = "(&(objectCategory=person)(objectClass=user))";
      Properties searchFilters = new Properties();
      if (this.dontInheritChildOus) {
         searchFilters.put("DONT_INHERIT_OUS", true);
      }

      ADHandler.getObjects(domainName, loginId, distinguishedName, attributeList, searchString, listener, searchFilters);
   }
}
