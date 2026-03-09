package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import java.util.ArrayList;
import java.util.Properties;

public class SmartcardUsersListener extends AbstractListener {
   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      Properties searchFilters = new Properties();
      ADHandler.getSmartcardAccounts(domainName, loginId, distinguishedName, attributeList, listener, searchFilters);
   }
}
