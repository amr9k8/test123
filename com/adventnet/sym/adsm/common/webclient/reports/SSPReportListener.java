package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.model.NativeListener;
import java.util.ArrayList;
import java.util.logging.Logger;

public class SSPReportListener extends com.manageengine.adssp.server.reports.listener.AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }
}
